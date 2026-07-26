package com.example.data.remote

import android.content.Context
import android.util.Log
import com.example.data.local.*
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.InputStream
import java.lang.Exception
import java.util.UUID

object FirebaseSyncService {
    private var isInitialized = false
    private const val FIRESTORE_BATCH_LIMIT = 450

    /** Keeps each commit below Firestore's 500-write hard limit. */
    private class ChunkedBatch(private val firestore: FirebaseFirestore) {
        private var batch: WriteBatch = firestore.batch()
        private var operationCount = 0

        suspend fun set(reference: DocumentReference, data: Map<String, Any?>) {
            batch.set(reference, data)
            operationCount++
            if (operationCount >= FIRESTORE_BATCH_LIMIT) commitPending()
        }

        suspend fun delete(reference: DocumentReference) {
            batch.delete(reference)
            operationCount++
            if (operationCount >= FIRESTORE_BATCH_LIMIT) commitPending()
        }

        suspend fun update(reference: DocumentReference, data: Map<String, Any>) {
            batch.update(reference, data)
            operationCount++
            if (operationCount >= FIRESTORE_BATCH_LIMIT) commitPending()
        }

        suspend fun commitPending() {
            if (operationCount == 0) return
            batch.commit().await()
            batch = firestore.batch()
            operationCount = 0
        }
    }

    private fun installAppCheck() {
        runCatching {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
        }.onFailure { Log.e("FirebaseSync", "App Check initialization failed", it) }
    }

    private fun syncState(context: Context, userPath: String) =
        context.getSharedPreferences("firebase_sync_state", Context.MODE_PRIVATE)

    private suspend fun tombstoneMissingDocuments(
        collection: com.google.firebase.firestore.CollectionReference,
        liveIds: Set<String>,
        batch: ChunkedBatch
    ) {
        collection.get().await().documents
            .filter { it.id !in liveIds && it.get("deletedAt") == null }
            .forEach { batch.update(it.reference, mapOf("deletedAt" to FieldValue.serverTimestamp())) }
    }

    private fun authenticatedUserPath(requestedEmail: String): String? {
        val user = FirebaseAuth.getInstance().currentUser ?: return null
        val authenticatedEmail = user.email ?: return null
        if (!authenticatedEmail.equals(requestedEmail.trim(), ignoreCase = true)) return null
        return user.uid
    }

    fun initialize(context: Context): FirebaseFirestore? {
        if (isInitialized) {
            return try { FirebaseFirestore.getInstance() } catch (e: Exception) { null }
        }

        try {
            // Check if already initialized automatically (e.g. if google-services.json was provided)
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                isInitialized = true
                installAppCheck()
                return FirebaseFirestore.getInstance()
            }

            // Otherwise, read options dynamically from assets
            val jsonStream: InputStream = context.assets.open("firebase-applet-config.json")
            val size = jsonStream.available()
            val buffer = ByteArray(size)
            jsonStream.read(buffer)
            jsonStream.close()
            val jsonStr = String(buffer, Charsets.UTF_8)
            val json = JSONObject(jsonStr)

            val options = FirebaseOptions.Builder()
                .setProjectId(json.getString("projectId"))
                .setApplicationId(json.getString("appId"))
                .setApiKey(json.getString("apiKey"))
                .build()

            FirebaseApp.initializeApp(context, options)
            isInitialized = true
            installAppCheck()
            Log.d("FirebaseSync", "Firebase dynamically initialized from assets.")
            return FirebaseFirestore.getInstance()
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Failed to initialize Firebase options dynamically", e)
            return null
        }
    }

    suspend fun syncToFirebase(context: Context, db: AppDatabase, userEmail: String): Boolean {
        val firestore = initialize(context) ?: return false
        val userPath = authenticatedUserPath(userEmail) ?: return false
        val userDocRef = firestore.collection("users").document(userPath)

        return try {
            withTimeout(60000) {
                val manifestRef = userDocRef.collection("sync_metadata").document("manifest")
                val remoteVersion = manifestRef.get().await().getLong("version") ?: 0L
                val state = syncState(context, userPath)
                val lastSeenVersion = state.getLong("last_seen_version", 0L)
                if (remoteVersion > lastSeenVersion) {
                    Log.w("FirebaseSync", "Upload rejected: cloud is newer; download first.")
                    return@withTimeout false
                }
                val syncVersion = System.currentTimeMillis()
                val batch = ChunkedBatch(firestore)

            // 1. Wallets
            val wallets = db.walletDao().getAllWallets()
            wallets.forEach { wallet ->
                val docRef = userDocRef.collection("wallets").document(wallet.id.toString())
                val data = mapOf(
                    "id" to wallet.id,
                    "name" to wallet.name,
                    "type" to wallet.type,
                    "balance" to wallet.balance,
                    "savingsGoalPercent" to wallet.savingsGoalPercent,
                    "position" to wallet.position,
                    "assistantId" to wallet.assistantId,
                    "roleId" to wallet.roleId,
                    "sourceContext" to wallet.sourceContext
                )
                batch.set(docRef, data)
            }
            tombstoneMissingDocuments(userDocRef.collection("wallets"), wallets.map { it.id.toString() }.toSet(), batch)

            // 2. Categories
            val categories = db.categoryDao().getAllCategories()
            categories.forEach { category ->
                val docRef = userDocRef.collection("categories").document(category.id.toString())
                val data = mapOf(
                    "id" to category.id,
                    "name" to category.name,
                    "color" to category.color,
                    "icon" to category.icon,
                    "isQtyOn" to category.isQtyOn,
                    "isArchived" to category.isArchived,
                    "assistantId" to category.assistantId,
                    "roleId" to category.roleId,
                    "sourceContext" to category.sourceContext
                )
                batch.set(docRef, data)
            }
            tombstoneMissingDocuments(userDocRef.collection("categories"), categories.map { it.id.toString() }.toSet(), batch)

            // 3. Transactions
            val transactions = db.transactionDao().getAllTransactions()
            val cloudTransactions = transactions.filterNot { it.isPrivate }
            cloudTransactions.forEach { tx ->
                val docRef = userDocRef.collection("transactions").document(tx.id)
                val data = mapOf(
                    "id" to tx.id,
                    "roomId" to tx.roomId,
                    "walletId" to tx.walletId,
                    "categoryId" to tx.categoryId,
                    "type" to tx.type,
                    "amount" to tx.amount,
                    "description" to tx.description,
                    "timestamp" to tx.timestamp,
                    "isEdited" to tx.isEdited,
                    "editedTimeString" to tx.editedTimeString,
                    "isPrivate" to tx.isPrivate,
                    "quantity" to tx.quantity,
                    "destinationWalletId" to tx.destinationWalletId,
                    "debtId" to tx.debtId,
                    "isRecurringBadge" to tx.isRecurringBadge,
                    "receiptPhotosJson" to tx.receiptPhotosJson,
                    "assistantId" to tx.assistantId,
                    "roleId" to tx.roleId,
                    "sourceContext" to tx.sourceContext,
                    "idempotencyKey" to tx.idempotencyKey,
                    "transactionGroupId" to tx.transactionGroupId,
                    "entryKind" to tx.entryKind,
                    "deletedAt" to null
                )
                batch.set(docRef, data)
            }
            tombstoneMissingDocuments(userDocRef.collection("transactions"), cloudTransactions.map { it.id }.toSet(), batch)

            // 4. Todo Tasks
            val tasks = db.todoTaskDao().getAllTasksFlow().firstOrNull() ?: emptyList()
            tasks.forEach { task ->
                val docRef = userDocRef.collection("todo_tasks").document(task.id)
                val data = mapOf(
                    "id" to task.id,
                    "title" to task.title,
                    "dueDate" to task.dueDate,
                    "priority" to task.priority,
                    "isCompleted" to task.isCompleted,
                    "isRecurring" to task.isRecurring,
                    "recurrencePattern" to task.recurrencePattern,
                    "projectId" to task.projectId,
                    "sourceRoleId" to task.sourceRoleId,
                    "sourceRoomId" to task.sourceRoomId,
                    "notes" to task.notes,
                    "isFocus" to task.isFocus,
                    "deletedAt" to null
                )
                batch.set(docRef, data)
            }
            tombstoneMissingDocuments(userDocRef.collection("todo_tasks"), tasks.map { it.id }.toSet(), batch)

            // 5. Events
            val events = db.catEventDao().getAllEventsFlow().firstOrNull() ?: emptyList()
            events.forEach { event ->
                val docRef = userDocRef.collection("cat_events").document(event.id)
                val data = mapOf(
                    "id" to event.id,
                    "title" to event.title,
                    "date" to event.date,
                    "time" to event.time,
                    "location" to event.location,
                    "isRecurring" to event.isRecurring,
                    "recurrencePattern" to event.recurrencePattern,
                    "calendarId" to event.calendarId,
                    "sourceRoleId" to event.sourceRoleId,
                    "sourceRoomId" to event.sourceRoomId,
                    "isAllDay" to event.isAllDay,
                    "notes" to event.notes,
                    "deletedAt" to null
                )
                batch.set(docRef, data)
            }
            tombstoneMissingDocuments(userDocRef.collection("cat_events"), events.map { it.id }.toSet(), batch)

            // 6. Notes
            val notes = db.noteDao().getAllNotes().firstOrNull() ?: emptyList()
            notes.forEach { note ->
                val docRef = userDocRef.collection("notes").document(note.id)
                val data = mapOf(
                    "id" to note.id,
                    "title" to note.title,
                    "content" to note.content,
                    "folderId" to note.folderId,
                    "isPinned" to note.isPinned,
                    "isArchived" to note.isArchived,
                    "isTrashed" to note.isTrashed,
                    "updatedAt" to note.updatedAt,
                    "createdAt" to note.createdAt,
                    "sourceRoleId" to note.sourceRoleId,
                    "sourceRoomId" to note.sourceRoomId,
                    "sourceMessageId" to note.sourceMessageId,
                    "deletedAt" to null
                )
                batch.set(docRef, data)
            }
            tombstoneMissingDocuments(userDocRef.collection("notes"), notes.map { it.id }.toSet(), batch)

                batch.commitPending()
                manifestRef.set(
                    mapOf(
                        "version" to syncVersion,
                        "committedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                state.edit().putLong("last_seen_version", syncVersion).apply()
                Log.d("FirebaseSync", "Successfully synced all data to Firebase.")
                true
            }
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Sync to Firebase failed", e)
            false
        }
    }

    suspend fun syncFromFirebase(context: Context, db: AppDatabase, userEmail: String): Boolean {
        val firestore = initialize(context) ?: return false
        val userPath = authenticatedUserPath(userEmail) ?: return false
        val userDocRef = firestore.collection("users").document(userPath)

        return try {
            withTimeout(60000) {
                val manifestVersion = userDocRef.collection("sync_metadata").document("manifest")
                    .get().await().getLong("version") ?: 0L
                // 1. Wallets
                val walletDocs = userDocRef.collection("wallets").get().await()
            if (!walletDocs.isEmpty) {
                walletDocs.documents.forEach { doc ->
                    if (doc.get("deletedAt") != null) {
                        doc.getLong("id")?.toInt()?.let { id ->
                            db.walletDao().getWalletById(id)?.let { db.walletDao().deleteWallet(it) }
                        }
                        return@forEach
                    }
                    val wallet = Wallet(
                        id = doc.getLong("id")?.toInt() ?: 0,
                        name = doc.getString("name") ?: "",
                        type = doc.getString("type") ?: "Cash",
                        balance = doc.getLong("balance") ?: 0L,
                        savingsGoalPercent = doc.getDouble("savingsGoalPercent")?.toFloat() ?: 0f,
                        position = doc.getLong("position")?.toInt() ?: 0,
                        assistantId = doc.getString("assistantId") ?: "cat_assistant",
                        roleId = doc.getString("roleId") ?: "FINANCE",
                        sourceContext = doc.getString("sourceContext") ?: "manual"
                    )
                    db.walletDao().insertWallet(wallet)
                }
            }

            // 2. Categories
            val catDocs = userDocRef.collection("categories").get().await()
            if (!catDocs.isEmpty) {
                catDocs.documents.forEach { doc ->
                    if (doc.get("deletedAt") != null) {
                        doc.getLong("id")?.toInt()?.let { id ->
                            db.categoryDao().getCategoryById(id)?.let { db.categoryDao().deleteCategory(it) }
                        }
                        return@forEach
                    }
                    val category = Category(
                        id = doc.getLong("id")?.toInt() ?: 0,
                        name = doc.getString("name") ?: "",
                        color = doc.getString("color") ?: "#FF8A80",
                        icon = doc.getString("icon") ?: "restaurant",
                        isQtyOn = doc.getBoolean("isQtyOn") ?: false,
                        isArchived = doc.getBoolean("isArchived") ?: false,
                        assistantId = doc.getString("assistantId") ?: "cat_assistant",
                        roleId = doc.getString("roleId") ?: "FINANCE",
                        sourceContext = doc.getString("sourceContext") ?: "manual"
                    )
                    db.categoryDao().insertCategory(category)
                }
            }

            // 3. Transactions
            val txDocs = userDocRef.collection("transactions").get().await()
            if (!txDocs.isEmpty) {
                txDocs.documents.forEach { doc ->
                    if (doc.get("deletedAt") != null) {
                        doc.getString("id")?.let { id ->
                            db.transactionDao().getTransactionById(id)?.let { db.transactionDao().deleteTransaction(it) }
                        }
                        return@forEach
                    }
                    val tx = TransactionEntity(
                        id = doc.getString("id") ?: UUID.randomUUID().toString(),
                        roomId = doc.getLong("roomId")?.toInt() ?: 0,
                        walletId = doc.getLong("walletId")?.toInt() ?: 0,
                        categoryId = doc.getLong("categoryId")?.toInt(),
                        type = doc.getString("type") ?: "Pengeluaran",
                        amount = doc.getLong("amount") ?: 0L,
                        description = doc.getString("description") ?: "",
                        timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis(),
                        isEdited = doc.getBoolean("isEdited") ?: false,
                        editedTimeString = doc.getString("editedTimeString"),
                        isPrivate = doc.getBoolean("isPrivate") ?: false,
                        quantity = doc.getString("quantity") ?: "-",
                        destinationWalletId = doc.getLong("destinationWalletId")?.toInt(),
                        debtId = doc.getLong("debtId")?.toInt(),
                        isRecurringBadge = doc.getBoolean("isRecurringBadge") ?: false,
                        receiptPhotosJson = doc.getString("receiptPhotosJson") ?: "[]",
                        assistantId = doc.getString("assistantId") ?: "cat_assistant",
                        roleId = doc.getString("roleId") ?: "FINANCE",
                        sourceContext = doc.getString("sourceContext") ?: "manual",
                        idempotencyKey = doc.getString("idempotencyKey"),
                        transactionGroupId = doc.getString("transactionGroupId"),
                        entryKind = doc.getString("entryKind") ?: LedgerEntryKind.PRIMARY.name
                    )
                    db.transactionDao().insertTransaction(tx)
                }
            }

            // 4. Todo Tasks
            val taskDocs = userDocRef.collection("todo_tasks").get().await()
            if (!taskDocs.isEmpty) {
                taskDocs.documents.forEach { doc ->
                    if (doc.get("deletedAt") != null) {
                        doc.getString("id")?.let { id ->
                            db.todoTaskDao().getTaskById(id)?.let { db.todoTaskDao().deleteTask(it) }
                        }
                        return@forEach
                    }
                    val task = TodoTask(
                        id = doc.getString("id") ?: UUID.randomUUID().toString(),
                        title = doc.getString("title") ?: "",
                        dueDate = doc.getString("dueDate") ?: "Hari ini",
                        priority = doc.getString("priority") ?: "Sedang",
                        isCompleted = doc.getBoolean("isCompleted") ?: false,
                        isRecurring = doc.getBoolean("isRecurring") ?: false,
                        recurrencePattern = doc.getString("recurrencePattern"),
                        projectId = doc.getLong("projectId")?.toInt(),
                        sourceRoleId = doc.getString("sourceRoleId"),
                        sourceRoomId = doc.getLong("sourceRoomId")?.toInt(),
                        notes = doc.getString("notes"),
                        isFocus = doc.getBoolean("isFocus") ?: false
                    )
                    db.todoTaskDao().insertTask(task)
                }
            }

            // 5. Events
            val eventDocs = userDocRef.collection("cat_events").get().await()
            if (!eventDocs.isEmpty) {
                eventDocs.documents.forEach { doc ->
                    if (doc.get("deletedAt") != null) {
                        doc.getString("id")?.let { id ->
                            com.example.core.reminder.LocalNotificationScheduler.cancelReminder(context, id)
                            db.eventReminderDao().deleteRemindersForEvent(id)
                            db.catEventDao().getEventById(id)?.let { db.catEventDao().deleteEvent(it) }
                        }
                        return@forEach
                    }
                    val event = CatEvent(
                        id = doc.getString("id") ?: UUID.randomUUID().toString(),
                        title = doc.getString("title") ?: "",
                        date = doc.getString("date") ?: "",
                        time = doc.getString("time") ?: "",
                        location = doc.getString("location") ?: "",
                        isRecurring = doc.getBoolean("isRecurring") ?: false,
                        recurrencePattern = doc.getString("recurrencePattern"),
                        calendarId = doc.getLong("calendarId")?.toInt(),
                        sourceRoleId = doc.getString("sourceRoleId"),
                        sourceRoomId = doc.getLong("sourceRoomId")?.toInt(),
                        isAllDay = doc.getBoolean("isAllDay") ?: false,
                        notes = doc.getString("notes")
                    )
                    db.catEventDao().insertEvent(event)
                }
            }

            // 6. Notes
            val noteDocs = userDocRef.collection("notes").get().await()
            if (!noteDocs.isEmpty) {
                noteDocs.documents.forEach { doc ->
                    if (doc.get("deletedAt") != null) {
                        doc.getString("id")?.let { id ->
                            db.noteDao().clearNoteTags(id)
                            db.noteDao().getNoteById(id)?.let { db.noteDao().deleteNote(it) }
                        }
                        return@forEach
                    }
                    val note = Note(
                        id = doc.getString("id") ?: UUID.randomUUID().toString(),
                        title = doc.getString("title") ?: "",
                        content = doc.getString("content") ?: "",
                        folderId = doc.getLong("folderId")?.toInt(),
                        isPinned = doc.getBoolean("isPinned") ?: false,
                        isArchived = doc.getBoolean("isArchived") ?: false,
                        isTrashed = doc.getBoolean("isTrashed") ?: false,
                        updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis(),
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                        sourceRoleId = doc.getString("sourceRoleId"),
                        sourceRoomId = doc.getLong("sourceRoomId")?.toInt(),
                        sourceMessageId = doc.getString("sourceMessageId")
                    )
                    db.noteDao().insertNote(note)
                }
            }

                syncState(context, userPath).edit()
                    .putLong("last_seen_version", manifestVersion)
                    .apply()
                Log.d("FirebaseSync", "Successfully synced all data from Firebase.")
                true
            }
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Sync from Firebase failed", e)
            false
        }
    }

    suspend fun clearLocalInputData(db: AppDatabase) {
        try {
            // Delete Transactions
            db.transactionDao().getAllTransactions().forEach { tx ->
                db.transactionDao().deleteTransaction(tx)
            }

            // Reset balances on wallets
            db.walletDao().getAllWallets().forEach { w ->
                db.walletDao().updateWallet(w.copy(balance = 0L))
            }

            // Delete Tasks
            db.todoTaskDao().getAllTasksFlow().firstOrNull()?.forEach { task ->
                db.todoTaskDao().deleteTask(task)
            }

            // Delete Events
            db.catEventDao().getAllEventsFlow().firstOrNull()?.forEach { event ->
                db.catEventDao().deleteEvent(event)
            }

            // Delete Notes
            db.noteDao().getAllNotes().firstOrNull()?.forEach { note ->
                db.noteDao().deleteNote(note)
            }
            Log.d("FirebaseSync", "Successfully cleared all local user-created inputted data.")
        } catch (e: Exception) {
            Log.e("FirebaseSync", "Failed to clear local input data", e)
        }
    }
}

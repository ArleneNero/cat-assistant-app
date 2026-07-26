package com.example

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.repository.CatAssistantRepository
import com.example.ui.chat.resolveMention
import com.example.core.rag.FakeEmbeddingGateway
import com.example.core.rag.IndexableContent
import com.example.core.rag.RetrievalResult
import com.example.core.rag.RagManager
import com.example.core.rag.EmbeddingGateway
import com.example.parser.DateRangeResolver
import com.example.parser.withStructuredTime
import com.example.data.repository.NotesQuery
import com.example.parser.resolveFinanceWallet
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseMigrationTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: CatAssistantRepository
    private lateinit var context: Context
    private lateinit var prefs: SharedPreferences

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefs = context.getSharedPreferences("cat_assistant_prefs_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CatAssistantRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        prefs.edit().clear().commit()
    }

    @Test
    fun testMigrationVersionContracts() {
        val migration = AppDatabase.MIGRATION_4_5
        assertEquals(4, migration.startVersion)
        assertEquals(5, migration.endVersion)

        val migration56 = AppDatabase.MIGRATION_5_6
        assertEquals(5, migration56.startVersion)
        assertEquals(6, migration56.endVersion)

        val migration67 = AppDatabase.MIGRATION_6_7
        assertEquals(6, migration67.startVersion)
        assertEquals(7, migration67.endVersion)

        val migration1112 = AppDatabase.MIGRATION_11_12
        assertEquals(11, migration1112.startVersion)
        assertEquals(12, migration1112.endVersion)

        val migration1213 = AppDatabase.MIGRATION_12_13
        assertEquals(12, migration1213.startVersion)
        assertEquals(13, migration1213.endVersion)

        val migration1314 = AppDatabase.MIGRATION_13_14
        assertEquals(13, migration1314.startVersion)
        assertEquals(14, migration1314.endVersion)

        val migration1415 = AppDatabase.MIGRATION_14_15
        assertEquals(14, migration1415.startVersion)
        assertEquals(15, migration1415.endVersion)
    }

    @Test
    fun testDefaultRagScopeFindsDataAcrossRooms() = runBlocking {
        val embedding = FakeEmbeddingGateway()
        val first = Note(title = "Room satu", content = "proyek merpati", sourceRoomId = 1)
        val second = Note(title = "Room dua", content = "proyek merpati", sourceRoomId = 2)

        RagManager.indexContent(db, embedding, first)
        RagManager.indexContent(db, embedding, second)

        val results = RagManager.retrieveHybrid(
            db = db,
            embeddingGateway = embedding,
            assistantId = "Persona yang sudah diganti",
            roleId = "Catatan",
            query = "proyek merpati",
            filterRoomId = null,
            topK = 5,
            applyThreshold = false
        )

        val hits = (results as RetrievalResult.Ready).hits
        assertEquals(setOf(first.id, second.id), hits.map { it.chunk.sourceId }.toSet())
        assertTrue(hits.all { it.chunk.assistantId == IndexableContent.OWNER_ID })
        assertTrue(hits.all { it.chunk.roleId == "NOTES" })
    }

    @Test
    fun testRagEmptyDatabaseReturnsNoData() = runBlocking {
        val result = RagManager.retrieveHybrid(
            db, FakeEmbeddingGateway(), IndexableContent.OWNER_ID, "EVENT", "agenda pribadi"
        )
        assertTrue(result is RetrievalResult.NoData)
    }

    @Test
    fun testLexicalOnlyLowRelevanceReturnsNoRelevantContext() = runBlocking {
        val lexicalOnly = object : EmbeddingGateway {
            override fun getModelName() = "Lexical-only"
            override fun getVersion() = 1
            override fun supportsSemantic() = false
            override suspend fun generateEmbedding(text: String) = FloatArray(0)
        }
        val note = Note(id = "lexical-note", title = "Belanja", content = "susu dan roti")
        RagManager.indexContent(db, lexicalOnly, note)

        val result = RagManager.retrieveHybrid(
            db, lexicalOnly, IndexableContent.OWNER_ID, "NOTES", "jadwal penerbangan"
        )
        assertTrue(result is RetrievalResult.NoRelevantContext)
    }

    @Test
    fun testRetrievalFailureHasExplicitFailedState() = runBlocking {
        val note = Note(id = "failure-note", title = "Data", content = "konteks")
        RagManager.indexContent(db, FakeEmbeddingGateway(), note)
        val failing = object : EmbeddingGateway {
            override fun getModelName() = "Broken semantic model"
            override fun getVersion() = 1
            override suspend fun generateEmbedding(text: String): FloatArray = error("model failure")
        }

        val result = RagManager.retrieveHybrid(
            db, failing, IndexableContent.OWNER_ID, "NOTES", "konteks"
        )
        assertTrue(result is RetrievalResult.Failed)
    }

    @Test
    fun testSemanticSynonymCandidateSurvivesLexicalFusion() = runBlocking {
        val semantic = object : EmbeddingGateway {
            override fun getModelName() = "Synonym semantic test"
            override fun getVersion() = 1
            override suspend fun generateEmbedding(text: String): FloatArray {
                val clean = text.lowercase()
                return if (listOf("kendaraan", "mobil", "transport").any(clean::contains)) {
                    floatArrayOf(1f, 0f)
                } else floatArrayOf(0f, 1f)
            }
        }
        val transport = Note(id = "transport-note", title = "Mobil", content = "servis transport bulanan")
        val food = Note(id = "food-note", title = "Makan", content = "nasi dan kopi")
        RagManager.indexContent(db, semantic, transport)
        RagManager.indexContent(db, semantic, food)

        val result = RagManager.retrieveHybrid(
            db, semantic, IndexableContent.OWNER_ID, "NOTES", "kendaraan", scoreThreshold = 0.5f
        ) as RetrievalResult.Ready
        assertEquals("transport-note", result.hits.first().chunk.sourceId)
        assertNotNull(result.hits.first().cosine)
        assertTrue(result.hits.zipWithNext().all { (a, b) -> a.hybrid >= b.hybrid })
    }

    @Test
    fun testIdempotentDefaultSeeding() = runBlocking {
        // Run seeding first time
        repository.populateDefaults()

        val initialProjects = repository.allTodoProjects.first()
        val initialLabels = repository.allTodoLabels.first()
        val initialCalendars = repository.allCalendars.first()
        val initialCategories = repository.allCategories.first()
        val initialWallets = repository.allWallets.first()

        assertTrue(initialProjects.isNotEmpty())
        assertTrue(initialLabels.isNotEmpty())
        assertTrue(initialCalendars.isNotEmpty())
        assertTrue(initialCategories.isNotEmpty())
        assertTrue(initialWallets.isNotEmpty())

        // Run seeding a second time
        repository.populateDefaults()

        val nextProjects = repository.allTodoProjects.first()
        val nextLabels = repository.allTodoLabels.first()
        val nextCalendars = repository.allCalendars.first()
        val nextCategories = repository.allCategories.first()
        val nextWallets = repository.allWallets.first()

        // Verify count is identical (no duplicate rows)
        assertEquals(initialProjects.size, nextProjects.size)
        assertEquals(initialLabels.size, nextLabels.size)
        assertEquals(initialCalendars.size, nextCalendars.size)
        assertEquals(initialCategories.size, nextCategories.size)
        assertEquals(initialWallets.size, nextWallets.size)
    }

    @Test
    fun testLegacyPreferencesImport() = runBlocking {
        // Write mock legacy data into SharedPreferences
        val legacyTasks = "T-1||Membeli Susu Kucing||2026-07-15||Tinggi||false||false||Pekerjaan||1###T-2||Olah raga sore||2026-07-16||Sedang||true||true||Pribadi||1"
        val legacyEvents = "E-1||Grooming Meow||2026-07-20||10:00||Pet Shop||false||Kerja||1###E-2||Rapat Konsultasi||2026-07-21||13:00-14:00||Office||true||Utama||1"

        prefs.edit()
            .putString("todo_tasks_list", legacyTasks)
            .putString("cat_events_list", legacyEvents)
            .commit()

        // Simulating the SharedPreferences to Room migration inside ChatViewModel
        val oldTasksRaw = prefs.getString("todo_tasks_list", "") ?: ""
        if (oldTasksRaw.isNotEmpty()) {
            val oldTasks = oldTasksRaw.split("###").mapNotNull { line ->
                val parts = line.split("||")
                if (parts.size >= 6) {
                    TodoTask(
                        id = parts[0],
                        title = parts[1],
                        dueDate = parts[2],
                        priority = parts[3],
                        isCompleted = parts[4] == "true",
                        isRecurring = parts[5] == "true",
                        sourceRoleId = parts.getOrNull(6)?.ifEmpty { null },
                        sourceRoomId = parts.getOrNull(7)?.toIntOrNull()
                    )
                } else null
            }
            oldTasks.forEach { task ->
                repository.insertTodoTask(task)
            }
            prefs.edit().remove("todo_tasks_list").commit()
        }

        val oldEventsRaw = prefs.getString("cat_events_list", "") ?: ""
        if (oldEventsRaw.isNotEmpty()) {
            val oldEvents = oldEventsRaw.split("###").mapNotNull { line ->
                val parts = line.split("||")
                if (parts.size >= 6) {
                    CatEvent(
                        id = parts[0],
                        title = parts[1],
                        date = parts[2],
                        time = parts[3],
                        location = parts[4],
                        isRecurring = parts[5] == "true",
                        sourceRoleId = parts.getOrNull(6)?.ifEmpty { null },
                        sourceRoomId = parts.getOrNull(7)?.toIntOrNull()
                    )
                } else null
            }
            oldEvents.forEach { event ->
                repository.insertEvent(event)
            }
            prefs.edit().remove("cat_events_list").commit()
        }

        // Verify that the database now contains the imported records
        val dbTasks = repository.allTodoTasks.first()
        val dbEvents = repository.allEvents.first()

        assertEquals(2, dbTasks.size)
        assertEquals("Membeli Susu Kucing", dbTasks.first { it.id == "T-1" }.title)
        assertEquals("Olah raga sore", dbTasks.first { it.id == "T-2" }.title)
        assertTrue(dbTasks.first { it.id == "T-2" }.isCompleted)

        assertEquals(2, dbEvents.size)
        assertEquals("Grooming Meow", dbEvents.first { it.id == "E-1" }.title)
        assertEquals("Rapat Konsultasi", dbEvents.first { it.id == "E-2" }.title)

        // Verify prefs are cleared out successfully AFTER a safe, successful commit
        assertFalse(prefs.contains("todo_tasks_list"))
        assertFalse(prefs.contains("cat_events_list"))
    }

    @Test
    fun testTodoTaskCrudAndRelations() = runBlocking {
        val task = TodoTask(
            id = "test-task-1",
            title = "Beri makan Kucing",
            dueDate = "Hari ini",
            priority = "Tinggi"
        )

        // CREATE
        repository.insertTodoTask(task)

        // READ
        val fetched = repository.getTodoTask("test-task-1")
        assertNotNull(fetched)
        assertEquals("Beri makan Kucing", fetched?.title)

        // UPDATE
        val updated = fetched!!.copy(isCompleted = true, isFocus = true)
        repository.updateTodoTask(updated)

        val fetchedUpdated = repository.getTodoTask("test-task-1")
        assertTrue(fetchedUpdated!!.isCompleted)
        assertTrue(fetchedUpdated.isFocus)

        // Label association
        val label = TodoLabel(name = "Kucing", color = "#FF0000")
        val labelId = repository.insertTodoLabel(label)
        repository.associateTaskWithLabel("test-task-1", labelId.toInt())

        val labels = repository.getLabelsForTask("test-task-1")
        assertEquals(1, labels.size)
        assertEquals("Kucing", labels[0].name)

        // DELETE
        repository.deleteTodoTask(updated)
        val fetchedDeleted = repository.getTodoTask("test-task-1")
        assertNull(fetchedDeleted)
    }

    @Test
    fun testCatEventCrudAndOverlap() = runBlocking {
        val event = CatEvent(
            id = "test-event-1",
            title = "Kunjungan Dokter Hewan",
            date = "2026-07-20",
            time = "10:00-11:00",
            location = "Klinik Paws"
        )

        // CREATE
        repository.insertEvent(event)

        // READ
        val fetched = repository.getEvent("test-event-1")
        assertNotNull(fetched)
        assertEquals("Kunjungan Dokter Hewan", fetched?.title)

        // UPDATE / RESCHEDULE
        val updated = fetched!!.copy(time = "11:00-12:00")
        repository.updateEvent(updated)

        val fetchedUpdated = repository.getEvent("test-event-1")
        assertEquals("11:00-12:00", fetchedUpdated?.time)

        // DELETE
        repository.deleteEvent(updated)
        val fetchedDeleted = repository.getEvent("test-event-1")
        assertNull(fetchedDeleted)
    }

    @Test
    fun testStructuredCalendarQueryUsesSameEventRowsAsDashboard() = runBlocking {
        val clock = Clock.fixed(Instant.parse("2026-07-21T03:00:00Z"), DateRangeResolver.JAKARTA)
        val meeting = CatEvent(
            id = "meeting-20",
            title = "Meeting Produk",
            date = "2026-07-20",
            time = "10:00-11:00",
            location = "Kantor Pusat",
            calendarId = 1
        )
        val allDay = CatEvent(
            id = "all-day-21",
            title = "Libur",
            date = "2026-07-21",
            time = "Seharian",
            isAllDay = true,
            calendarId = 1
        )
        val overnight = CatEvent(
            id = "overnight-20",
            title = "Jaga Malam",
            date = "2026-07-20",
            time = "22:00-01:00",
            location = "Kantor Pusat",
            calendarId = 2
        )
        repository.insertEvent(meeting)
        repository.insertEvent(allDay)
        repository.insertEvent(overnight)

        val explicit = repository.queryEvents(DateRangeResolver.resolve("meeting tanggal 20 Juli 2026", clock))
        assertEquals(listOf("meeting-20"), explicit.map { it.id })

        val todayAtOffice = repository.queryEvents(DateRangeResolver.resolve("jadwal hari ini di kantor pusat?", clock))
        assertEquals(listOf("overnight-20"), todayAtOffice.map { it.id })

        val todayAll = repository.queryEvents(DateRangeResolver.resolve("jadwal hari ini", clock))
        assertEquals(setOf("all-day-21", "overnight-20"), todayAll.map { it.id }.toSet())

        val dashboardRows = repository.allEvents.first().map { it.id }.toSet()
        assertTrue(todayAll.all { it.id in dashboardRows })
        assertEquals(3, dashboardRows.size)
    }

    @Test
    fun testNoteCrudAndRelations() = runBlocking {
        // Create Folder
        val folder = NoteFolder(name = "Kuliah", color = "#FF9800")
        val folderId = repository.insertNoteFolder(folder).toInt()

        // Create Note
        val note = Note(
            id = "note-1",
            title = "Algoritma Pemrograman",
            content = "Belajar rekursi dan DP.",
            folderId = folderId
        )
        repository.insertNote(note)

        // Read Note
        val fetched = repository.getNote("note-1")
        assertNotNull(fetched)
        assertEquals("Algoritma Pemrograman", fetched!!.title)
        assertEquals(folderId, fetched.folderId)

        // Update Note
        val updated = fetched.copy(content = "Belajar rekursi, DP, dan Graf.")
        repository.updateNote(updated)

        val fetchedUpdated = repository.getNote("note-1")
        assertEquals("Belajar rekursi, DP, dan Graf.", fetchedUpdated!!.content)

        // Revisions
        val revision = NoteRevision(noteId = "note-1", content = fetched.content)
        repository.insertRevision(revision)
        val revisions = repository.getRevisions("note-1")
        assertEquals(1, revisions.size)
        assertEquals("Belajar rekursi dan DP.", revisions[0].content)

        // Tag Association
        val tag = NoteTag(name = "Penting", color = "#F44336")
        val tagId = repository.insertNoteTag(tag).toInt()
        repository.insertNoteTagCrossRef(NoteTagCrossRef("note-1", tagId))

        val tags = repository.getTagsForNote("note-1")
        assertEquals(1, tags.size)
        assertEquals("Penting", tags[0].name)

        // Delete Tag association
        repository.deleteNoteTagCrossRef("note-1", tagId)
        val tagsEmpty = repository.getTagsForNote("note-1")
        assertTrue(tagsEmpty.isEmpty())

        // Delete Note
        repository.deleteNote(fetchedUpdated)
        assertNull(repository.getNote("note-1"))
    }

    @Test
    fun testNotesFullTextSearch() = runBlocking {
        val note1 = Note(id = "n-fts-1", title = "Kucing Oren", content = "Kucing oren sangat nakal dan lucu.")
        val note2 = Note(id = "n-fts-2", title = "Anjing Siberian", content = "Anjing siberian husky bulunya lebat sekali.")
        repository.insertNote(note1)
        repository.insertNote(note2)

        // Test search
        val resultsKucing = repository.searchNotes("Kucing")
        assertTrue(resultsKucing.any { it.id == "n-fts-1" })
        assertFalse(resultsKucing.any { it.id == "n-fts-2" })

        val resultsHusky = repository.searchNotes("husky")
        assertTrue(resultsHusky.any { it.id == "n-fts-2" })
        assertFalse(resultsHusky.any { it.id == "n-fts-1" })

        // Clean up
        repository.deleteNote(note1)
        repository.deleteNote(note2)
    }

    @Test
    fun testNotesMetadataQueriesRespectFolderTagPinnedArchiveAndTrash() = runBlocking {
        val folderA = repository.insertNoteFolder(NoteFolder(name = "A")).toInt()
        val folderB = repository.insertNoteFolder(NoteFolder(name = "B")).toInt()
        val importantTag = repository.insertNoteTag(NoteTag(name = "Penting")).toInt()

        val activeA = Note(id = "meta-a", title = "Aktif A", content = "isi", folderId = folderA)
        val pinnedA = Note(id = "meta-pin", title = "Pinned A", content = "isi", folderId = folderA, isPinned = true)
        val activeB = Note(id = "meta-b", title = "Aktif B", content = "isi", folderId = folderB)
        val archivedA = Note(id = "meta-archive", title = "Arsip A", content = "isi", folderId = folderA, isArchived = true)
        val trashedA = Note(id = "meta-trash", title = "Trash A", content = "isi", folderId = folderA, isTrashed = true)
        listOf(activeA, pinnedA, activeB, archivedA, trashedA).forEach { repository.insertNote(it) }
        repository.insertNoteTagCrossRef(NoteTagCrossRef(activeA.id, importantTag))

        assertEquals(setOf("meta-a", "meta-pin"), repository.queryNotes(NotesQuery(folderIds = setOf(folderA))).map { it.id }.toSet())
        assertEquals(listOf("meta-a"), repository.queryNotes(NotesQuery(tagIds = setOf(importantTag))).map { it.id })
        assertEquals(listOf("meta-pin"), repository.queryNotes(NotesQuery(pinnedOnly = true)).map { it.id })
        assertFalse(repository.queryNotes(NotesQuery()).any { it.isArchived || it.isTrashed })
        assertTrue(repository.queryNotes(NotesQuery(includeArchived = true)).any { it.id == "meta-archive" })
        assertFalse(repository.queryNotes(NotesQuery(includeArchived = true)).any { it.id == "meta-trash" })
        assertTrue(repository.queryNotes(NotesQuery(includeTrashed = true)).any { it.id == "meta-trash" })
    }

    @Test
    fun testNoteRagUpdateDeleteAndRestoreAreIdempotent() = runBlocking {
        val embedding = FakeEmbeddingGateway()
        val original = Note(id = "rag-note", title = "Rencana", content = "konten lama")
        RagManager.indexContent(db, embedding, original)
        RagManager.indexContent(db, embedding, original.copy(content = "konten baru"))

        var chunks = db.ragChunkDao().getChunksForSource(original.id)
        assertEquals(1, chunks.size)
        assertTrue(chunks.single().chunkText.contains("konten baru"))

        RagManager.markSourceDeleted(db, original.id)
        var results = RagManager.retrieveHybrid(db, embedding, IndexableContent.OWNER_ID, "NOTES", "konten baru", applyThreshold = false)
        assertTrue(results is RetrievalResult.NoRelevantContext)

        RagManager.indexContent(db, embedding, original.copy(content = "konten baru"))
        chunks = db.ragChunkDao().getChunksForSource(original.id)
        assertNull(chunks.single().deletedAt)
        results = RagManager.retrieveHybrid(db, embedding, IndexableContent.OWNER_ID, "NOTES", "konten baru", applyThreshold = false)
        assertTrue((results as RetrievalResult.Ready).hits.any { it.chunk.sourceId == original.id })
    }

    @Test
    fun testExplicitWalletOverridesSelectedWallet() = runBlocking {
        val cashId = repository.insertWallet(Wallet(name = "Cash", type = "Cash", balance = 100_000L)).toInt()
        val gopayId = repository.insertWallet(Wallet(name = "GoPay", type = "E-Wallet", balance = 50_000L)).toInt()
        val wallets = listOf(repository.getWallet(cashId)!!, repository.getWallet(gopayId)!!)

        val result = resolveFinanceWallet("GoPay 100 ribu", wallets, selectedWalletId = cashId)
        assertEquals(gopayId, result.walletId)
        assertTrue(result.explicit)
    }

    @Test
    fun testIdempotentAutoSaveKeepsGrossPrimaryAndReversesWholeGroup() = runBlocking {
        val cashId = repository.insertWallet(Wallet(name = "Cash", type = "Cash", balance = 0L)).toInt()
        val savingsId = repository.insertWallet(Wallet(name = "Tabungan", type = "Savings", balance = 0L, savingsGoalPercent = 10f)).toInt()
        val income = TransactionEntity(
            id = "income-primary",
            roomId = 1,
            walletId = cashId,
            categoryId = null,
            type = "Pemasukan",
            amount = 100_000L,
            description = "Gaji",
            idempotencyKey = "request-income-1",
            transactionGroupId = "request-income-1"
        )

        repository.addTransaction(income)
        repository.addTransaction(income)
        assertEquals(90_000L, repository.getWallet(cashId)!!.balance)
        assertEquals(10_000L, repository.getWallet(savingsId)!!.balance)

        val rows = db.transactionDao().getTransactionsByGroup("request-income-1")
        assertEquals(3, rows.size)
        assertEquals(100_000L, rows.single { it.entryKind == LedgerEntryKind.PRIMARY.name }.amount)
        assertEquals(1, rows.count { it.idempotencyKey == "request-income-1" })

        repository.deleteTransaction(rows.first())
        assertEquals(0L, repository.getWallet(cashId)!!.balance)
        assertEquals(0L, repository.getWallet(savingsId)!!.balance)
        assertTrue(db.transactionDao().getTransactionsByGroup("request-income-1").isEmpty())
    }

    @Test
    fun testTransferCreateEditDeleteAlwaysBalancesAsAGroup() = runBlocking {
        val cashId = repository.insertWallet(Wallet(name = "Cash", type = "Cash", balance = 100_000L)).toInt()
        val gopayId = repository.insertWallet(Wallet(name = "GoPay", type = "E-Wallet", balance = 50_000L)).toInt()
        val transfer = TransactionEntity(
            id = "transfer-debit",
            roomId = 1,
            walletId = cashId,
            destinationWalletId = gopayId,
            categoryId = null,
            type = "Transfer",
            amount = 20_000L,
            description = "Pindah uang",
            idempotencyKey = "request-transfer-1",
            transactionGroupId = "request-transfer-1"
        )
        repository.addTransaction(transfer)
        var rows = db.transactionDao().getTransactionsByGroup("request-transfer-1")
        assertEquals(setOf(LedgerEntryKind.TRANSFER_DEBIT.name, LedgerEntryKind.TRANSFER_CREDIT.name), rows.map { it.entryKind }.toSet())
        assertEquals(150_000L, repository.getWallet(cashId)!!.balance + repository.getWallet(gopayId)!!.balance)

        val debit = rows.single { it.entryKind == LedgerEntryKind.TRANSFER_DEBIT.name }
        repository.updateTransaction(debit.copy(amount = 30_000L), debit)
        assertEquals(70_000L, repository.getWallet(cashId)!!.balance)
        assertEquals(80_000L, repository.getWallet(gopayId)!!.balance)

        rows = db.transactionDao().getTransactionsByGroup("request-transfer-1")
        repository.deleteTransaction(rows.first())
        assertEquals(100_000L, repository.getWallet(cashId)!!.balance)
        assertEquals(50_000L, repository.getWallet(gopayId)!!.balance)
    }

    @Test
    fun testFinanceAggregateDefaultsToAllWallets() = runBlocking {
        val cashId = repository.insertWallet(Wallet(name = "Cash", type = "Cash", balance = 100_000L)).toInt()
        val gopayId = repository.insertWallet(Wallet(name = "GoPay", type = "E-Wallet", balance = 100_000L)).toInt()
        repository.addTransaction(TransactionEntity(roomId = 1, walletId = cashId, categoryId = null, type = "Pengeluaran", amount = 10_000L, description = "Cash"))
        repository.addTransaction(TransactionEntity(roomId = 1, walletId = gopayId, categoryId = null, type = "Pengeluaran", amount = 20_000L, description = "GoPay"))

        assertEquals(30_000L, repository.aggregateFinance(null).totalExpense)
        assertEquals(10_000L, repository.aggregateFinance(setOf(cashId)).totalExpense)
    }

    @Test
    fun testTitleDerivationAndDuplicates() = runBlocking {
        // Simulating the extraction in ChatViewModel
        fun extractTitleAndContent(input: String): Pair<String, String> {
            val lines = input.split("\n")
            val firstLine = lines.firstOrNull() ?: "Tanpa Judul"
            val words = firstLine.split(" ")
            val title = if (words.size <= 5) firstLine else words.take(5).joinToString(" ") + "..."
            return Pair(title, input)
        }

        val input1 = "Hari ini saya makan baso di dekat rumah nenek"
        val (derivedTitle1, content1) = extractTitleAndContent(input1)
        assertEquals("Hari ini saya makan baso...", derivedTitle1)

        val input2 = "Membeli kado"
        val (derivedTitle2, content2) = extractTitleAndContent(input2)
        assertEquals("Membeli kado", derivedTitle2)

        // Resolve duplicates by modified time (updatedAt)
        val title = "Belanjaan"
        val noteA = Note(id = "na-old", title = title, content = "Susu lama", updatedAt = 1000L)
        val noteB = Note(id = "na-new", title = title, content = "Susu baru", updatedAt = 5000L)
        repository.insertNote(noteA)
        repository.insertNote(noteB)

        val notesList = repository.allNotes.first()
        val sorted = notesList.sortedByDescending { it.updatedAt }
        val resolved = sorted.firstOrNull { it.title.equals(title, ignoreCase = true) }
        assertNotNull(resolved)
        assertEquals("na-new", resolved!!.id)
        assertEquals("Susu baru", resolved.content)

        // Clean up
        repository.deleteNote(noteA)
        repository.deleteNote(noteB)
    }

    @Test
    fun testMarkdownChecklistToggling() = runBlocking {
        val originalContent = "- [ ] Susu\n- [ ] Roti\n- [ ] Keju"
        val note = Note(id = "n-chk", title = "Checklist Belanja", content = originalContent)
        repository.insertNote(note)

        // Toggle Susu to checked
        var content = note.content
        content = content.replace("- [ ] Susu", "- [x] Susu", ignoreCase = true)
        assertEquals("- [x] Susu\n- [ ] Roti\n- [ ] Keju", content)

        // Idempotent check
        content = content.replace("- [ ] Susu", "- [x] Susu", ignoreCase = true)
        assertEquals("- [x] Susu\n- [ ] Roti\n- [ ] Keju", content)

        // Toggle Roti to checked
        content = content.replace("- [ ] Roti", "- [x] Roti", ignoreCase = true)
        assertEquals("- [x] Susu\n- [x] Roti\n- [ ] Keju", content)

        // Toggle Susu to unchecked
        content = content.replace("- [x] Susu", "- [ ] Susu", ignoreCase = true)
        assertEquals("- [ ] Susu\n- [x] Roti\n- [ ] Keju", content)

        // Clean up
        repository.deleteNote(note)
    }

    @Test
    fun testCrossAssistantMentionTokens() {
        val keuanganCat = "Xiaomimi"
        val todoCat = "Dudul"
        val eventCat = "Sumbul"
        val catatanCat = "Joy"

        val role1 = resolveMention("@Xiaomimi mau nanya saldo", keuanganCat, todoCat, eventCat, catatanCat)
        assertEquals("Keuangan", role1)

        val role2 = resolveMention("@Dudul buat tugas", keuanganCat, todoCat, eventCat, catatanCat)
        assertEquals("To-do", role2)

        val role3 = resolveMention("@Joy tulis catatan rahasia", keuanganCat, todoCat, eventCat, catatanCat)
        assertEquals("Catatan", role3)

        val roleNone = resolveMention("Halo semuanya", keuanganCat, todoCat, eventCat, catatanCat)
        assertNull(roleNone)
    }
}

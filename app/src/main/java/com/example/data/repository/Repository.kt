package com.example.data.repository

import com.example.data.local.*
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import com.example.core.rag.IndexableContent
import com.example.parser.CalendarQuery
import com.example.parser.withStructuredTime

class CatAssistantRepository(private val db: AppDatabase) : FinanceRepository, TodoRepository, EventRepository, NotesRepository {

    private val walletDao = db.walletDao()
    private val categoryDao = db.categoryDao()
    private val roomDao = db.roomDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val debtDao = db.debtDao()
    private val recurringDao = db.recurringTransactionDao()
    private val savingsDao = db.savingsGoalDao()
    private val settingDao = db.settingDao()
    private val todoTaskDao = db.todoTaskDao()
    private val todoProjectDao = db.todoProjectDao()
    private val todoLabelDao = db.todoLabelDao()
    private val todoTaskLabelDao = db.todoTaskLabelDao()
    private val todoCalendarDao = db.todoCalendarDao()
    private val catEventDao = db.catEventDao()
    private val eventReminderDao = db.eventReminderDao()
    private val eventExceptionDao = db.eventExceptionDao()
    private val noteDao = db.noteDao()
    private val noteFolderDao = db.noteFolderDao()
    private val noteTagDao = db.noteTagDao()

    // --- Backward compatibility property flows ---
    val allCategories: Flow<List<Category>> get() = getAllCategoriesFlow()
    val allWallets: Flow<List<Wallet>> get() = getAllWalletsFlow()
    val allBudgets: Flow<List<Budget>> get() = getAllBudgetsFlow()
    val allDebts: Flow<List<Debt>> get() = getAllDebtsFlow()
    val allSavingsGoals: Flow<List<SavingsGoal>> get() = getAllSavingsGoalsFlow()
    val allRecurring: Flow<List<RecurringTransaction>> get() = getAllRecurringFlow()
    val allTransactions: Flow<List<TransactionEntity>> get() = getAllTransactionsFlow()

    // --- Wallets ---
    override fun getAllWalletsFlow(assistantId: String, roleId: String): Flow<List<Wallet>> = 
        walletDao.getAllWalletsFlow(assistantId, roleId)
    override suspend fun getWallet(id: Int, assistantId: String, roleId: String): Wallet? = 
        walletDao.getWalletById(id, assistantId, roleId)
    override suspend fun insertWallet(wallet: Wallet): Long {
        require(wallet.name.isNotBlank()) { "Nama dompet tidak boleh kosong meow!" }
        require(wallet.balance >= 0) { "Saldo dompet tidak boleh negatif meow!" }
        return walletDao.insertWallet(wallet)
    }
    override suspend fun updateWallet(wallet: Wallet) {
        require(wallet.name.isNotBlank()) { "Nama dompet tidak boleh kosong meow!" }
        require(wallet.balance >= 0) { "Saldo dompet tidak boleh negatif meow!" }
        walletDao.updateWallet(wallet)
    }
    override suspend fun deleteWallet(wallet: Wallet) {
        val references = transactionDao.countWalletReferences(wallet.id) +
            recurringDao.countWalletReferences(wallet.id) +
            savingsDao.countWalletReferences(wallet.id) +
            budgetDao.countWalletReferences(wallet.id)
        require(references == 0) {
            "Wallet masih dipakai transaksi, anggaran, tabungan, atau transaksi berulang. Hapus keterkaitannya terlebih dahulu."
        }
        walletDao.deleteWallet(wallet)
    }

    // --- Categories ---
    override fun getAllCategoriesFlow(assistantId: String, roleId: String): Flow<List<Category>> = 
        categoryDao.getAllCategoriesFlow(assistantId, roleId)
    override suspend fun getCategory(id: Int, assistantId: String, roleId: String): Category? = 
        categoryDao.getCategoryById(id, assistantId, roleId)
    override suspend fun insertCategory(category: Category): Long {
        require(category.name.isNotBlank()) { "Nama kategori tidak boleh kosong meow!" }
        return categoryDao.insertCategory(category)
    }
    override suspend fun updateCategory(category: Category) {
        require(category.name.isNotBlank()) { "Nama kategori tidak boleh kosong meow!" }
        categoryDao.updateCategory(category)
    }
    override suspend fun deleteCategory(category: Category) {
        val references = transactionDao.countCategoryReferences(category.id) +
            recurringDao.countCategoryReferences(category.id) +
            budgetDao.countCategoryReferences(category.id)
        require(references == 0) {
            "Kategori masih dipakai transaksi, anggaran, atau transaksi berulang. Arsipkan daripada menghapusnya."
        }
        categoryDao.deleteCategory(category)
    }

    // --- Rooms ---
    val allRooms: Flow<List<RoomEntity>> = roomDao.getAllActiveRoomsFlow()
    suspend fun getRoom(id: Int) = roomDao.getRoomById(id)
    suspend fun insertRoom(room: RoomEntity) = roomDao.insertRoom(room)
    suspend fun updateRoom(room: RoomEntity) = roomDao.updateRoom(room)
    suspend fun deleteRoom(id: Int) = db.withTransaction {
        // Deleting ledger rows directly corrupts wallet balances. Reverse each group first.
        transactionDao.getTransactionsByRoom(id)
            .distinctBy { it.transactionGroupId ?: it.id }
            .forEach { deleteTransaction(it) }
        roomDao.deleteRoomById(id)
    }

    // --- Budgets ---
    override fun getAllBudgetsFlow(assistantId: String, roleId: String): Flow<List<Budget>> = 
        budgetDao.getAllBudgetsFlow(assistantId, roleId)
    override suspend fun insertBudget(budget: Budget): Long {
        require(budget.amount > 0) { "Anggaran harus lebih besar dari 0 meow!" }
        return budgetDao.insertBudget(budget)
    }
    override suspend fun updateBudget(budget: Budget) {
        require(budget.amount > 0) { "Anggaran harus lebih besar dari 0 meow!" }
        budgetDao.updateBudget(budget)
    }
    override suspend fun deleteBudget(budget: Budget) = budgetDao.deleteBudget(budget)

    // --- Debts ---
    override fun getAllDebtsFlow(assistantId: String, roleId: String): Flow<List<Debt>> = 
        debtDao.getAllDebtsFlow(assistantId, roleId)
    override suspend fun getDebt(id: Int, assistantId: String, roleId: String): Debt? = 
        debtDao.getDebtById(id, assistantId, roleId)
    override suspend fun insertDebt(debt: Debt): Long {
        require(debt.name.isNotBlank()) { "Nama utang tidak boleh kosong meow!" }
        require(debt.totalBill > 0) { "Total utang harus lebih besar dari 0 meow!" }
        return debtDao.insertDebt(debt)
    }
    override suspend fun updateDebt(debt: Debt) {
        require(debt.name.isNotBlank()) { "Nama utang tidak boleh kosong meow!" }
        require(debt.totalBill > 0) { "Total utang harus lebih besar dari 0 meow!" }
        debtDao.updateDebt(debt)
    }
    override suspend fun deleteDebt(debt: Debt) = debtDao.deleteDebt(debt)

    // --- Savings Goals ---
    override fun getAllSavingsGoalsFlow(assistantId: String, roleId: String): Flow<List<SavingsGoal>> = 
        savingsDao.getAllSavingsGoalsFlow(assistantId, roleId)
    override suspend fun getSavingsGoal(id: Int, assistantId: String, roleId: String): SavingsGoal? = 
        savingsDao.getSavingsGoalById(id, assistantId, roleId)
    override suspend fun insertSavingsGoal(goal: SavingsGoal): Long {
        require(goal.name.isNotBlank()) { "Nama tabungan tidak boleh kosong meow!" }
        require(goal.targetAmount > 0) { "Target tabungan harus lebih besar dari 0 meow!" }
        return savingsDao.insertSavingsGoal(goal)
    }
    override suspend fun updateSavingsGoal(goal: SavingsGoal) {
        require(goal.name.isNotBlank()) { "Nama tabungan tidak boleh kosong meow!" }
        require(goal.targetAmount > 0) { "Target tabungan harus lebih besar dari 0 meow!" }
        savingsDao.updateSavingsGoal(goal)
    }
    override suspend fun deleteSavingsGoal(goal: SavingsGoal) = savingsDao.deleteSavingsGoal(goal)

    // --- Recurring ---
    override fun getAllRecurringFlow(assistantId: String, roleId: String): Flow<List<RecurringTransaction>> = 
        recurringDao.getAllRecurringFlow(assistantId, roleId)
    override suspend fun insertRecurring(rec: RecurringTransaction): Long {
        require(rec.description.isNotBlank()) { "Keterangan tidak boleh kosong meow!" }
        require(rec.amount > 0) { "Jumlah harus lebih besar dari 0 meow!" }
        return recurringDao.insertRecurring(rec)
    }
    override suspend fun updateRecurring(rec: RecurringTransaction) {
        require(rec.description.isNotBlank()) { "Keterangan tidak boleh kosong meow!" }
        require(rec.amount > 0) { "Jumlah harus lebih besar dari 0 meow!" }
        recurringDao.updateRecurring(rec)
    }
    override suspend fun deleteRecurring(rec: RecurringTransaction) = recurringDao.deleteRecurring(rec)

    // --- Settings (Singletons) ---
    val appSetting: Flow<AppSetting?> = settingDao.getSettingFlow()
    suspend fun getSetting() = settingDao.getSetting()
    suspend fun updateSetting(setting: AppSetting) = settingDao.insertSetting(setting)

    // --- Transactions & Advanced Business Logic ---
    override fun getAllTransactionsFlow(assistantId: String, roleId: String): Flow<List<TransactionEntity>> = 
        transactionDao.getAllTransactionsFlow(assistantId, roleId)
    override fun getTransactionsByRoom(roomId: Int, assistantId: String, roleId: String): Flow<List<TransactionEntity>> = 
        transactionDao.getTransactionsByRoomFlow(roomId, assistantId, roleId)

    suspend fun getTransactionById(id: String, assistantId: String = "cat_assistant", roleId: String = "FINANCE") = 
        transactionDao.getTransactionById(id, assistantId, roleId)

    override suspend fun addTransaction(tx: TransactionEntity): Long = db.withTransaction {
        require(tx.amount > 0) { "Jumlah transaksi harus lebih besar dari 0 meow!" }
        tx.idempotencyKey?.let { key ->
            transactionDao.getTransactionByIdempotencyKey(key)?.let { existing ->
                return@withTransaction existing.id.hashCode().toLong()
            }
        }

        val groupId = tx.transactionGroupId ?: UUID.randomUUID().toString()
        val source = walletDao.getWalletById(tx.walletId, tx.assistantId, tx.roleId)
            ?: throw IllegalArgumentException("Dompet sumber tidak ditemukan meow!")
        val entries = mutableListOf<TransactionEntity>()

        if (tx.type == "Transfer") {
            val destinationId = requireNotNull(tx.destinationWalletId) { "Dompet tujuan wajib dipilih meow!" }
            require(destinationId != tx.walletId) { "Transfer ke dompet yang sama tidak diperbolehkan meow!" }
            walletDao.getWalletById(destinationId, tx.assistantId, tx.roleId)
                ?: throw IllegalArgumentException("Dompet tujuan tidak ditemukan meow!")
            entries += tx.copy(transactionGroupId = groupId, entryKind = LedgerEntryKind.TRANSFER_DEBIT.name)
            entries += tx.copy(
                id = UUID.randomUUID().toString(),
                walletId = destinationId,
                destinationWalletId = tx.walletId,
                description = "Masuk transfer: ${tx.description}",
                idempotencyKey = null,
                transactionGroupId = groupId,
                entryKind = LedgerEntryKind.TRANSFER_CREDIT.name
            )
        } else {
            entries += tx.copy(transactionGroupId = groupId, entryKind = LedgerEntryKind.PRIMARY.name)
            if (tx.type == "Pemasukan") {
                val savingsWallet = walletDao.getAllWallets(tx.assistantId, tx.roleId)
                    .firstOrNull { it.id != tx.walletId && it.type == "Savings" && it.savingsGoalPercent > 0 }
                if (savingsWallet != null) {
                    val savedAmount = (tx.amount * (savingsWallet.savingsGoalPercent / 100f)).toLong()
                    if (savedAmount > 0L) {
                        entries += tx.copy(
                            id = UUID.randomUUID().toString(),
                            type = "Transfer",
                            amount = savedAmount,
                            destinationWalletId = savingsWallet.id,
                            description = "Auto-save debit: ${tx.description}",
                            idempotencyKey = null,
                            transactionGroupId = groupId,
                            entryKind = LedgerEntryKind.AUTOSAVE_DEBIT.name
                        )
                        entries += tx.copy(
                            id = UUID.randomUUID().toString(),
                            walletId = savingsWallet.id,
                            type = "Transfer",
                            amount = savedAmount,
                            destinationWalletId = tx.walletId,
                            description = "Auto-save credit: ${tx.description}",
                            idempotencyKey = null,
                            transactionGroupId = groupId,
                            entryKind = LedgerEntryKind.AUTOSAVE_CREDIT.name
                        )
                    }
                }
            }
        }

        entries.groupBy { it.walletId }.forEach { (walletId, rows) ->
            val wallet = walletDao.getWalletById(walletId, tx.assistantId, tx.roleId)
                ?: throw IllegalArgumentException("Dompet tidak ditemukan meow!")
            val positive = rows.sumOf { ledgerDelta(it).coerceAtLeast(0L) }
            val debit = rows.sumOf { (-ledgerDelta(it)).coerceAtLeast(0L) }
            require(wallet.balance + positive >= debit) { "Saldo tidak cukup meow!" }
        }

        var firstInsert = 0L
        entries.forEachIndexed { index, entry ->
            applyLedgerEntry(entry, reverse = false)
            val inserted = transactionDao.insertTransaction(entry)
            if (index == 0) firstInsert = inserted
        }
        firstInsert
    }

    override suspend fun addTransactionsBatch(
        transactions: List<TransactionEntity>,
        batchRequestId: String
    ): List<Long> = db.withTransaction {
        require(transactions.isNotEmpty()) { "Batch transaksi kosong." }
        require(transactions.mapNotNull { it.idempotencyKey }.distinct().size == transactions.size) {
            "Setiap transaksi batch wajib memiliki idempotency key unik."
        }
        // Validate the complete batch before the first write. The outer Room
        // transaction also rolls back ledger changes if any row fails later.
        transactions.forEach { tx ->
            require(tx.amount > 0) { "Nominal transaksi batch harus lebih dari 0." }
            require(tx.idempotencyKey?.startsWith("$batchRequestId:") == true) {
                "Idempotency key batch tidak valid."
            }
            requireNotNull(walletDao.getWalletById(tx.walletId, tx.assistantId, tx.roleId)) {
                "Dompet batch tidak ditemukan."
            }
        }
        transactions.map { addTransaction(it) }
    }

    private suspend fun applyLedgerEntry(entry: TransactionEntity, reverse: Boolean) {
        val wallet = walletDao.getWalletById(entry.walletId, entry.assistantId, entry.roleId)
            ?: throw IllegalArgumentException("Dompet ledger tidak ditemukan meow!")
        val rawDelta = ledgerDelta(entry)
        val delta = if (reverse) -rawDelta else rawDelta
        walletDao.updateWallet(wallet.copy(balance = wallet.balance + delta))
        if (entry.entryKind == LedgerEntryKind.PRIMARY.name && entry.type == "Pengeluaran" && entry.debtId != null) {
            debtDao.getDebtById(entry.debtId, entry.assistantId, entry.roleId)?.let { debt ->
                val paid = if (reverse) debt.paidSoFar - entry.amount else debt.paidSoFar + entry.amount
                val safePaid = paid.coerceAtLeast(0L)
                debtDao.updateDebt(debt.copy(paidSoFar = safePaid, isPaidOff = safePaid >= debt.totalBill))
            }
        }
    }

    private fun ledgerDelta(entry: TransactionEntity): Long = when (entry.entryKind) {
        LedgerEntryKind.TRANSFER_DEBIT.name, LedgerEntryKind.AUTOSAVE_DEBIT.name -> -entry.amount
        LedgerEntryKind.TRANSFER_CREDIT.name, LedgerEntryKind.AUTOSAVE_CREDIT.name -> entry.amount
        else -> when (entry.type) {
            "Pemasukan" -> entry.amount
            "Pengeluaran" -> -entry.amount
            "Transfer" -> -entry.amount // legacy compatibility
            else -> 0L
        }
    }

    override suspend fun deleteTransaction(tx: TransactionEntity): Unit = db.withTransaction {
        val groupId = tx.transactionGroupId ?: tx.id
        val entries = transactionDao.getTransactionsByGroup(groupId).ifEmpty { listOf(tx) }
        entries.asReversed().forEach { entry -> applyLedgerEntry(entry, reverse = true) }
        if (entries.size == 1 && entries.single().transactionGroupId == null) {
            transactionDao.deleteTransaction(entries.single())
        } else {
            transactionDao.deleteTransactionGroup(groupId)
        }
    }

    override suspend fun updateTransaction(newTx: TransactionEntity, oldTx: TransactionEntity): Unit = db.withTransaction {
        deleteTransaction(oldTx)
        addTransaction(
            newTx.copy(
                transactionGroupId = oldTx.transactionGroupId ?: oldTx.id,
                entryKind = LedgerEntryKind.PRIMARY.name
            )
        )
    }

    override suspend fun aggregateFinance(walletIds: Set<Int>?): FinanceAggregate {
        return aggregateFinance(FinanceQuery(walletIds = walletIds))
    }

    override suspend fun aggregateFinance(query: FinanceQuery): FinanceAggregate {
        val categories = query.categoryIds.orEmpty().toList()
        return query.walletIds?.let { ids ->
            if (ids.isEmpty()) FinanceAggregate(0L, 0L)
            else transactionDao.aggregateWallets(ids.toList(), query.startInclusive, query.endExclusive, categories, query.categoryIds == null)
        } ?: transactionDao.aggregateAllWallets(query.startInclusive, query.endExclusive, categories, query.categoryIds == null)
    }

    suspend fun reconcileWallet(walletId: Int, actualBalance: Long, roomId: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Boolean = db.withTransaction {
        val wallet = walletDao.getWalletById(walletId, assistantId, roleId) ?: return@withTransaction false
        val diff = actualBalance - wallet.balance
        if (diff != 0L) {
            val type = if (diff > 0) "Pemasukan" else "Pengeluaran"
            val absDiff = kotlin.math.abs(diff)
            val tx = TransactionEntity(
                roomId = roomId,
                walletId = walletId,
                categoryId = null,
                type = type,
                amount = absDiff,
                description = "Rekonsiliasi Saldo: ${wallet.name}",
                assistantId = assistantId,
                roleId = roleId,
                sourceContext = "manual"
            )
            addTransaction(tx)
        }
        true
    }

    suspend fun recordDebtPayment(debtId: Int, walletId: Int, amount: Long, roomId: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Boolean = db.withTransaction {
        val tx = TransactionEntity(
            roomId = roomId,
            walletId = walletId,
            categoryId = null,
            type = "Pengeluaran",
            amount = amount,
            description = "Bayar Cicilan Utang",
            debtId = debtId,
            assistantId = assistantId,
            roleId = roleId,
            sourceContext = "manual"
        )
        addTransaction(tx)
        true
    }

    suspend fun addSavingsContribution(goalId: Int, walletId: Int, amount: Long, roomId: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Boolean = db.withTransaction {
        val goal = savingsDao.getSavingsGoalById(goalId, assistantId, roleId) ?: return@withTransaction false
        val sourceWallet = walletDao.getWalletById(walletId, assistantId, roleId) ?: return@withTransaction false
        val destWallet = walletDao.getWalletById(goal.savingsWalletId, assistantId, roleId) ?: return@withTransaction false
        
        val tx = TransactionEntity(
            roomId = roomId,
            walletId = walletId,
            categoryId = null,
            type = "Transfer",
            amount = amount,
            description = "Menabung untuk: ${goal.name}",
            destinationWalletId = destWallet.id,
            assistantId = assistantId,
            roleId = roleId,
            sourceContext = "manual"
        )
        addTransaction(tx)
        true
    }

    suspend fun populateDefaults() {
        // Seed default Setting
        if (settingDao.getSetting() == null) {
            settingDao.insertSetting(AppSetting())
        }

        // Seed default Room
        val roomsList = roomDao.getAllRooms()
        if (roomsList.isEmpty()) {
            roomDao.insertRoom(RoomEntity(name = "Utama", isPinned = true))
        }

        // Never identify test data by wallet name or balance; it could be real user money.
        val updatedWalletsList = walletDao.getAllWallets()
        if (updatedWalletsList.isEmpty()) {
            walletDao.insertWallet(Wallet(name = "Cash", type = "Cash", balance = 0L, position = 0))
        }

        // Seed default Categories
        val cats = categoryDao.getAllCategories()
        if (cats.isEmpty()) {
            categoryDao.insertCategory(Category(name = "Makanan", color = "#FF8A80", icon = "restaurant", isQtyOn = true))
            categoryDao.insertCategory(Category(name = "Transport", color = "#82B1FF", icon = "directions_car", isQtyOn = false))
            categoryDao.insertCategory(Category(name = "Belanja", color = "#B388FF", icon = "shopping_bag", isQtyOn = false))
            categoryDao.insertCategory(Category(name = "Hiburan", color = "#FFD180", icon = "sports_esports", isQtyOn = false))
            categoryDao.insertCategory(Category(name = "Tagihan", color = "#A7FFEB", icon = "receipt", isQtyOn = false))
        }

        // Seed default projects
        val projectsList = todoProjectDao.getAllProjects()
        if (projectsList.isEmpty()) {
            todoProjectDao.insertProject(TodoProject(name = "Pribadi", color = "#64B5F6"))
            todoProjectDao.insertProject(TodoProject(name = "Pekerjaan", color = "#81C784"))
            todoProjectDao.insertProject(TodoProject(name = "Belanja", color = "#FFD54F"))
        }

        // Seed default labels
        val labelsList = todoLabelDao.getAllLabels()
        if (labelsList.isEmpty()) {
            todoLabelDao.insertLabel(TodoLabel(name = "Penting", color = "#FF8A80"))
            todoLabelDao.insertLabel(TodoLabel(name = "Mendesak", color = "#FF5252"))
            todoLabelDao.insertLabel(TodoLabel(name = "Santai", color = "#B388FF"))
        }

        // Seed default calendars
        val calendarsList = todoCalendarDao.getAllCalendars()
        if (calendarsList.isEmpty()) {
            todoCalendarDao.insertCalendar(TodoCalendar(name = "Utama", color = "#4CAF50"))
            todoCalendarDao.insertCalendar(TodoCalendar(name = "Kerja", color = "#2196F3"))
            todoCalendarDao.insertCalendar(TodoCalendar(name = "Pribadi", color = "#9C27B0"))
        }

        // Seed default note folders
        val noteFoldersList = noteFolderDao.getAllFolders().firstOrNull() ?: emptyList()
        if (noteFoldersList.isEmpty()) {
            noteFolderDao.insertFolder(NoteFolder(name = "Utama", color = "#4CAF50"))
            noteFolderDao.insertFolder(NoteFolder(name = "Kerja", color = "#2196F3"))
            noteFolderDao.insertFolder(NoteFolder(name = "Pribadi", color = "#9C27B0"))
        }

        // Seed default note tags
        val noteTagsList = noteTagDao.getAllTags().firstOrNull() ?: emptyList()
        if (noteTagsList.isEmpty()) {
            noteTagDao.insertTag(NoteTag(name = "Catatan", color = "#81C784"))
            noteTagDao.insertTag(NoteTag(name = "Inspirasi", color = "#FFD54F"))
            noteTagDao.insertTag(NoteTag(name = "Penting", color = "#FF8A80"))
        }
    }

    override suspend fun populateDefaultsForCatAndRole(catName: String, roleId: String) {
        val ownerId = IndexableContent.OWNER_ID
        val normalizedRole = IndexableContent.normalizeRoleId(roleId)
        // Persona names are presentation only; defaults belong to the stable local owner.
        val currentWallets = walletDao.getAllWallets(ownerId, normalizedRole)
        if (currentWallets.isEmpty()) {
            walletDao.insertWallet(
                Wallet(
                    name = "Cash",
                    type = "Cash",
                    balance = 0L,
                    position = 0,
                    assistantId = ownerId,
                    roleId = normalizedRole
                )
            )
        }

        // Seed default Categories if empty for this cat & role
        val currentCategories = categoryDao.getAllCategories(ownerId, normalizedRole)
        if (currentCategories.isEmpty()) {
            categoryDao.insertCategory(Category(name = "Makanan", color = "#FF8A80", icon = "restaurant", isQtyOn = true, assistantId = ownerId, roleId = normalizedRole))
            categoryDao.insertCategory(Category(name = "Transport", color = "#82B1FF", icon = "directions_car", isQtyOn = false, assistantId = ownerId, roleId = normalizedRole))
            categoryDao.insertCategory(Category(name = "Belanja", color = "#B388FF", icon = "shopping_bag", isQtyOn = false, assistantId = ownerId, roleId = normalizedRole))
            categoryDao.insertCategory(Category(name = "Hiburan", color = "#FFD180", icon = "sports_esports", isQtyOn = false, assistantId = ownerId, roleId = normalizedRole))
            categoryDao.insertCategory(Category(name = "Tagihan", color = "#A7FFEB", icon = "receipt", isQtyOn = false, assistantId = ownerId, roleId = normalizedRole))
        }
    }


    // --- To-do Engine ---
    override val allTodoTasks: Flow<List<TodoTask>> = todoTaskDao.getAllTasksFlow()
    override val allTodoProjects: Flow<List<TodoProject>> = todoProjectDao.getAllProjectsFlow()
    override val allTodoLabels: Flow<List<TodoLabel>> = todoLabelDao.getAllLabelsFlow()

    override suspend fun getTodoTask(id: String): TodoTask? = todoTaskDao.getTaskById(id)
    override suspend fun insertTodoTask(task: TodoTask) = todoTaskDao.insertTask(task)
    override suspend fun updateTodoTask(task: TodoTask) = todoTaskDao.updateTask(task)
    override suspend fun deleteTodoTask(task: TodoTask) = todoTaskDao.deleteTask(task)

    override suspend fun getTodoProject(id: Int): TodoProject? = todoProjectDao.getProjectById(id)
    override suspend fun insertTodoProject(project: TodoProject): Long = todoProjectDao.insertProject(project)
    override suspend fun deleteTodoProject(project: TodoProject) = todoProjectDao.deleteProject(project)

    override suspend fun getTodoLabel(id: Int): TodoLabel? = todoLabelDao.getLabelById(id)
    override suspend fun insertTodoLabel(label: TodoLabel): Long = todoLabelDao.insertLabel(label)
    override suspend fun deleteTodoLabel(label: TodoLabel) = todoLabelDao.deleteLabel(label)

    override suspend fun getLabelsForTask(taskId: String): List<TodoLabel> {
        val crossRefs = todoTaskLabelDao.getLabelsForTask(taskId)
        return crossRefs.mapNotNull { todoLabelDao.getLabelById(it.labelId) }
    }

    override suspend fun associateTaskWithLabel(taskId: String, labelId: Int) {
        todoTaskLabelDao.insertTaskLabel(TodoTaskLabelCrossRef(taskId, labelId))
    }

    suspend fun clearTaskLabels(taskId: String) {
        todoTaskLabelDao.deleteLabelsByTask(taskId)
    }

    // --- Event Engine ---
    override val allEvents: Flow<List<CatEvent>> = catEventDao.getAllEventsFlow()
    override val allEventReminders: Flow<List<EventReminder>> = eventReminderDao.getAllRemindersFlow()
    override val allCalendars: Flow<List<TodoCalendar>> = todoCalendarDao.getAllCalendarsFlow()

    override suspend fun getEvent(id: String): CatEvent? = catEventDao.getEventById(id)
    override suspend fun insertEvent(event: CatEvent) {
        val previous = catEventDao.getEventById(event.id)
        val needsReparse = previous != null && (previous.date != event.date || previous.time != event.time || previous.zoneId != event.zoneId)
        val normalized = if (needsReparse) {
            event.copy(startEpochMillis = null, endEpochMillis = null).withStructuredTime()
        } else {
            event.withStructuredTime()
        }
        catEventDao.insertEvent(normalized)
    }
    override suspend fun updateEvent(event: CatEvent) {
        val normalized = event.copy(startEpochMillis = null, endEpochMillis = null).withStructuredTime()
        catEventDao.updateEvent(normalized)
    }
    override suspend fun deleteEvent(event: CatEvent) = catEventDao.deleteEvent(event)
    override suspend fun queryEvents(query: CalendarQuery): List<CatEvent> {
        val ranged = query.calendarIds?.let { ids ->
            if (ids.isEmpty()) emptyList() else catEventDao.queryOverlappingInCalendars(
                query.startMillis,
                query.endMillisExclusive,
                ids.toList()
            )
        } ?: catEventDao.queryOverlapping(query.startMillis, query.endMillisExclusive)
        return ranged.filter { event ->
            query.titleTerms.all { event.title.contains(it, ignoreCase = true) } &&
                query.locationTerms.all { event.location.contains(it, ignoreCase = true) }
        }
    }

    override suspend fun getCalendar(id: Int): TodoCalendar? = todoCalendarDao.getCalendarById(id)
    override suspend fun insertCalendar(calendar: TodoCalendar): Long = todoCalendarDao.insertCalendar(calendar)
    override suspend fun deleteCalendar(calendar: TodoCalendar) = todoCalendarDao.deleteCalendar(calendar)

    override suspend fun getRemindersForEvent(eventId: String): List<EventReminder> = eventReminderDao.getRemindersForEvent(eventId)
    override suspend fun insertEventReminder(reminder: EventReminder): Long = eventReminderDao.insertReminder(reminder)
    override suspend fun clearEventReminders(eventId: String) = eventReminderDao.deleteRemindersForEvent(eventId)

    override suspend fun getExceptionsForEvent(eventId: String): List<EventException> = eventExceptionDao.getExceptionsForEvent(eventId)
    override suspend fun insertEventException(exception: EventException): Long = eventExceptionDao.insertException(exception)

    // --- Notes Engine ---
    override val allNotes: Flow<List<Note>> = noteDao.getAllNotes()
    override val allNoteFolders: Flow<List<NoteFolder>> = noteFolderDao.getAllFolders()
    override val allNoteTags: Flow<List<NoteTag>> = noteTagDao.getAllTags()
    override val allNoteCrossRefs: Flow<List<NoteTagCrossRef>> = noteDao.getAllCrossRefsFlow()

    override suspend fun getNote(id: String): Note? = noteDao.getNoteById(id)
    override suspend fun insertNote(note: Note) = noteDao.insertNote(note)
    override suspend fun updateNote(note: Note) = noteDao.updateNote(note)
    override suspend fun deleteNote(note: Note) = noteDao.deleteNote(note)

    override suspend fun searchNotes(query: String): List<Note> {
        val ftsResults = noteDao.searchNotesFts(query)
        if (ftsResults.isNotEmpty()) return ftsResults
        return noteDao.searchNotesFallback(query)
    }

    override suspend fun queryNotes(query: NotesQuery): List<Note> {
        var candidates = noteDao.queryByVisibility(
            includeArchived = query.includeArchived,
            includeTrashed = query.includeTrashed,
            pinnedOnly = query.pinnedOnly
        )
        query.folderIds?.let { ids -> candidates = candidates.filter { it.folderId in ids } }
        query.tagIds?.let { ids ->
            val taggedNoteIds = if (ids.isEmpty()) emptySet() else noteDao.getNoteIdsForTags(ids.toList(), ids.size).toSet()
            candidates = candidates.filter { it.id in taggedNoteIds }
        }
        query.text?.trim()?.takeIf { it.isNotEmpty() }?.let { text ->
            candidates = candidates.filter {
                it.title.contains(text, ignoreCase = true) || it.content.contains(text, ignoreCase = true)
            }
        }
        return candidates
    }

    override suspend fun getRevisions(noteId: String): List<NoteRevision> = noteDao.getRevisionsForNote(noteId)
    override suspend fun insertRevision(revision: NoteRevision) = noteDao.insertRevision(revision)

    override suspend fun getAttachments(noteId: String): List<NoteAttachment> = noteDao.getAttachmentsForNote(noteId)
    override suspend fun insertAttachment(attachment: NoteAttachment) = noteDao.insertAttachment(attachment)
    override suspend fun deleteAttachment(attachment: NoteAttachment) = noteDao.deleteAttachment(attachment)

    override suspend fun getTagsForNote(noteId: String): List<NoteTag> = noteDao.getTagsForNote(noteId)
    override suspend fun insertNoteTagCrossRef(crossRef: NoteTagCrossRef) = noteDao.insertNoteTagCrossRef(crossRef)
    override suspend fun deleteNoteTagCrossRef(noteId: String, tagId: Int) = noteDao.deleteNoteTagCrossRef(noteId, tagId)
    override suspend fun clearNoteTags(noteId: String) = noteDao.clearNoteTags(noteId)

    override suspend fun insertNoteFolder(folder: NoteFolder): Long = noteFolderDao.insertFolder(folder)
    override suspend fun deleteNoteFolder(folder: NoteFolder) = noteFolderDao.deleteFolder(folder)

    override suspend fun insertNoteTag(tag: NoteTag): Long = noteTagDao.insertTag(tag)
    override suspend fun deleteNoteTag(tag: NoteTag) = noteTagDao.deleteTag(tag)
}

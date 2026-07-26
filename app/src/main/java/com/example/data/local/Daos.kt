package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WalletDao {
    @Query("SELECT * FROM wallets WHERE assistantId = :assistantId AND roleId = :roleId ORDER BY position ASC")
    fun getAllWalletsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<Wallet>>

    @Query("SELECT * FROM wallets WHERE assistantId = :assistantId AND roleId = :roleId ORDER BY position ASC")
    suspend fun getAllWallets(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): List<Wallet>

    @Query("SELECT * FROM wallets WHERE id = :id AND assistantId = :assistantId AND roleId = :roleId")
    suspend fun getWalletById(id: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Wallet?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallet(wallet: Wallet): Long

    @Update
    suspend fun updateWallet(wallet: Wallet)

    @Delete
    suspend fun deleteWallet(wallet: Wallet)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE isArchived = 0 AND assistantId = :assistantId AND roleId = :roleId")
    fun getAllCategoriesFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE assistantId = :assistantId AND roleId = :roleId")
    suspend fun getAllCategories(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): List<Category>

    @Query("SELECT * FROM categories WHERE id = :id AND assistantId = :assistantId AND roleId = :roleId")
    suspend fun getCategoryById(id: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Category?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: Category): Long

    @Update
    suspend fun updateCategory(category: Category)

    @Delete
    suspend fun deleteCategory(category: Category)
}

@Dao
interface RoomDao {
    @Query("SELECT * FROM rooms WHERE isArchived = 0 ORDER BY isPinned DESC, id ASC")
    fun getAllActiveRoomsFlow(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms")
    suspend fun getAllRooms(): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE id = :id")
    suspend fun getRoomById(id: Int): RoomEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoom(room: RoomEntity): Long

    @Update
    suspend fun updateRoom(room: RoomEntity)

    @Query("DELETE FROM rooms WHERE id = :id")
    suspend fun deleteRoomById(id: Int)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE roomId = :roomId ORDER BY timestamp ASC")
    suspend fun getTransactionsByRoom(roomId: Int): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions WHERE walletId = :walletId OR destinationWalletId = :walletId")
    suspend fun countWalletReferences(walletId: Int): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :categoryId")
    suspend fun countCategoryReferences(categoryId: Int): Int
    @Query("SELECT * FROM transactions WHERE roomId = :roomId AND assistantId = :assistantId AND roleId = :roleId ORDER BY timestamp DESC")
    fun getTransactionsByRoomFlow(roomId: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE assistantId = :assistantId AND roleId = :roleId ORDER BY timestamp DESC")
    fun getAllTransactionsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE assistantId = :assistantId AND roleId = :roleId ORDER BY timestamp DESC")
    suspend fun getAllTransactions(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id AND assistantId = :assistantId AND roleId = :roleId")
    suspend fun getTransactionById(id: String, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE idempotencyKey = :key")
    suspend fun getTransactionByIdempotencyKey(key: String): TransactionEntity?

    @Query("DELETE FROM transactions WHERE idempotencyKey = :key OR idempotencyKey LIKE :key || ':%' OR transactionGroupId = :key OR transactionGroupId LIKE :key || ':%'")
    suspend fun deleteTransactionsByRequestId(key: String)

    @Query("SELECT * FROM transactions WHERE idempotencyKey = :key OR idempotencyKey LIKE :key || ':%' OR transactionGroupId = :key OR transactionGroupId LIKE :key || ':%' ORDER BY timestamp ASC")
    suspend fun getTransactionsByRequestId(key: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE transactionGroupId = :groupId ORDER BY timestamp ASC")
    suspend fun getTransactionsByGroup(groupId: String): List<TransactionEntity>

    @Query("DELETE FROM transactions WHERE transactionGroupId = :groupId")
    suspend fun deleteTransactionGroup(groupId: String)

    @Query("""
        SELECT
          COALESCE(SUM(CASE WHEN type = 'Pemasukan' AND entryKind = 'PRIMARY' THEN amount ELSE 0 END), 0) AS totalIncome,
          COALESCE(SUM(CASE WHEN type = 'Pengeluaran' AND entryKind = 'PRIMARY' THEN amount ELSE 0 END), 0) AS totalExpense
        FROM transactions
        WHERE assistantId = :assistantId AND roleId = :roleId
          AND (:startInclusive IS NULL OR timestamp >= :startInclusive)
          AND (:endExclusive IS NULL OR timestamp < :endExclusive)
          AND (:ignoreCategories = 1 OR categoryId IN (:categoryIds))
    """)
    suspend fun aggregateAllWallets(startInclusive: Long?, endExclusive: Long?, categoryIds: List<Int>, ignoreCategories: Boolean, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): FinanceAggregate

    @Query("""
        SELECT
          COALESCE(SUM(CASE WHEN type = 'Pemasukan' AND entryKind = 'PRIMARY' THEN amount ELSE 0 END), 0) AS totalIncome,
          COALESCE(SUM(CASE WHEN type = 'Pengeluaran' AND entryKind = 'PRIMARY' THEN amount ELSE 0 END), 0) AS totalExpense
        FROM transactions
        WHERE assistantId = :assistantId AND roleId = :roleId AND walletId IN (:walletIds)
          AND (:startInclusive IS NULL OR timestamp >= :startInclusive)
          AND (:endExclusive IS NULL OR timestamp < :endExclusive)
          AND (:ignoreCategories = 1 OR categoryId IN (:categoryIds))
    """)
    suspend fun aggregateWallets(walletIds: List<Int>, startInclusive: Long?, endExclusive: Long?, categoryIds: List<Int>, ignoreCategories: Boolean, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): FinanceAggregate

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Delete
    suspend fun deleteTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE roomId = :roomId")
    suspend fun deleteTransactionsByRoom(roomId: Int)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()
}

@Dao
interface BudgetDao {
    @Query("SELECT COUNT(*) FROM budgets WHERE walletId = :walletId")
    suspend fun countWalletReferences(walletId: Int): Int

    @Query("SELECT COUNT(*) FROM budgets WHERE categoryId = :categoryId")
    suspend fun countCategoryReferences(categoryId: Int): Int
    @Query("SELECT * FROM budgets WHERE assistantId = :assistantId AND roleId = :roleId")
    fun getAllBudgetsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<Budget>>

    @Query("SELECT * FROM budgets WHERE assistantId = :assistantId AND roleId = :roleId")
    suspend fun getAllBudgets(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): List<Budget>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: Budget): Long

    @Update
    suspend fun updateBudget(budget: Budget)

    @Delete
    suspend fun deleteBudget(budget: Budget)
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts WHERE assistantId = :assistantId AND roleId = :roleId ORDER BY isPaidOff ASC, id DESC")
    fun getAllDebtsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<Debt>>

    @Query("SELECT * FROM debts WHERE assistantId = :assistantId AND roleId = :roleId ORDER BY isPaidOff ASC, id DESC")
    suspend fun getAllDebts(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): List<Debt>

    @Query("SELECT * FROM debts WHERE id = :id AND assistantId = :assistantId AND roleId = :roleId")
    suspend fun getDebtById(id: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Debt?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDebt(debt: Debt): Long

    @Update
    suspend fun updateDebt(debt: Debt)

    @Delete
    suspend fun deleteDebt(debt: Debt)
}

@Dao
interface RecurringTransactionDao {
    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE walletId = :walletId")
    suspend fun countWalletReferences(walletId: Int): Int

    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE categoryId = :categoryId")
    suspend fun countCategoryReferences(categoryId: Int): Int
    @Query("SELECT * FROM recurring_transactions WHERE isPaused = 0 AND assistantId = :assistantId AND roleId = :roleId")
    suspend fun getActiveRecurringTransactions(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): List<RecurringTransaction>

    @Query("SELECT * FROM recurring_transactions WHERE assistantId = :assistantId AND roleId = :roleId")
    fun getAllRecurringFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<RecurringTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurring(recurring: RecurringTransaction): Long

    @Update
    suspend fun updateRecurring(recurring: RecurringTransaction)

    @Delete
    suspend fun deleteRecurring(recurring: RecurringTransaction)
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT COUNT(*) FROM savings_goals WHERE savingsWalletId = :walletId")
    suspend fun countWalletReferences(walletId: Int): Int
    @Query("SELECT * FROM savings_goals WHERE assistantId = :assistantId AND roleId = :roleId ORDER BY id DESC")
    fun getAllSavingsGoalsFlow(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): Flow<List<SavingsGoal>>

    @Query("SELECT * FROM savings_goals WHERE assistantId = :assistantId AND roleId = :roleId ORDER BY id DESC")
    suspend fun getAllSavingsGoals(assistantId: String = "cat_assistant", roleId: String = "FINANCE"): List<SavingsGoal>

    @Query("SELECT * FROM savings_goals WHERE id = :id AND assistantId = :assistantId AND roleId = :roleId")
    suspend fun getSavingsGoalById(id: Int, assistantId: String = "cat_assistant", roleId: String = "FINANCE"): SavingsGoal?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsGoal(goal: SavingsGoal): Long

    @Update
    suspend fun updateSavingsGoal(goal: SavingsGoal)

    @Delete
    suspend fun deleteSavingsGoal(goal: SavingsGoal)
}

@Dao
interface SettingDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun getSettingFlow(): Flow<AppSetting?>

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun getSetting(): AppSetting?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetting(setting: AppSetting)
}

@Dao
interface TodoProjectDao {
    @Query("SELECT * FROM todo_projects ORDER BY name ASC")
    fun getAllProjectsFlow(): Flow<List<TodoProject>>

    @Query("SELECT * FROM todo_projects")
    suspend fun getAllProjects(): List<TodoProject>

    @Query("SELECT * FROM todo_projects WHERE id = :id")
    suspend fun getProjectById(id: Int): TodoProject?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: TodoProject): Long

    @Delete
    suspend fun deleteProject(project: TodoProject)
}

@Dao
interface TodoLabelDao {
    @Query("SELECT * FROM todo_labels ORDER BY name ASC")
    fun getAllLabelsFlow(): Flow<List<TodoLabel>>

    @Query("SELECT * FROM todo_labels")
    suspend fun getAllLabels(): List<TodoLabel>

    @Query("SELECT * FROM todo_labels WHERE id = :id")
    suspend fun getLabelById(id: Int): TodoLabel?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLabel(label: TodoLabel): Long

    @Delete
    suspend fun deleteLabel(label: TodoLabel)
}

@Dao
interface TodoTaskDao {
    @Query("DELETE FROM todo_tasks WHERE sourceMessageId = :sourceMessageId")
    suspend fun deleteBySourceMessageId(sourceMessageId: String)
    @Query("SELECT * FROM todo_tasks ORDER BY isCompleted ASC, id DESC")
    fun getAllTasksFlow(): Flow<List<TodoTask>>

    @Query("SELECT * FROM todo_tasks WHERE id = :id")
    suspend fun getTaskById(id: String): TodoTask?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TodoTask)

    @Update
    suspend fun updateTask(task: TodoTask)

    @Delete
    suspend fun deleteTask(task: TodoTask)
}

@Dao
interface TodoTaskLabelDao {
    @Query("SELECT * FROM todo_task_labels WHERE taskId = :taskId")
    suspend fun getLabelsForTask(taskId: String): List<TodoTaskLabelCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskLabel(crossRef: TodoTaskLabelCrossRef)

    @Query("DELETE FROM todo_task_labels WHERE taskId = :taskId")
    suspend fun deleteLabelsByTask(taskId: String)
}

@Dao
interface TodoCalendarDao {
    @Query("SELECT * FROM todo_calendars ORDER BY name ASC")
    fun getAllCalendarsFlow(): Flow<List<TodoCalendar>>

    @Query("SELECT * FROM todo_calendars")
    suspend fun getAllCalendars(): List<TodoCalendar>

    @Query("SELECT * FROM todo_calendars WHERE id = :id")
    suspend fun getCalendarById(id: Int): TodoCalendar?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCalendar(calendar: TodoCalendar): Long

    @Delete
    suspend fun deleteCalendar(calendar: TodoCalendar)
}

@Dao
interface CatEventDao {
    @Query("SELECT * FROM cat_events WHERE sourceMessageId = :sourceMessageId")
    suspend fun getBySourceMessageId(sourceMessageId: String): List<CatEvent>

    @Query("DELETE FROM cat_events WHERE sourceMessageId = :sourceMessageId")
    suspend fun deleteBySourceMessageId(sourceMessageId: String)
    @Query("SELECT * FROM cat_events ORDER BY date ASC, time ASC")
    fun getAllEventsFlow(): Flow<List<CatEvent>>

    @Query("SELECT * FROM cat_events WHERE id = :id")
    suspend fun getEventById(id: String): CatEvent?

    @Query("""
        SELECT * FROM cat_events
        WHERE startEpochMillis IS NOT NULL
          AND startEpochMillis < :endExclusive
          AND COALESCE(endEpochMillis, startEpochMillis) >= :startInclusive
        ORDER BY startEpochMillis ASC
    """)
    suspend fun queryOverlapping(startInclusive: Long, endExclusive: Long): List<CatEvent>

    @Query("""
        SELECT * FROM cat_events
        WHERE startEpochMillis IS NOT NULL
          AND startEpochMillis < :endExclusive
          AND COALESCE(endEpochMillis, startEpochMillis) >= :startInclusive
          AND calendarId IN (:calendarIds)
        ORDER BY startEpochMillis ASC
    """)
    suspend fun queryOverlappingInCalendars(
        startInclusive: Long,
        endExclusive: Long,
        calendarIds: List<Int>
    ): List<CatEvent>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: CatEvent)

    @Update
    suspend fun updateEvent(event: CatEvent)

    @Delete
    suspend fun deleteEvent(event: CatEvent)
}

@Dao
interface EventReminderDao {
    @Query("SELECT * FROM event_reminders")
    fun getAllRemindersFlow(): Flow<List<EventReminder>>

    @Query("SELECT * FROM event_reminders WHERE eventId = :eventId")
    suspend fun getRemindersForEvent(eventId: String): List<EventReminder>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: EventReminder): Long

    @Query("DELETE FROM event_reminders WHERE eventId = :eventId")
    suspend fun deleteRemindersForEvent(eventId: String)
}

@Dao
interface EventExceptionDao {
    @Query("SELECT * FROM event_exceptions WHERE eventId = :eventId")
    suspend fun getExceptionsForEvent(eventId: String): List<EventException>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertException(exception: EventException): Long
}

@Dao
interface NoteFolderDao {
    @Query("SELECT * FROM note_folders ORDER BY name ASC")
    fun getAllFolders(): kotlinx.coroutines.flow.Flow<List<NoteFolder>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: NoteFolder): Long

    @Delete
    suspend fun deleteFolder(folder: NoteFolder)
}

@Dao
interface NoteTagDao {
    @Query("SELECT * FROM note_tags ORDER BY name ASC")
    fun getAllTags(): kotlinx.coroutines.flow.Flow<List<NoteTag>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTag(tag: NoteTag): Long

    @Delete
    suspend fun deleteTag(tag: NoteTag)
}

@Dao
interface NoteDao {
    @Query("DELETE FROM notes WHERE sourceMessageId = :sourceMessageId")
    suspend fun deleteBySourceMessageId(sourceMessageId: String)
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun getAllNotes(): kotlinx.coroutines.flow.Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun getNoteById(id: String): Note?

    @Query("""
        SELECT * FROM notes
        WHERE (:includeArchived = 1 OR isArchived = 0)
          AND (:includeTrashed = 1 OR isTrashed = 0)
          AND (:pinnedOnly = 0 OR isPinned = 1)
        ORDER BY isPinned DESC, updatedAt DESC
    """)
    suspend fun queryByVisibility(
        includeArchived: Boolean,
        includeTrashed: Boolean,
        pinnedOnly: Boolean
    ): List<Note>

    @Query("""
        SELECT noteId FROM note_tag_cross_ref
        WHERE tagId IN (:tagIds)
        GROUP BY noteId
        HAVING COUNT(DISTINCT tagId) = :requiredCount
    """)
    suspend fun getNoteIdsForTags(tagIds: List<Int>, requiredCount: Int): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: Note)

    @Update
    suspend fun updateNote(note: Note)

    @Delete
    suspend fun deleteNote(note: Note)

    @Query("SELECT * FROM notes WHERE id IN (SELECT noteId FROM notes_fts WHERE notes_fts MATCH :query)")
    suspend fun searchNotesFts(query: String): List<Note>

    // Backup standard search in case FTS is empty or query is simple prefix
    @Query("SELECT * FROM notes WHERE title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%'")
    suspend fun searchNotesFallback(query: String): List<Note>

    @Query("SELECT * FROM note_revisions WHERE noteId = :noteId ORDER BY updatedAt DESC")
    suspend fun getRevisionsForNote(noteId: String): List<NoteRevision>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevision(revision: NoteRevision)

    @Query("SELECT * FROM note_attachments WHERE noteId = :noteId")
    suspend fun getAttachmentsForNote(noteId: String): List<NoteAttachment>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: NoteAttachment)

    @Delete
    suspend fun deleteAttachment(attachment: NoteAttachment)

    @Query("""
        SELECT nt.* FROM note_tags nt 
        INNER JOIN note_tag_cross_ref xr ON nt.id = xr.tagId 
        WHERE xr.noteId = :noteId
    """)
    suspend fun getTagsForNote(noteId: String): List<NoteTag>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNoteTagCrossRef(crossRef: NoteTagCrossRef)

    @Query("DELETE FROM note_tag_cross_ref WHERE noteId = :noteId AND tagId = :tagId")
    suspend fun deleteNoteTagCrossRef(noteId: String, tagId: Int)

    @Query("DELETE FROM note_tag_cross_ref WHERE noteId = :noteId")
    suspend fun clearNoteTags(noteId: String)

    @Query("SELECT * FROM note_tag_cross_ref")
    fun getAllCrossRefsFlow(): kotlinx.coroutines.flow.Flow<List<NoteTagCrossRef>>
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM app_reminders WHERE isScheduled = 1 AND isTriggered = 0")
    suspend fun getActiveReminders(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity)

    @Query("SELECT * FROM app_reminders WHERE targetType = :targetType AND targetId = :targetId")
    suspend fun getRemindersByTarget(targetType: String, targetId: String): List<ReminderEntity>

    @Query("DELETE FROM app_reminders WHERE targetType = :targetType AND targetId = :targetId")
    suspend fun deleteRemindersByTarget(targetType: String, targetId: String)
}

@Dao
interface RagChunkDao {
    @Query("SELECT * FROM rag_chunks WHERE sourceId = :sourceId")
    suspend fun getChunksForSource(sourceId: String): List<RagChunk>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChunks(chunks: List<RagChunk>)

    @Delete
    suspend fun deleteChunk(chunk: RagChunk)

    @Query("""
        SELECT rc.* FROM rag_chunks rc 
        JOIN rag_chunks_fts fts ON rc.id = fts.chunkId 
        WHERE fts.chunkText MATCH :query 
          AND fts.assistantId = :assistantId 
          AND fts.roleId = :roleId
    """)
    suspend fun searchChunksFts(query: String, assistantId: String, roleId: String): List<RagChunk>

    @Query("SELECT * FROM rag_chunks WHERE chunkText LIKE :query AND assistantId = :assistantId AND roleId = :roleId")
    suspend fun searchChunksFallback(query: String, assistantId: String, roleId: String): List<RagChunk>

    @Query("SELECT * FROM rag_chunks WHERE assistantId = :assistantId AND roleId = :roleId")
    suspend fun getChunksForAssistantAndRole(assistantId: String, roleId: String): List<RagChunk>
}

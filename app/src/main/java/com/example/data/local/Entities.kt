package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Fts4
import com.example.core.rag.IndexableContent
import com.example.core.rag.RagChunker



@Entity(tableName = "wallets")
data class Wallet(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val type: String, // ATM, Cash, E-Wallet, Savings
    val balance: Long,
    val savingsGoalPercent: Float = 0f, // auto-save percent from incomes (0..100)
    val position: Int = 0,
    val assistantId: String = "cat_assistant",
    val roleId: String = "FINANCE",
    val sourceContext: String = "manual"
)

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val color: String, // Hex color like #FF8A80
    val icon: String, // Material Icon name
    val isQtyOn: Boolean = false,
    val isArchived: Boolean = false,
    val assistantId: String = "cat_assistant",
    val roleId: String = "FINANCE",
    val sourceContext: String = "manual"
)

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val includeArchivedInGlobalReports: Boolean = true,
    val budget: Long? = null,
    val assistantRole: String = "FINANCE"
)

@Entity(
    tableName = "transactions",
    indices = [
        androidx.room.Index(value = ["idempotencyKey"], unique = true),
        androidx.room.Index(value = ["transactionGroupId"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val roomId: Int,
    val walletId: Int,
    val categoryId: Int?,
    val type: String, // Pemasukan, Pengeluaran, Transfer, Utang
    val amount: Long,
    val description: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isEdited: Boolean = false,
    val editedTimeString: String? = null,
    val isPrivate: Boolean = false,
    val quantity: String = "-", // "2", "3.5", or "-" for none
    val destinationWalletId: Int? = null, // for Transfer destination
    val debtId: Int? = null, // linked debt if any
    val isRecurringBadge: Boolean = false,
    val receiptPhotosJson: String = "[]", // JSON array of file paths
    val assistantId: String = "cat_assistant",
    val roleId: String = "FINANCE",
    val sourceContext: String = "manual",
    val idempotencyKey: String? = null,
    val transactionGroupId: String? = null,
    val entryKind: String = LedgerEntryKind.PRIMARY.name
) : IndexableContent {
    override fun retrieveAssistantId(): String = IndexableContent.OWNER_ID
    override fun retrieveRoleId(): String = IndexableContent.normalizeRoleId(roleId)
    override fun retrieveSourceType(): String = "Transaction"
    override fun retrieveSourceId(): String = id
    override fun retrieveRoomId(): Int? = roomId
    override fun toIndexableChunks(): List<String> = listOf(
        RagChunker.chunkShortEntity("Transaction", "$type sebesar Rp $amount untuk $description")
    )
}

enum class LedgerEntryKind {
    PRIMARY,
    TRANSFER_DEBIT,
    TRANSFER_CREDIT,
    AUTOSAVE_DEBIT,
    AUTOSAVE_CREDIT
}

data class FinanceAggregate(
    val totalIncome: Long,
    val totalExpense: Long
)

@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val categoryId: Int? = null, // null means total budget
    val walletId: Int? = null, // null means global
    val amount: Long,
    val period: String, // Daily, Weekly, Monthly
    val warningThresholdPercent: Int = 80,
    val assistantId: String = "cat_assistant",
    val roleId: String = "FINANCE",
    val sourceContext: String = "manual"
)

@Entity(tableName = "debts")
data class Debt(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val icon: String,
    val totalBill: Long,
    val monthlyInstallment: Long,
    val dueDay: Int, // day of month (1..31)
    val paidSoFar: Long = 0L,
    val isPaidOff: Boolean = false,
    val assistantId: String = "cat_assistant",
    val roleId: String = "FINANCE",
    val sourceContext: String = "manual"
)

@Entity(tableName = "recurring_transactions")
data class RecurringTransaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String, // Pemasukan, Pengeluaran
    val walletId: Int,
    val categoryId: Int,
    val amount: Long,
    val description: String,
    val frequencyDays: Int, // every X days
    val lastTriggeredTimestamp: Long = 0L,
    val isAuto: Boolean = true, // Auto-records or issues Reminder notification
    val isPaused: Boolean = false,
    val assistantId: String = "cat_assistant",
    val roleId: String = "FINANCE",
    val sourceContext: String = "manual"
)

@Entity(tableName = "savings_goals")
data class SavingsGoal(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val targetAmount: Long,
    val targetDeadline: Long? = null, // timestamp
    val savingsWalletId: Int, // designating which savings wallet holds funds
    val status: String = "Aktif", // "Aktif", "Lunas", "Gagal"
    val assistantId: String = "cat_assistant",
    val roleId: String = "FINANCE",
    val sourceContext: String = "manual"
)

@Entity(tableName = "settings")
data class AppSetting(
    @PrimaryKey val id: Int = 1,
    val pin: String? = null,
    val isBiometricEnabled: Boolean = false,
    val jumboThresholdAmount: Long = 1000000L, // defaults to Rp 1 Juta
    val lowBalanceThresholdAmount: Long = 100000L, // defaults to Rp 100 Rb
    val notificationBudgetEnabled: Boolean = true,
    val notificationDebtEnabled: Boolean = true,
    val notificationRecurringEnabled: Boolean = true,
    val notificationNightReminderTime: String? = "21:00", // "HH:MM" or null
    val isDarkMode: Boolean = true,
    val isAiAssistantEnabled: Boolean = true,
    val transactionColorIncome: String = "#4CAF50", // green
    val transactionColorExpense: String = "#FF8A80", // peach
    val transactionColorDebt: String = "#9C27B0" // purple
)

@Entity(tableName = "todo_projects")
data class TodoProject(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val color: String = "#E2E8F0"
)

@Entity(tableName = "todo_labels")
data class TodoLabel(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val color: String = "#E2E8F0"
)

@Entity(tableName = "todo_tasks")
data class TodoTask(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val dueDate: String, // e.g. "Hari ini", "Esok", "15 Juli"
    val priority: String, // "Tinggi", "Sedang", "Rendah"
    val isCompleted: Boolean = false,
    val isRecurring: Boolean = false,
    val recurrencePattern: String? = null, // "Daily", "Weekly", "Monthly"
    val projectId: Int? = null,
    val sourceRoleId: String? = null,
    val sourceRoomId: Int? = null,
    val sourceMessageId: String? = null,
    val notes: String? = null,
    val isFocus: Boolean = false
) : IndexableContent {
    override fun retrieveAssistantId(): String = IndexableContent.OWNER_ID
    override fun retrieveRoleId(): String = "TODO"
    override fun retrieveSourceType(): String = "TodoTask"
    override fun retrieveSourceId(): String = id
    override fun retrieveRoomId(): Int? = sourceRoomId
    override fun toIndexableChunks(): List<String> {
        val notesStr = if (notes.isNullOrBlank()) "" else " (Catatan: $notes)"
        val statusStr = if (isCompleted) "Selesai" else "Belum Selesai"
        val desc = "$title - Prioritas $priority - Jatuh Tempo $dueDate - Status $statusStr$notesStr"
        return listOf(RagChunker.chunkShortEntity("TodoTask", desc))
    }
}

@Entity(tableName = "todo_task_labels", primaryKeys = ["taskId", "labelId"])
data class TodoTaskLabelCrossRef(
    val taskId: String,
    val labelId: Int
)

@Entity(tableName = "todo_calendars")
data class TodoCalendar(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val color: String = "#E2E8F0"
)

@Entity(tableName = "cat_events")
data class CatEvent(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val date: String,
    val time: String,
    val location: String = "",
    val isRecurring: Boolean = false,
    val recurrencePattern: String? = null, // "Daily", "Weekly", "Monthly"
    val calendarId: Int? = null,
    val sourceRoleId: String? = null,
    val sourceRoomId: Int? = null,
    val sourceMessageId: String? = null,
    val isAllDay: Boolean = false,
    val notes: String? = null,
    val startEpochMillis: Long? = null,
    val endEpochMillis: Long? = null,
    val zoneId: String = "Asia/Jakarta",
    val isLegacyDate: Boolean = false
)

@Entity(tableName = "event_reminders")
data class EventReminder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val eventId: String,
    val minutesBefore: Int
)

@Entity(tableName = "event_exceptions")
data class EventException(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val eventId: String,
    val exceptionDate: String
)

@Entity(tableName = "note_folders")
data class NoteFolder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val color: String = "#E2E8F0"
)

@Entity(tableName = "note_tags")
data class NoteTag(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val color: String = "#E2E8F0"
)

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val folderId: Int? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val sourceRoleId: String? = null,
    val sourceRoomId: Int? = null,
    val sourceMessageId: String? = null
) : IndexableContent {
    override fun retrieveAssistantId(): String = IndexableContent.OWNER_ID
    override fun retrieveRoleId(): String = "NOTES"
    override fun retrieveSourceType(): String = "Note"
    override fun retrieveSourceId(): String = id
    override fun retrieveRoomId(): Int? = sourceRoomId
    override fun toIndexableChunks(): List<String> = RagChunker.chunkNote(title, content)
}

@Entity(tableName = "note_tag_cross_ref", primaryKeys = ["noteId", "tagId"])
data class NoteTagCrossRef(
    val noteId: String,
    val tagId: Int
)

@Entity(tableName = "note_attachments")
data class NoteAttachment(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val noteId: String,
    val type: String, // "image", "file", "voice"
    val uri: String,
    val name: String
)

@Entity(tableName = "note_revisions")
data class NoteRevision(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val noteId: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Fts4
@Entity(tableName = "notes_fts")
data class NoteFts(
    val noteId: String,
    val title: String,
    val content: String
)

@Entity(tableName = "app_reminders")
data class ReminderEntity(
    @PrimaryKey val id: String = java.util.UUID.randomUUID().toString(),
    val targetType: String, // "Task", "Event", "RecurringTransaction"
    val targetId: String,
    val triggerTimeMs: Long,
    val isScheduled: Boolean = false,
    val isTriggered: Boolean = false,
    val deepLinkUrl: String
)

@Entity(tableName = "rag_chunks")
data class RagChunk(
    @PrimaryKey val id: String,
    val assistantId: String,
    val roleId: String,
    val sourceType: String, // "Note", "Chat", "Transaction", "TodoTask", "CatEvent"
    val sourceId: String,
    val roomId: Int?,
    val chunkText: String,
    val contentHash: String,
    val embeddingModel: String,
    val embeddingVersion: Int,
    val embeddingBlob: ByteArray,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
)

@Fts4
@Entity(tableName = "rag_chunks_fts")
data class RagChunkFts(
    val chunkId: String,
    val chunkText: String,
    val assistantId: String,
    val roleId: String
)

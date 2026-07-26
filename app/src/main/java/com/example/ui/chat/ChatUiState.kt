package com.example.ui.chat

import com.example.data.local.*
import com.example.parser.ParseResult

enum class InteractionMode { INPUT, ASK }
enum class RoomScope { CURRENT, ALL_ACTIVE }

data class WriteContext(
    val walletId: Int? = null,
    val folderId: Int? = null,
    val projectId: Int? = null,
    val calendarId: Int? = null
)

data class QueryScope(
    val roomScope: RoomScope = RoomScope.ALL_ACTIVE,
    val walletIds: Set<Int>? = null,
    val folderIds: Set<Int>? = null,
    val tagIds: Set<Int>? = null,
    val projectIds: Set<Int>? = null,
    val calendarIds: Set<Int>? = null
)

data class RequestContext(
    val requestId: String,
    val mode: InteractionMode,
    val activeRole: DomainRole,
    val targetRole: DomainRole,
    val personaId: String,
    val roomId: Int,
    val write: WriteContext,
    val query: QueryScope,
    /** Invalidates an INPUT request when the user changes interaction mode. */
    val modeEpoch: Long = 0L
)

sealed interface ChatUiState {
    data class Success(
        val messages: List<ChatMessage> = emptyList(),
        val activeRoom: RoomEntity,
        val rooms: List<RoomEntity> = emptyList(),
        val categories: List<Category> = emptyList(),
        val wallets: List<Wallet> = emptyList(),
        val selectedCategory: Category? = null,
        val selectedWallet: Wallet? = null,
        val selectedFolder: NoteFolder? = null,
        val selectedProject: TodoProject? = null,
        val selectedCalendar: TodoCalendar? = null,
        val selectedDate: Long = System.currentTimeMillis(),
        val quantity: String = "-",
        val notes: String = "",
        val tags: String = "",
        val parsedResults: List<ParseResult> = emptyList(),
        val currentParsedIndex: Int = 0,
        val showPreview: Boolean = false,
        val isParsingError: Boolean = false,
        val isThinking: Boolean = false,
        val inputField: String = "",
        val transactionType: String = "Pengeluaran", // Pemasukan or Pengeluaran
        val selectedDebt: Debt? = null,
        val allDebts: List<Debt> = emptyList(),
        val allSavingsGoals: List<SavingsGoal> = emptyList(),
        val allRecurring: List<RecurringTransaction> = emptyList(),
        val allBudgets: List<Budget> = emptyList(),
        val appSetting: AppSetting? = null,
        val interactionMode: InteractionMode = InteractionMode.ASK
    ) : ChatUiState
    
    object Loading : ChatUiState
}

data class ChatMessage(
    val id: String,
    val type: MessageType, // CAT_IMAGE, CAT_BUBBLE, USER_TEXT, SYSTEM_ERROR
    val text: String = "",
    val drawableResId: Int? = null, // for cat images
    val timestamp: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isPendingConfirmation: Boolean = false,
    val parsedResult: ParseResult? = null,
    val transactionId: String? = null,      // set ONLY for recap/detail replies
    val slot: Slot? = null,                  // which slot this question fills (null if not a question)
    val options: List<Option> = emptyList(), // quiz chips (empty => free-text answer expected)
    val mode: InputMode = InputMode.TEXT,    // how the user should answer
    val answered: Boolean = false,           // once answered, chips are hidden/disabled
    val authorRoleId: String? = null,         // role that responds to this message: e.g. "Keuangan", "To-do", "Event", "Catatan"
    val requestId: String? = null             // user request that owns this message/output
)

enum class MessageType {
    CAT_IMAGE,
    CAT_BUBBLE,
    USER_TEXT,
    SYSTEM_ERROR
}

data class Option(val label: String, val value: String)
enum class InputMode { QUIZ, QUIZ_OR_TEXT, TEXT }
enum class Slot { TYPE, DESCRIPTION, CATEGORY, QTY, PRICE, PRICE_KIND, WALLET, DATE }

enum class PendingOperationKind { CREATE, DELETE_NOTE, DELETE_EVENT, DELETE_FINANCE, EDIT_FINANCE, TRANSFER, BULK }

data class PendingDbOperation(
    val requestId: String,
    val targetId: String,
    val kind: PendingOperationKind,
    val title: String,
    val summary: String,
    val onConfirm: () -> Unit
) {
    val detailText: String get() = summary
}

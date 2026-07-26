package com.example.ui.chat

enum class DomainRole {
    FINANCE, TODO, EVENT, NOTES;

    fun toRoleString(): String = when (this) {
        FINANCE -> "Keuangan"
        TODO -> "To-do"
        EVENT -> "Event"
        NOTES -> "Catatan"
    }

    companion object {
        fun fromRoleString(role: String): DomainRole = when (role.trim().uppercase()) {
            "FINANCE", "KEUANGAN" -> FINANCE
            "TODO", "TO-DO", "TUGAS" -> TODO
            "EVENT" -> EVENT
            "NOTES", "CATATAN" -> NOTES
            else -> throw IllegalArgumentException("Unknown role string: $role")
        }
    }
}

typealias RoleId = DomainRole

fun buildRequestContext(
    requestId: String,
    mode: InteractionMode,
    activeRole: DomainRole,
    mentionedRole: DomainRole?,
    personaId: String,
    roomId: Int,
    write: WriteContext,
    query: QueryScope = QueryScope(),
    modeEpoch: Long = 0L
): RequestContext = RequestContext(
    requestId = requestId,
    mode = mode,
    activeRole = activeRole,
    targetRole = mentionedRole ?: activeRole,
    personaId = personaId,
    roomId = roomId,
    write = write,
    query = query,
    modeEpoch = modeEpoch
)

sealed interface HeaderControlSpec {
    object FinanceTransactionType : HeaderControlSpec
    object TodoView : HeaderControlSpec
    object EventCalendarView : HeaderControlSpec
    object NotesCollectionView : HeaderControlSpec
}

data class ComposerActionSpec(val name: String, val iconRes: Int? = null)
data class SidebarItemSpec(val label: String, val route: String, val iconRes: Int? = null)

data class RoleUiSpec(
    val roleId: RoleId,
    val roleLabel: String,
    val headerControl: HeaderControlSpec?,
    val composerPlaceholder: String,
    val composerActions: List<ComposerActionSpec>,
    val sidebarItems: List<SidebarItemSpec>,
    val defaultRoute: String,
    val parserKey: String,
)

class RoleRegistry {
    private val plugins = mapOf(
        RoleId.FINANCE to RoleUiSpec(
            roleId = RoleId.FINANCE,
            roleLabel = "Keuangan",
            headerControl = HeaderControlSpec.FinanceTransactionType,
            composerPlaceholder = "Catat pemasukan atau pengeluaran…",
            composerActions = listOf(ComposerActionSpec("Wallet")),
            sidebarItems = listOf(
                SidebarItemSpec("Dashboard", "dashboard_finance"),
                SidebarItemSpec("History", "history_finance"),
                SidebarItemSpec("Wallet", "wallet_finance"),
                SidebarItemSpec("Budget", "budget_finance"),
                SidebarItemSpec("Target Tabungan", "goals_finance"),
                SidebarItemSpec("Utang & Cicilan", "debt_finance"),
                SidebarItemSpec("Transaksi Berulang", "recurring_finance"),
                SidebarItemSpec("Laporan", "reports_finance")
            ),
            defaultRoute = "dashboard_finance",
            parserKey = "FINANCE"
        ),
        RoleId.TODO to RoleUiSpec(
            roleId = RoleId.TODO,
            roleLabel = "To-do",
            headerControl = HeaderControlSpec.TodoView,
            composerPlaceholder = "Tambahkan tugas atau tanyakan rencana hari ini…",
            composerActions = listOf(ComposerActionSpec("List/Proyek")),
            sidebarItems = listOf(
                SidebarItemSpec("Hari Ini", "today_todo"),
                SidebarItemSpec("Mendatang", "upcoming_todo"),
                SidebarItemSpec("Inbox", "inbox_todo")
            ),
            defaultRoute = "today_todo",
            parserKey = "TODO"
        ),
        RoleId.EVENT to RoleUiSpec(
            roleId = RoleId.EVENT,
            roleLabel = "Event",
            headerControl = HeaderControlSpec.EventCalendarView,
            composerPlaceholder = "Buat acara atau tanyakan jadwal…",
            composerActions = listOf(ComposerActionSpec("Kalender")),
            sidebarItems = listOf(
                SidebarItemSpec("Agenda", "agenda_event"),
                SidebarItemSpec("Kalender", "calendar_event")
            ),
            defaultRoute = "agenda_event",
            parserKey = "EVENT"
        ),
        RoleId.NOTES to RoleUiSpec(
            roleId = RoleId.NOTES,
            roleLabel = "Catatan",
            headerControl = HeaderControlSpec.NotesCollectionView,
            composerPlaceholder = "Tulis catatan, ide, atau daftar…",
            composerActions = listOf(ComposerActionSpec("Folder")),
            sidebarItems = listOf(
                SidebarItemSpec("Semua Catatan", "all_notes"),
                SidebarItemSpec("Tersemat", "pinned_notes")
            ),
            defaultRoute = "all_notes",
            parserKey = "NOTES"
        )
    )

    fun plugin(roleId: RoleId): RoleUiSpec {
        return plugins[roleId] ?: throw IllegalArgumentException("Unknown role id: $roleId")
    }
}

data class AssistantSession(
    val assistantId: String,
    val roleId: RoleId,
    val activeRoomId: Int,
    val draft: String,
    val lastDestination: String,
)

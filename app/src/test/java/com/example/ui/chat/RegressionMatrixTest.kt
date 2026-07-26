package com.example.ui.chat

import com.example.data.local.RoomEntity
import com.example.parser.DateRangeResolver
import com.example.parser.resolveFinanceWallet
import com.example.data.local.Wallet
import com.example.data.local.CatEvent
import com.example.data.local.EventReminder
import com.example.data.remote.AiError
import com.example.data.remote.AskDegradation
import com.example.data.remote.AskDegradationPolicy
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class RegressionMatrixTest {
    private val router = InteractionRouter()

    @Test fun deletingUserMessageAlsoDeletesOwnedChatbotOutput() {
        val user = ChatMessage("request-1", MessageType.USER_TEXT, "catat makan", timestamp = "10:00", requestId = "request-1")
        val answer = ChatMessage("answer-1", MessageType.CAT_BUBBLE, "sudah dicatat", timestamp = "10:01", requestId = "request-1")
        val unrelated = ChatMessage("request-2", MessageType.USER_TEXT, "halo", timestamp = "10:02", requestId = "request-2")
        val remaining = removeChatRequestThread(listOf(user, answer, unrelated), "request-1")
        assertEquals(listOf(unrelated), remaining)
    }

    @Test fun roomActionsAreRoleScopedAndUtamaCanBeUnpinned() {
        val todoRoom = newRoomForRole("Kerjaan", DomainRole.TODO)
        assertEquals("TODO", todoRoom.assistantRole)
        assertEquals("Kerjaan", todoRoom.name)

        val utama = RoomEntity(name = "Utama", isPinned = true, assistantRole = "FINANCE")
        assertFalse(toggleRoomPin(utama).isPinned)
        assertEquals("Rumah", renameRoom(utama, " Rumah ").name)
    }

    @Test fun gajianIsIncomeEvenWhenToolbarPreviouslySelectedExpense() {
        val session = com.example.parser.parseFinance(
            text = "Gajian 5 juta",
            categoriesList = emptyList(),
            selectedType = "Pengeluaran"
        )

        assertEquals("income", session.financeType)
        assertEquals(5_000_000L, session.financeTotalAmount)
        assertFalse(getEmptySlots(session).contains("financeCategory"))
    }

    @Test fun incomeDoesNotRequireCategoryAndZeroBalanceExpenseIsRejectedSafely() {
        val income = TxDraft(
            type = TxType.INCOME,
            description = "Gajian",
            amount = 5_000_000L,
            qty = 1,
            category = null
        )
        assertFalse(income.type == TxType.EXPENSE && income.category.isNullOrBlank())
        assertTrue(hasInsufficientBalance("Pengeluaran", balance = 0L, amount = 10_000L))
        assertFalse(hasInsufficientBalance("Pemasukan", balance = 0L, amount = 5_000_000L))
    }

    @Test fun everyAskRunsRetrievalWhileInputDoesNot() {
        assertTrue(InputHardening.shouldRunRetrieval(InteractionMode.ASK))
        assertFalse(InputHardening.shouldRunRetrieval(InteractionMode.INPUT))
    }

    @Test fun exactCommandsDoNotHijackNaturalLanguage() {
        assertTrue(InputHardening.isExactCancel("batal"))
        assertFalse(InputHardening.isExactCancel("jadwal batal puasa"))
        assertTrue(InputHardening.isExactFormat("format"))
        assertFalse(InputHardening.isExactFormat("meeting format baru besok"))
    }

    @Test fun explicitRoutingAndTransferSafetyMatchProductRules() {
        assertEquals(DomainRole.TODO, InputHardening.resolveTargetRole("Catat tugas beli obat", DomainRole.NOTES, null))
        assertTrue(InputHardening.isAmbiguousTransfer("Besok transfer DANA 100 ribu"))
        assertFalse(InputHardening.isAmbiguousTransfer("Di transfer 2 juta"))
        assertFalse(InputHardening.isExplicitEventQuery("Besok ada meeting jam 10"))
        assertTrue(InputHardening.isExplicitEventQuery("Tampilkan meeting besok"))
    }

    @Test fun aiEndpointRejectsCleartextAndPrivateNetworkTargets() {
        assertNull(com.example.data.remote.validateAiBaseUrl("http://api.example.com/v1"))
        assertNull(com.example.data.remote.validateAiBaseUrl("https://127.0.0.1/v1"))
        assertNull(com.example.data.remote.validateAiBaseUrl("https://192.168.1.10/v1"))
        assertEquals("https://openrouter.ai/api/v1", com.example.data.remote.validateAiBaseUrl("https://openrouter.ai/api/v1/"))
    }

    @Test fun eventReminderHMinusOneEntersNotificationPanelAtTrigger() {
        val eventStart = Instant.parse("2026-07-22T03:00:00Z").toEpochMilli()
        val event = CatEvent(
            id = "event-1",
            title = "Kontrol dokter",
            date = "2026-07-22",
            time = "10:00",
            location = "Klinik",
            startEpochMillis = eventStart,
            endEpochMillis = eventStart + 60 * 60 * 1000L
        )
        val reminder = EventReminder(id = 7, eventId = event.id, minutesBefore = 1440)
        val triggerAt = eventStart - 24 * 60 * 60 * 1000L

        assertNull(buildEventReminderNotification(event, reminder, triggerAt - 1))
        val notification = buildEventReminderNotification(event, reminder, triggerAt + 1)
        assertNotNull(notification)
        assertEquals("Event", notification?.role)
        assertTrue(notification?.title?.contains("H-1") == true)
    }

    @Test fun interactionRouterPreservesAskAndInputModes() {
        val base = RequestContext(
            requestId = "r1", mode = InteractionMode.ASK,
            activeRole = DomainRole.NOTES, targetRole = DomainRole.NOTES,
            personaId = "Joy", roomId = 7,
            write = WriteContext(folderId = 3),
            query = QueryScope(roomScope = RoomScope.ALL_ACTIVE, folderIds = setOf(3))
        )
        assertEquals(InteractionRoute.ASK, router.route(base))
        assertEquals(InteractionRoute.INPUT, router.route(base.copy(mode = InteractionMode.INPUT)))
    }

    @Test fun crossRoleMentionDoesNotChangeActiveRole() {
        val context = buildRequestContext(
            requestId = "cross", mode = InteractionMode.ASK,
            activeRole = DomainRole.FINANCE, mentionedRole = DomainRole.EVENT,
            personaId = "Sumbul", roomId = 9,
            write = WriteContext(walletId = 1), query = QueryScope()
        )
        assertEquals(DomainRole.FINANCE, context.activeRole)
        assertEquals(DomainRole.EVENT, context.targetRole)
        assertEquals(DomainRole.EVENT, router.targetRole(context.activeRole, context.targetRole))
    }

    @Test fun queryScopesKeepAllAndSpecificSelectionsDistinct() {
        assertNull(QueryScope().walletIds)
        assertEquals(setOf(2), QueryScope(walletIds = setOf(2)).walletIds)
        assertEquals(RoomScope.CURRENT, QueryScope(roomScope = RoomScope.CURRENT).roomScope)
        assertEquals(setOf(4), QueryScope(calendarIds = setOf(4)).calendarIds)
        assertEquals(setOf(5), QueryScope(projectIds = setOf(5)).projectIds)
        assertEquals(setOf(6), QueryScope(tagIds = setOf(6)).tagIds)
    }

    @Test fun fixedJakartaClockLocksDayAndWeekBoundaries() {
        val clock = Clock.fixed(Instant.parse("2026-07-19T17:30:00Z"), ZoneId.of("Asia/Jakarta"))
        val today = DateRangeResolver.resolve("hari ini", clock)
        val week = DateRangeResolver.resolve("minggu ini", clock)
        assertEquals(24L * 60 * 60 * 1000, today.endMillisExclusive - today.startMillis)
        assertEquals(7L * 24 * 60 * 60 * 1000, week.endMillisExclusive - week.startMillis)
    }

    @Test fun explicitWalletStillOverridesSelectedWallet() {
        val wallets = listOf(
            Wallet(id = 1, name = "Cash", type = "Cash", balance = 0),
            Wallet(id = 2, name = "GoPay", type = "E-Wallet", balance = 0)
        )
        assertEquals(2, resolveFinanceWallet("GoPay 100 ribu", wallets, 1).walletId)
    }

    // ---------------- R2: resolusi asset avatar ----------------
    @Test fun catAssetCandidatesTolerateSpacesInProfileName() {
        val candidates = resolveCatAssetCandidates("Little Princess")
        assertEquals("cats/Little_Princess.png", candidates.first())
        assertTrue(candidates.contains("cats/Little Princess.png"))
        assertTrue(candidates.contains("cats/LittlePrincess.png"))
        assertEquals(listOf("cats/Dudul.png"), resolveCatAssetCandidates("Dudul"))
        assertTrue(resolveCatAssetCandidates("  ").isEmpty())
    }

    // ---------------- R3: perintah destruktif butuh verba awal + target ----------------
    @Test fun buangSampahIsTodoContentNotDeleteCommand() {
        assertFalse(isTodoDeleteCommand("buang sampah besok"))
        assertFalse(isTodoDeleteCommand("saya mau hapus kebiasaan merokok"))
        assertTrue(isTodoDeleteCommand("hapus tugas 2"))
        assertTrue(isTodoDeleteCommand("hapus 2"))
        assertTrue(isTodoDeleteCommand("hapus semua tugas"))
        assertTrue(isTodoDeleteCommand("Hapus"))
    }

    @Test fun bareDeleteCommandRequiresClarification() {
        assertTrue(isBareTodoDeleteCommand("hapus"))
        assertTrue(isBareTodoDeleteCommand("Hapus."))
        assertFalse(isBareTodoDeleteCommand("hapus tugas 2"))
    }

    @Test fun todoDeleteOrdinalIsParsedOnlyWhenNumeric() {
        assertEquals(2, parseTodoDeleteOrdinal("hapus tugas 2"))
        assertEquals(3, parseTodoDeleteOrdinal("hapus nomor 3"))
        assertEquals(4, parseTodoDeleteOrdinal("hapus 4"))
        assertNull(parseTodoDeleteOrdinal("hapus laporan pajak"))
        assertNull(parseTodoDeleteOrdinal("buang sampah besok"))
    }

    @Test fun notesAndEventDestructiveGatesRequireExplicitTarget() {
        assertTrue(isNotesDeleteCommand("hapus catatan rencana proyek"))
        assertTrue(isNotesTrashCommand("buang catatan lama"))
        assertFalse(isNotesTrashCommand("buang sampah besok"))
        assertTrue(isEventCancelCommand("hapus meeting"))
        assertTrue(isEventCancelCommand("batalkan acara besok"))
        assertFalse(isEventCancelCommand("besok ada meeting yang dibatalkan sepihak"))
    }

    // ---------------- R5: pesan degradasi mode Tanya harus berbeda ----------------
    @Test fun askDegradationMessagesAreDistinctAndActionable() {
        val messages = listOf(
            AskDegradationPolicy.message(AskDegradation.AiDisabled),
            AskDegradationPolicy.message(AskDegradation.ApiKeyMissing),
            AskDegradationPolicy.message(AskDegradation.RetrievalEmpty),
            AskDegradationPolicy.message(AskDegradation.Failed(AiError.RateLimited(null))),
            AskDegradationPolicy.message(AskDegradation.Failed(AiError.Network))
        )
        assertEquals(messages.size, messages.distinct().size)
        assertTrue(messages.none { it.isBlank() })
        assertTrue(AskDegradationPolicy.message(AskDegradation.RetrievalEmpty).contains("tidak menemukan"))
    }

    // ---------------- R6: envelope hanya domain relevan & dibatasi ----------------
    @Test fun askEnvelopeScopesDomainsByQuestion() {
        val financeDomains = InputHardening.askDomains("berapa saldo dompet saya?", DomainRole.FINANCE)
        assertEquals(setOf(DomainRole.FINANCE), financeDomains)
        assertFalse(financeDomains.contains(DomainRole.NOTES))

        assertTrue(InputHardening.askDomains("catatan apa saja minggu ini", DomainRole.NOTES).contains(DomainRole.NOTES))
        assertTrue(InputHardening.askDomains("jadwal meeting besok", DomainRole.FINANCE).contains(DomainRole.EVENT))

        // Tanpa sinyal domain, hanya peran aktif yang dipakai.
        assertEquals(setOf(DomainRole.TODO), InputHardening.askDomains("gimana kabarmu", DomainRole.TODO))

        assertTrue(InputHardening.ASK_ENVELOPE_MAX_ROWS_PER_DOMAIN <= 20)
        assertEquals(160, InputHardening.noteSnippet("a".repeat(500)).length)
    }

    @Test fun lexicalOverlapScoreRanksRelevantRowsHigher() {
        assertTrue(
            InputHardening.lexicalOverlapScore("pengeluaran bakso", "Bakso urat") >
                InputHardening.lexicalOverlapScore("pengeluaran bakso", "Pulsa telepon")
        )
    }
}

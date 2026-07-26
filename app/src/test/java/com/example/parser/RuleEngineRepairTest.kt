package com.example.parser

import com.example.data.local.Category
import com.example.ui.chat.getEmptySlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class RuleEngineRepairTest {
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val clock = Clock.fixed(Instant.parse("2026-07-23T05:00:00Z"), jakarta)

    @Test
    fun dateParserIsDeterministicAndNeverGuesses() {
        assertEquals("2026-07-24", parseIndonesianDateOrNull("besok", clock))
        assertEquals("2026-07-14", parseIndonesianDateOrNull("14/07/2026", clock))
        assertEquals("2026-07-14", parseIndonesianDateOrNull("14 Juli 2026", clock))
        assertNull(parseIndonesianDateOrNull("nanti kalau sempat", clock))
        assertNull(parseIndonesianDateOrNull("32/07/2026", clock))
    }

    @Test
    fun timeParserRejectsBareAndInvalidNumbers() {
        assertEquals("17:00", parseIndonesianTime("jam 5 sore").first)
        assertEquals("10:00" to "11:00", parseIndonesianTime("jam 10-11"))
        assertEquals("10:00", parseIndonesianTime("14/07/2026 jam 10").first)
        assertEquals(null to null, parseIndonesianTime("pizza 2"))
        assertEquals(null to null, parseIndonesianTime("jam 25"))
    }

    @Test
    fun todoTitleAloneDoesNotRequireDeadline() {
        val session = parseTodo("Beli galon")
        assertEquals("Beli galon", session.todoTitle)
        assertNull(session.todoDueDate)
        assertFalse(getEmptySlots(session).contains("todoDueDate"))
    }

    @Test
    fun eventSupportsNumericDateAndDoesNotInventTime() {
        val session = parseEvent("Meeting tim 14/07/2026 di ruang rapat")
        assertEquals("2026-07-14", session.eventDate)
        assertNull(session.eventStartTime)
        assertFalse(session.eventAllDay)
        assertTrue(getEmptySlots(session).contains("eventTime"))
    }

    @Test
    fun eventRejectsInvalidExplicitTimeInsteadOfCreatingAllDayEvent() {
        val session = parseEvent("Buat acara meeting besok jam 25")
        assertEquals("meeting", session.eventTitle?.lowercase())
        assertNull(session.eventStartTime)
        assertTrue(session.eventTimeInvalid)
        assertFalse(session.eventAllDay)
        assertTrue(getEmptySlots(session).contains("eventTime"))
    }

    @Test
    fun eventAndNotesStripExplicitCreatePrefix() {
        assertEquals("Meeting tim", parseEvent("Buat acara Meeting tim besok").eventTitle)
        val note = parseNotes("Buat catatan Ide produk: validasi parser")
        assertEquals("Ide produk", note.notesTitle)
        assertEquals("validasi parser", note.notesBody)
    }

    @Test
    fun financeExplicitTypeBeatsToolbarAndTotalIsNotMultipliedTwice() {
        val categories = listOf(Category(id = 1, name = "Makanan", color = "#fff", icon = "food"))
        val income = parseFinance("Gajian 5 juta", categories, selectedType = "Pengeluaran")
        assertEquals("income", income.financeType)
        assertEquals(5_000_000L, income.financeTotalAmount)

        val total = parseFinance("Makanan pizza 2 100rb", categories)
        assertEquals(2, total.financeQty)
        assertEquals(100_000L, total.financeTotalAmount)
        assertFalse(total.financeIsUnitPriceMode)
    }

    @Test
    fun financeWithoutAmountKeepsAmountMissing() {
        val categories = listOf(Category(id = 1, name = "Makanan", color = "#fff", icon = "food"))
        val session = parseFinance("Beli makanan", categories)
        assertNull(session.financeTotalAmount)
        assertNull(session.financeUnitPrice)
        assertTrue(getEmptySlots(session).contains("financeAmount"))
    }

    @Test
    fun productLanguageExamplesAreParsedWithoutInventingValues() {
        val categories = listOf(Category(id = 1, name = "Makanan", color = "#fff", icon = "food"))
        assertEquals("11:00", parseIndonesianTime("jam 11 siang").first)
        assertEquals(5_000L, parseFinance("Beli es teh 1 goceng", categories).financeTotalAmount)
        assertEquals("income", parseFinance("Di transfer 2 juta", categories).financeType)

        val vagueTodo = parseTodo("Kerjain ntar")
        assertNull(vagueTodo.todoTitle)
        assertTrue(getEmptySlots(vagueTodo).containsAll(listOf("todoTitle", "todoDueDate")))

        val reminder = parseTodo("Ingatin ada tugas")
        assertNull(reminder.todoTitle)
        assertTrue(getEmptySlots(reminder).containsAll(listOf("todoTitle", "todoDueDate")))
    }
}

package com.example.parser

import com.example.data.local.CatEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class EventCalendarQueryTest {
    private val clock = Clock.fixed(Instant.parse("2026-07-21T03:00:00Z"), DateRangeResolver.JAKARTA)

    @Test
    fun explicitIndonesianDateKeepsMeetingAsTitleTerm() {
        val query = DateRangeResolver.resolve("meeting tanggal 20 Juli 2026", clock)
        val start = Instant.ofEpochMilli(query.startMillis).atZone(DateRangeResolver.JAKARTA).toLocalDate()
        val end = Instant.ofEpochMilli(query.endMillisExclusive).atZone(DateRangeResolver.JAKARTA).toLocalDate()
        assertEquals(LocalDate.of(2026, 7, 20), start)
        assertEquals(LocalDate.of(2026, 7, 21), end)
        assertEquals(listOf("meeting"), query.titleTerms)
    }

    @Test
    fun relativeAndWeeklyRangesUseJakartaClock() {
        val today = DateRangeResolver.resolve("jadwal hari ini", clock)
        val yesterday = DateRangeResolver.resolve("jadwal kemarin", clock)
        val week = DateRangeResolver.resolve("jadwal minggu ini", clock)
        fun date(millis: Long) = Instant.ofEpochMilli(millis).atZone(DateRangeResolver.JAKARTA).toLocalDate()
        assertEquals(LocalDate.of(2026, 7, 21), date(today.startMillis))
        assertEquals(LocalDate.of(2026, 7, 20), date(yesterday.startMillis))
        assertEquals(LocalDate.of(2026, 7, 20), date(week.startMillis))
        assertEquals(LocalDate.of(2026, 7, 27), date(week.endMillisExclusive))
    }

    @Test
    fun locationAndCalendarScopeAreParsedSeparately() {
        val query = DateRangeResolver.resolve("jadwal hari ini di Kantor Pusat?", clock, setOf(4))
        assertEquals(listOf("kantor", "pusat"), query.locationTerms)
        assertTrue(query.titleTerms.isEmpty())
        assertEquals(setOf(4), query.calendarIds)
    }

    @Test
    fun allDayAndOvernightEventsReceiveStructuredEpochs() {
        val allDay = CatEvent(title = "Libur", date = "2026-07-21", time = "Seharian", isAllDay = true)
            .withStructuredTime()
        val overnight = CatEvent(title = "Jaga malam", date = "2026-07-21", time = "22:00-01:00")
            .withStructuredTime()

        assertFalse(allDay.isLegacyDate)
        assertEquals(86_399_999L, allDay.endEpochMillis!! - allDay.startEpochMillis!!)
        assertFalse(overnight.isLegacyDate)
        assertEquals(Duration.ofHours(3).toMillis(), overnight.endEpochMillis!! - overnight.startEpochMillis!!)
    }
}

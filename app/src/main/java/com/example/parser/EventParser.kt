package com.example.parser

import com.example.data.local.CatEvent
import com.example.ui.chat.RuleEngineSession
import java.util.Locale
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

data class CalendarQuery(
    val startMillis: Long,
    val endMillisExclusive: Long,
    val titleTerms: List<String> = emptyList(),
    val locationTerms: List<String> = emptyList(),
    val calendarIds: Set<Int>? = null
)

object DateRangeResolver {
    val JAKARTA: ZoneId = ZoneId.of("Asia/Jakarta")
    private val months = mapOf(
        "januari" to 1, "februari" to 2, "maret" to 3, "april" to 4,
        "mei" to 5, "juni" to 6, "juli" to 7, "agustus" to 8,
        "september" to 9, "oktober" to 10, "november" to 11, "desember" to 12,
        "jan" to 1, "feb" to 2, "mar" to 3, "apr" to 4, "jun" to 6,
        "jul" to 7, "agu" to 8, "sep" to 9, "okt" to 10, "nov" to 11, "des" to 12
    )

    fun resolve(
        text: String,
        clock: Clock = Clock.system(JAKARTA),
        calendarIds: Set<Int>? = null
    ): CalendarQuery {
        val clean = text.lowercase(Locale.ROOT)
        val today = LocalDate.now(clock.withZone(JAKARTA))
        val (startDate, endDateExclusive) = resolveDates(clean, today)
        val locationTerms = Regex("(?:\\bdi\\b|@)\\s+([\\p{L}0-9 _'-]+?)(?=,|\\?|$)")
            .find(clean)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotBlank() }
            ?.split(Regex("\\s+")) ?: emptyList()
        val titleText = clean
            .replace(Regex("(?:\\bdi\\b|@)\\s+[\\p{L}0-9 _'-]+?(?=,|\\?|$)"), " ")
            .replace(Regex("jadwal|agenda|acara|event|tanggal|tgl|hari ini|kemarin|besok|minggu ini|minggu lalu|bulan ini|dari|sampai|hingga"), " ")
            .replace(Regex("\\d{1,2}(?:[/-]\\d{1,2}(?:[/-]\\d{2,4})?)?"), " ")
            .replace(Regex(months.keys.joinToString("|") { Regex.escape(it) }), " ")
            .replace(Regex("\\b20\\d{2}\\b"), " ")
            .replace(Regex("\\s+"), " ").trim(' ', '?', '.', ',')
        val titleTerms = titleText.split(Regex("\\s+")).filter { it.length > 1 }
        return CalendarQuery(
            startMillis = startDate.atStartOfDay(JAKARTA).toInstant().toEpochMilli(),
            endMillisExclusive = endDateExclusive.atStartOfDay(JAKARTA).toInstant().toEpochMilli(),
            titleTerms = titleTerms,
            locationTerms = locationTerms,
            calendarIds = calendarIds
        )
    }

    private fun resolveDates(text: String, today: LocalDate): Pair<LocalDate, LocalDate> {
        if (text.contains("minggu lalu")) {
            val start = today.minusWeeks(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return start to start.plusWeeks(1)
        }
        if (text.contains("minggu ini")) {
            val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            return start to start.plusWeeks(1)
        }
        if (text.contains("bulan ini")) {
            val month = YearMonth.from(today)
            return month.atDay(1) to month.plusMonths(1).atDay(1)
        }
        val relative = when {
            text.contains("kemarin") -> today.minusDays(1)
            text.contains("besok") -> today.plusDays(1)
            text.contains("hari ini") -> today
            else -> null
        }
        if (relative != null) return relative to relative.plusDays(1)

        val compactRange = Regex("(\\d{1,2})\\s*(?:sampai|hingga|-)\\s*(\\d{1,2})\\s+([a-z]+)(?:\\s+(20\\d{2}))?").find(text)
        if (compactRange != null) {
            val month = months[compactRange.groupValues[3]]
            val year = compactRange.groupValues[4].toIntOrNull() ?: today.year
            val start = month?.let { runCatching { LocalDate.of(year, it, compactRange.groupValues[1].toInt()) }.getOrNull() }
            val end = month?.let { runCatching { LocalDate.of(year, it, compactRange.groupValues[2].toInt()) }.getOrNull() }
            if (start != null && end != null) return start to end.plusDays(1)
        }

        val explicit = Regex("(\\d{1,2})\\s+([a-z]+)(?:\\s+(20\\d{2}))?").findAll(text).toList()
        if (explicit.isNotEmpty()) {
            fun parse(match: MatchResult): LocalDate? {
                val day = match.groupValues[1].toIntOrNull() ?: return null
                val month = months[match.groupValues[2]] ?: return null
                val year = match.groupValues[3].toIntOrNull() ?: today.year
                return runCatching { LocalDate.of(year, month, day) }.getOrNull()
            }
            val start = parse(explicit.first())
            if (start != null) {
                val end = explicit.getOrNull(1)?.let(::parse) ?: start
                return start to end.plusDays(1)
            }
        }
        val iso = Regex("(20\\d{2})-(\\d{1,2})-(\\d{1,2})").findAll(text).toList()
        if (iso.isNotEmpty()) {
            fun parseIso(m: MatchResult) = LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            val start = parseIso(iso.first())
            val end = iso.getOrNull(1)?.let(::parseIso) ?: start
            return start to end.plusDays(1)
        }
        return today to today.plusDays(1)
    }
}

fun CatEvent.withStructuredTime(): CatEvent {
    if (startEpochMillis != null) return this
    val zone = runCatching { ZoneId.of(zoneId) }.getOrDefault(DateRangeResolver.JAKARTA)
    val localDate = runCatching { LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE) }.getOrNull()
        ?: return copy(isLegacyDate = true)
    val allDay = isAllDay || time.equals("Seharian", ignoreCase = true)
    val startTime = if (allDay) LocalTime.MIDNIGHT else runCatching {
        LocalTime.parse(time.substringBefore("-").trim())
    }.getOrNull() ?: return copy(isLegacyDate = true)
    val start = localDate.atTime(startTime).atZone(zone).toInstant().toEpochMilli()
    val end = if (allDay) {
        localDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    } else {
        val parsedEnd = runCatching { LocalTime.parse(time.substringAfter("-", "").trim()) }.getOrNull()
        if (parsedEnd == null) start else {
            val endDate = if (!parsedEnd.isAfter(startTime)) localDate.plusDays(1) else localDate
            endDate.atTime(parsedEnd).atZone(zone).toInstant().toEpochMilli()
        }
    }
    return copy(startEpochMillis = start, endEpochMillis = end, zoneId = zone.id, isLegacyDate = false)
}

// ─────────────────────────────────────────────────────────────────────────────
//  EVENT RULE ENGINE
//
//  Key fixes:
//  1. Time HANYA diparse jika ada "jam"/"pk."/HH:MM/pagi/sore/malam.
//     Old: angka apapun (termasuk qty) dianggap jam → "pizza 2" → 02:00. SALAH.
//  2. Location: hanya setelah "di" atau "@" dengan boundary yang benar.
//  3. Date keywords di-strip dari title setelah diparse.
//  4. All-day default jika tidak ada sinyal waktu.
// ─────────────────────────────────────────────────────────────────────────────

private val EVENT_DATE_KEYWORDS = listOf(
    "hari ini", "besok", "lusa",
    "senin", "selasa", "rabu", "kamis", "jumat", "sabtu", "minggu",
    "januari", "februari", "maret", "april", "mei", "juni", "juli", "agustus", "september", "oktober", "november", "desember",
    "jan", "feb", "mar", "apr", "jun", "jul", "agu", "sep", "okt", "nov", "des"
)

// Time range: "jam 10-11", "10:00-11:00"
private val TIME_RANGE_REGEX = Regex(
    """(?:jam\s*)?(\d{1,2})[.:]?(\d{0,2})\s*[-–/]\s*(\d{1,2})[.:]?(\d{0,2})""",
    RegexOption.IGNORE_CASE
)
// Single time: "jam 10", "pk. 09:00", "10.30 sore"
private val TIME_SINGLE_REGEX = Regex(
    """(?:jam|pk\.?|pukul)\s*(\d{1,2})[.:]?(\d{0,2})\s*(pagi|siang|sore|malam)?""",
    RegexOption.IGNORE_CASE
)
// HH:MM eksplisit tanpa keyword
private val TIME_EXPLICIT_REGEX = Regex("""\b(\d{1,2}):(\d{2})\s*(pagi|siang|sore|malam)?""")

// Lokasi: "di Tempat" atau "@ Tempat"
// FIX #5: blacklist kata non-lokasi umum setelah "di"
private val NON_LOCATION_WORDS = setOf(
    "depan", "belakang", "dalam", "luar", "awal", "akhir",
    "sini", "sana", "mana", "malam", "pagi", "siang", "sore",
    "antara", "sekitar", "dekat", "tengah", "bawah", "atas"
)
private val LOCATION_REGEX = Regex(
    """(?:\bdi\b|@)\s*([A-Za-z0-9 _\-']+?)(?=,|\.|\n|\s{2,}|jam|pk\.|$)""",
    RegexOption.IGNORE_CASE
)
private val ALLDAY_KW = Regex("(?i)\\b(seharian|all[- ]day|sepanjang hari|whole day)\\b")

fun parseEvent(text: String): RuleEngineSession {
    val clean = text.lowercase(Locale.ROOT)
    var working = text.trim().replace(
        Regex("(?i)^(?:buat|tambah)\\s+(?:acara|event)\\s+|^jadwalkan\\s+"),
        ""
    ).trim()
    // Strip conversational filler only when the following word is not a proper-name token.
    if (Regex("(?i)^ada\\s+").containsMatchIn(working)) {
        val afterAda = working.replaceFirst(Regex("(?i)^ada\\s+"), "")
        val first = afterAda.split(Regex("\\s+")).firstOrNull().orEmpty()
        if (first.firstOrNull()?.isLowerCase() == true) working = afterAda
    }

    val isAllDay = ALLDAY_KW.containsMatchIn(clean)
    if (isAllDay) working = ALLDAY_KW.replace(working, "").trim()

    val locMatch = LOCATION_REGEX.find(working)
    // FIX #5: tolak hasil jika kata pertama ada di blacklist non-lokasi
    val rawLocation = locMatch?.groupValues?.get(1)?.trim()
    val location = rawLocation?.takeIf { loc ->
        loc.length > 1 && !NON_LOCATION_WORDS.contains(loc.split(" ").first().lowercase(Locale.ROOT))
    }
    if (locMatch != null && location != null)
        working = working.replace(locMatch.value, "").trim()

    val date = parseIndonesianDateOrNull(text)
    val hasDate = date != null

    if (hasDate) {
        working = working.replace(Regex("(?i)\\b(?:tgl\\.?|tanggal)\\s*\\d{1,2}\\b"), "").trim()
        working = working.replace(Regex("\\b\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?\\b"), "").trim()
        working = working.replace(Regex("(?i)\\b\\d{1,2}\\s+(?:jan|feb|mar|apr|mei|jun|jul|agu|sep|okt|nov|des|januari|februari|maret|april|juni|juli|agustus|september|oktober|november|desember)(?:\\s+20\\d{2})?\\b"), "").trim()
        for (kw in EVENT_DATE_KEYWORDS)
            working = working.replace(Regex("(?i)\\b${Regex.escape(kw)}\\b"), "").trim()
    }

    // FIX UTAMA: hanya parse waktu jika ada sinyal eksplisit
    val hasTimeSignal = clean.contains("jam") || clean.contains("pk.") || clean.contains("pukul") ||
                        TIME_EXPLICIT_REGEX.containsMatchIn(clean) ||
                        listOf("pagi", "siang", "sore", "malam").any { clean.contains(it) }

    var startTime: String? = null
    var endTime:   String? = null

    if (!isAllDay && hasTimeSignal) {
        // FIX #3: pastikan angka range adalah jam valid (≤ 23), bukan tanggal seperti "14-07"
        val rangeMatch = TIME_RANGE_REGEX.find(working)?.takeIf { m ->
            (m.groupValues[1].toIntOrNull() ?: 99) <= 23 &&
            (m.groupValues[3].toIntOrNull() ?: 99) <= 23
        }
        if (rangeMatch != null) {
            startTime = formatHHMM(rangeMatch.groupValues[1], rangeMatch.groupValues[2], null)
            endTime   = formatHHMM(rangeMatch.groupValues[3], rangeMatch.groupValues[4], null)
            working = working.replace(rangeMatch.value, "").trim()
        } else {
            val singleMatch = TIME_SINGLE_REGEX.find(working) ?: TIME_EXPLICIT_REGEX.find(working)
            if (singleMatch != null) {
                startTime = formatHHMM(
                    singleMatch.groupValues[1],
                    singleMatch.groupValues[2].ifEmpty { "0" },
                    singleMatch.groupValues.getOrElse(3) { "" }.lowercase(Locale.ROOT)
                )
                working = working.replace(singleMatch.value, "").trim()
            }
        }
    }

    working = working.replace(Regex("(?i)\\b(?:jam|pukul)\\b"), "")
        .replace(Regex("\\s+"), " ").trim()

    return RuleEngineSession(
        targetRole     = "Event",
        eventTitle     = working.ifEmpty { null },
        eventDate      = date,
        eventStartTime = startTime,
        eventEndTime   = endTime,
        eventAllDay    = isAllDay,
        eventTimeInvalid = hasTimeSignal && !isAllDay && startTime == null,
        eventLocation  = location
    )
}

private fun formatHHMM(hStr: String, mStr: String, period: String?): String? {
    var h = hStr.toIntOrNull() ?: return null
    val m = mStr.toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    when (period) {
        "sore", "malam" -> if (h in 1..11) h += 12
        "siang"         -> if (h in 1..10) h += 12
        "pagi"          -> if (h == 12) h = 0
    }
    return h.takeIf { it in 0..23 }?.let {
        String.format(java.util.Locale.US, "%02d:%02d", it, m)
    }
}

fun checkEventConflict(
    events: List<CatEvent>, date: String, startTime: String?, endTime: String?, allDay: Boolean
): Pair<Boolean, List<String>> {
    val conflicts = mutableListOf<String>()
    for (ev in events) {
        if (ev.date != date) continue
        if (allDay || ev.time == "Seharian") { conflicts.add(ev.title); continue }
        val evStart  = ev.time.substringBefore("-").trim()
        val evEnd    = ev.time.substringAfter("-", "").trim().ifEmpty { addMinutesToTime(evStart, 60) }
        val curStart = startTime ?: "00:00"
        val curEnd   = endTime   ?: addMinutesToTime(curStart, 60)
        if (timeOverlaps(curStart, curEnd, evStart, evEnd)) conflicts.add(ev.title)
    }
    return (conflicts.isNotEmpty()) to conflicts
}

fun addMinutesToTime(time: String, mins: Int): String {
    val parts = time.split(":")
    val total = (parts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 +
                (parts.getOrNull(1)?.toIntOrNull() ?: 0) + mins
    return String.format(java.util.Locale.US, "%02d:%02d", (total / 60) % 24, total % 60)
}

// FIX #10: konversi ke menit agar overnight (misal 22:00-01:00) dihitung benar
fun timeToMinutes(t: String): Int {
    val parts = t.split(":")
    return (parts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (parts.getOrNull(1)?.toIntOrNull() ?: 0)
}

fun timeOverlaps(s1: String, e1: String, s2: String, e2: String): Boolean {
    val s1m = timeToMinutes(s1)
    var e1m = timeToMinutes(e1)
    val s2m = timeToMinutes(s2)
    var e2m = timeToMinutes(e2)
    // Handle overnight: jika end < start, tambah 24 jam
    if (e1m < s1m) e1m += 24 * 60
    if (e2m < s2m) e2m += 24 * 60
    return s1m < e2m && s2m < e1m
}

package com.example.parser

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.TemporalAdjusters

private val JAKARTA_ZONE: ZoneId = ZoneId.of("Asia/Jakarta")
private val INDONESIAN_MONTHS = mapOf(
    "januari" to 1, "jan" to 1, "februari" to 2, "feb" to 2,
    "maret" to 3, "mar" to 3, "april" to 4, "apr" to 4,
    "mei" to 5, "juni" to 6, "jun" to 6, "juli" to 7, "jul" to 7,
    "agustus" to 8, "agu" to 8, "september" to 9, "sep" to 9,
    "oktober" to 10, "okt" to 10, "november" to 11, "nov" to 11,
    "desember" to 12, "des" to 12
)
private val INDONESIAN_DAYS = mapOf(
    "senin" to DayOfWeek.MONDAY, "selasa" to DayOfWeek.TUESDAY,
    "rabu" to DayOfWeek.WEDNESDAY, "kamis" to DayOfWeek.THURSDAY,
    "jumat" to DayOfWeek.FRIDAY, "jum'at" to DayOfWeek.FRIDAY,
    "sabtu" to DayOfWeek.SATURDAY, "minggu" to DayOfWeek.SUNDAY
)

fun parseNumberOrMoney(text: String): Long? {
    val clean = text.lowercase(Locale.ROOT)
        .replace("rp", "")
        .replace("harganya", "")
        .replace("seharga", "")
        .replace("senilai", "")
        .trim()
    
    val pattern = Regex("(\\d+(?:[.,]\\d+)*)\\s*(jt|juta|rb|ribu|k)?")
    val matches = pattern.findAll(clean).toList()
    if (matches.isEmpty()) return null

    // 1. Prioritize match with explicit money unit
    val explicitMoneyMatch = matches.firstOrNull { it.groupValues[2].isNotEmpty() }
    val selectedMatch = if (explicitMoneyMatch != null) {
        explicitMoneyMatch
    } else {
        // 2. Otherwise, find the match with the largest numeric value
        matches.maxByOrNull { match ->
            val numStr = match.groupValues[1].replace(",", ".")
            numStr.toDoubleOrNull() ?: 0.0
        } ?: matches.first()
    }

    val numStr = selectedMatch.groupValues[1].replace(",", ".")
    val num = numStr.toDoubleOrNull() ?: return null
    val unit = selectedMatch.groupValues[2]
    val multiplier = when (unit) {
        "rb", "ribu", "k" -> 1000.0
        "jt", "juta" -> 1000000.0
        else -> 1.0
    }
    return (num * multiplier).toLong()
}

fun parseIndonesianDateOrNull(
    text: String,
    clock: Clock = Clock.system(JAKARTA_ZONE)
): String? {
    val clean = text.lowercase(Locale.ROOT)
    val today = LocalDate.now(clock.withZone(JAKARTA_ZONE))
    val relative = when {
        Regex("\\bhari ini\\b").containsMatchIn(clean) -> today
        Regex("\\bbesok\\b").containsMatchIn(clean) -> today.plusDays(1)
        Regex("\\blusa\\b").containsMatchIn(clean) -> today.plusDays(2)
        else -> null
    }
    if (relative != null) return relative.toString()

    Regex("\\b(20\\d{2})-(\\d{1,2})-(\\d{1,2})\\b").find(clean)?.let { match ->
        return runCatching {
            LocalDate.of(match.groupValues[1].toInt(), match.groupValues[2].toInt(), match.groupValues[3].toInt()).toString()
        }.getOrNull()
    }
    Regex("\\b(\\d{1,2})[/-](\\d{1,2})(?:[/-](\\d{2,4}))?\\b").find(clean)?.let { match ->
        val rawYear = match.groupValues[3].toIntOrNull()
        val year = when {
            rawYear == null -> today.year
            rawYear < 100 -> 2000 + rawYear
            else -> rawYear
        }
        return runCatching {
            LocalDate.of(year, match.groupValues[2].toInt(), match.groupValues[1].toInt()).toString()
        }.getOrNull()
    }
    Regex("\\b(\\d{1,2})\\s+([a-z]+)(?:\\s+(20\\d{2}))?\\b").find(clean)?.let { match ->
        val month = INDONESIAN_MONTHS[match.groupValues[2]] ?: return@let
        val year = match.groupValues[3].toIntOrNull() ?: today.year
        return runCatching { LocalDate.of(year, month, match.groupValues[1].toInt()).toString() }.getOrNull()
    }
    Regex("\\btgl(?:\\.|tanggal)?\\s*(\\d{1,2})\\b").find(clean)?.let { match ->
        return runCatching { LocalDate.of(today.year, today.monthValue, match.groupValues[1].toInt()).toString() }.getOrNull()
    }
    INDONESIAN_DAYS.entries.firstOrNull { (name, _) ->
        Regex("\\b${Regex.escape(name)}\\b").containsMatchIn(clean)
    }?.let { (_, day) ->
        return today.with(TemporalAdjusters.next(day)).toString()
    }
    return null
}

/** Legacy default is retained only for callers where "today" is an explicit domain default. */
fun parseIndonesianDate(text: String): String =
    parseIndonesianDateOrNull(text) ?: LocalDate.now(JAKARTA_ZONE).toString()

fun parseIndonesianTime(text: String): Pair<String?, String?> {
    val clean = text.lowercase(Locale.ROOT)

    fun normalize(hourText: String, minuteText: String, period: String): String? {
        var hour = hourText.toIntOrNull() ?: return null
        val minute = minuteText.ifBlank { "0" }.toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        when (period) {
            "sore", "malam" -> if (hour in 1..11) hour += 12
            // Product policy: "11 siang" is 11:00 and "12 siang" is 12:00.
            "siang" -> if (hour in 1..10) hour += 12
            "pagi" -> if (hour == 12) hour = 0
        }
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    val rangeMatch = Regex("(?:(?:\\bjam|\\bpk\\.?|\\bpukul)\\s*)?(\\d{1,2})(?:[.:](\\d{2}))?\\s*[-–]\\s*(\\d{1,2})(?:[.:](\\d{2}))?\\s*(pagi|siang|sore|malam)?\\b").find(clean)
    val rangeValue = rangeMatch?.value.orEmpty()
    val hasRangeSignal = listOf("jam", "pk", "pukul", ":", ".", "pagi", "siang", "sore", "malam")
        .any(rangeValue::contains)
    if (rangeMatch != null && hasRangeSignal) {
        val period = rangeMatch.groupValues[5]
        val start = normalize(rangeMatch.groupValues[1], rangeMatch.groupValues[2], period)
        val end = normalize(rangeMatch.groupValues[3], rangeMatch.groupValues[4], period)
        if (start != null && end != null) return start to end
    }

    Regex("(?:\\bjam|\\bpk\\.?|\\bpukul)\\s*(\\d{1,2})(?:[.:](\\d{2}))?\\s*(pagi|siang|sore|malam)?\\b")
        .find(clean)?.let { return normalize(it.groupValues[1], it.groupValues[2], it.groupValues[3]) to null }
    Regex("\\b(\\d{1,2})[.:](\\d{2})\\s*(pagi|siang|sore|malam)?\\b")
        .find(clean)?.let { return normalize(it.groupValues[1], it.groupValues[2], it.groupValues[3]) to null }
    Regex("\\b(\\d{1,2})\\s*(pagi|siang|sore|malam)\\b")
        .find(clean)?.let { return normalize(it.groupValues[1], "", it.groupValues[2]) to null }
    return null to null
}

fun parsePriority(text: String): String {
    val clean = text.lowercase(Locale.ROOT)
    return when {
        clean.contains("penting") || clean.contains("urgent") || clean.contains("tinggi") || clean.contains("segera") -> "Tinggi"
        clean.contains("santai") || clean.contains("nanti") || clean.contains("rendah") -> "Rendah"
        else -> "Sedang"
    }
}

fun parseIsRecurring(text: String): Boolean {
    val clean = text.lowercase(Locale.ROOT)
    return clean.contains("tiap") || clean.contains("setiap") || clean.contains("harian") || clean.contains("mingguan") || clean.contains("bulanan")
}

fun parseTags(text: String): List<String> {
    val tags = mutableListOf<String>()
    Regex("#([a-zA-Z0-9]+)").findAll(text).forEach { match ->
        tags.add(match.groupValues[1])
    }
    val matchCat = Regex("(?:kategori|tag)\\s+([a-zA-Z0-9]+)").find(text.lowercase(Locale.ROOT))
    if (matchCat != null) {
        val t = matchCat.groupValues[1]
        if (!tags.contains(t)) tags.add(t)
    }
    return tags
}

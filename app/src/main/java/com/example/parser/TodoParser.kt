package com.example.parser

import com.example.ui.chat.RuleEngineSession
import java.util.Locale

// ─────────────────────────────────────────────────────────────────────────────
//  TODO RULE ENGINE
//
//  Format: (Verb) TITLE (Deadline) (Jam) (Prioritas) (Berulang) (Kategori) (Catatan)
//
//  Key fixes:
//  1. hasDate TIDAK lagi aktif karena angka qty — hanya jika ada keyword tanggal
//  2. Time hanya diparse jika ada "jam"/"pk."/HH:MM/pagi/sore/malam
//  3. Angka qty tidak ikut masuk ke title
// ─────────────────────────────────────────────────────────────────────────────

private val VERBS = listOf(
    "kerjakan", "selesaikan", "buat", "ingatkan", "tolong", "remind",
    "tambah", "jadwalkan", "catat"
)

private val DATE_KEYWORDS = listOf(
    "hari ini", "besok", "lusa",
    "senin", "selasa", "rabu", "kamis", "jumat", "sabtu", "minggu",
    "januari", "februari", "maret", "april", "mei", "juni", "juli", "agustus", "september", "oktober", "november", "desember",
    "jan", "feb", "mar", "apr", "jun", "jul", "agu", "sep", "okt", "nov", "des"
)

private val PRIORITY_HIGH = Regex("(?i)\\b(penting|urgent|tinggi|segera|asap)\\b")
private val PRIORITY_LOW  = Regex("(?i)\\b(santai|nanti|rendah|kapan-kapan)\\b")
private val RECUR_REGEX   = Regex("(?i)\\b(tiap|setiap|harian|mingguan|bulanan|tahunan|rutin)\\b")
private val CAT_REGEX     = Regex("(?i)(?:kategori|label|tag)\\s+([a-zA-Z0-9]+)")
private val NOTE_REGEX    = Regex("(?i)catatan:\\s*(.+)")
private val TIME_STRIP    = Regex(
    """(?i)\s*(?:jam|pk\.?|pukul)\s*\d{1,2}[:.\s]?\d{0,2}\s*(?:pagi|siang|sore|malam)?\s*(?:-\s*\d{1,2}[:.\s]?\d{0,2})?"""
)

fun parseTodo(text: String): RuleEngineSession {
    val normalizedText = text.trim()
        .replace(Regex("(?i)^kerjain\\b"), "kerjakan")
        .replace(Regex("(?i)^ingatin\\b"), "ingatkan")
    val clean = normalizedText.lowercase(Locale.ROOT)
    var working = normalizedText
    val temporalVague = Regex("(?i)\\b(ntar|nanti|kapan-kapan)\\b").containsMatchIn(clean)
    val asksReminder = Regex("(?i)^ingatkan\\b").containsMatchIn(clean)

    for (v in VERBS) {
        if (working.lowercase(Locale.ROOT).startsWith(v)) {
            working = working.substring(v.length).trim(); break
        }
    }

    val noteMatch = NOTE_REGEX.find(working)
    val note = noteMatch?.groupValues?.get(1)?.trim()
    if (noteMatch != null) working = working.substring(0, noteMatch.range.first).trim()

    val catMatch = CAT_REGEX.find(working)
    val category = catMatch?.groupValues?.get(1)
    if (catMatch != null) working = working.replace(catMatch.value, "").trim()

    val isRecurring = RECUR_REGEX.containsMatchIn(working)
    working = RECUR_REGEX.replace(working, "").trim()

    val priority = when {
        PRIORITY_HIGH.containsMatchIn(working) -> "Tinggi"
        PRIORITY_LOW.containsMatchIn(working)  -> "Rendah"
        else                                   -> "Sedang"
    }
    working = working.replace(
        Regex("(?i)\\b(prioritas\\s+)?(penting|urgent|tinggi|segera|asap|santai|nanti|rendah|kapan-kapan)\\b"), ""
    ).trim()
    working = working.replace(Regex("(?i)\\b(ntar|nanti|kapan-kapan)\\b"), "").trim()

    // FIX UTAMA: cek tanggal hanya dari keyword nyata, bukan semua angka
    // FIX #4: pakai word boundary agar "Surabaya" tidak trigger "rabu"
    val hasDateKeyword = DATE_KEYWORDS.any { kw ->
        Regex("""\b${Regex.escape(kw)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(clean)
    }
    val parsedDate = parseIndonesianDateOrNull(text)
    val hasDate = hasDateKeyword || parsedDate != null

    val dueDate = parsedDate
    val dueTime = if (hasDate) parseIndonesianTimeSafe(text) else null

    if (hasDate) {
        working = working.replace(Regex("(?i)\\b(?:tgl\\.?|tanggal)\\s*\\d{1,2}\\b"), "").trim()
        working = working.replace(Regex("\\b\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?\\b"), "").trim()
        working = working.replace(Regex("(?i)\\b\\d{1,2}\\s+(?:jan|feb|mar|apr|mei|jun|jul|agu|sep|okt|nov|des|januari|februari|maret|april|juni|juli|agustus|september|oktober|november|desember)(?:\\s+20\\d{2})?\\b"), "").trim()
        for (kw in DATE_KEYWORDS)
            working = working.replace(Regex("(?i)\\b${Regex.escape(kw)}\\b"), "").trim()
        working = TIME_STRIP.replace(working, "").trim()
    }
    working = working.replace(Regex("\\s+"), " ").trim()

    val placeholderTitle = working.lowercase(Locale.ROOT).trim() in setOf("", "tugas", "todo", "ada tugas", "ingatkan", "kerjakan")
    return RuleEngineSession(
        targetRole      = "To-do",
        todoTitle       = working.takeUnless { placeholderTitle },
        todoDueDate     = dueDate,
        todoDueTime     = dueTime,
        todoPriority    = priority,
        todoIsRecurring = isRecurring,
        todoCategory    = category,
        todoNote        = note,
        todoTemporalVague = temporalVague,
        todoNeedsDeadlineClarification = asksReminder && dueDate == null
    )
}

/** Time parser aman: hanya parse jika ada sinyal waktu eksplisit */
fun parseIndonesianTimeSafe(text: String): String? {
    val clean = text.lowercase(Locale.ROOT)
    val hasSignal = clean.contains("jam") || clean.contains("pk.") || clean.contains("pukul") ||
                    Regex("\\d{1,2}:\\d{2}").containsMatchIn(clean) ||
                    listOf("pagi", "siang", "sore", "malam").any { clean.contains(it) }
    return if (hasSignal) parseIndonesianTime(text).first else null
}

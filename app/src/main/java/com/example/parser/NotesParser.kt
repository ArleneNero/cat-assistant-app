package com.example.parser

import com.example.ui.chat.RuleEngineSession

// ─────────────────────────────────────────────────────────────────────────────
//  NOTES RULE ENGINE
//
//  Format yang didukung (urutan prioritas):
//    1. "Title: Body content #tag1 #tag2"      → colon separator
//    2. "Title\nBody content"                  → multiline
//    3. "#tag1 #tag2 Body content"             → tags dulu, lalu body
//    4. Plain text → auto-title dari 6 kata pertama
//
//  Tags: selalu diambil dari seluruh teks (format #hashtag).
// ─────────────────────────────────────────────────────────────────────────────

fun parseNotes(text: String): RuleEngineSession {
    val trimmed = text.trim().replace(
        Regex("(?i)^(?:buat|tulis)\\s+(?:catatan|note)\\s+|^catat\\s+"),
        ""
    ).trim()
    val tags    = parseTags(trimmed)  // dari CommonParser

    // Format 1: "Title: body"
    val firstLine = trimmed.lines().first()
    if (firstLine.contains(':')) {
        val title = firstLine.substringBefore(':').trim()
        val rest  = firstLine.substringAfter(':').trim()
        val body  = (listOf(rest) + trimmed.lines().drop(1)).joinToString("\n").trim()
        return RuleEngineSession(
            targetRole = "Catatan",
            notesTitle = title.ifEmpty { null },
            notesBody  = body.ifEmpty { null },
            notesTags  = tags
        )
    }

    // Format 2: multiline
    val lines = trimmed.lines()
    if (lines.size > 1) {
        return RuleEngineSession(
            targetRole = "Catatan",
            notesTitle = lines.first().trim().ifEmpty { null },
            notesBody  = lines.drop(1).joinToString("\n").trim().ifEmpty { null },
            notesTags  = tags
        )
    }

    // Format 3: tags-first
    val tagMatches = Regex("#[a-zA-Z0-9]+").findAll(trimmed).toList()
    if (tagMatches.isNotEmpty() && trimmed.startsWith("#")) {
        val body = trimmed.substring(tagMatches.last().range.last + 1).trim()
        return RuleEngineSession(
            targetRole = "Catatan",
            notesTitle = autoTitle(body).ifEmpty { null },
            notesBody  = body.ifEmpty { trimmed },
            notesTags  = tags
        )
    }

    // Format 4: plain text
    return RuleEngineSession(
        targetRole = "Catatan",
        notesTitle = autoTitle(trimmed).ifEmpty { null },
        notesBody  = trimmed.ifEmpty { null },
        notesTags  = tags
    )
}

private fun autoTitle(body: String): String =
    body.split(Regex("\\s+")).filter { it.isNotEmpty() }
        .take(6).joinToString(" ").trimEnd(',', '.', ';')

package com.example.ui.chat

import java.util.Locale

/** Pure, UI-free routing policy for natural-language input. */
object InputHardening {
    const val INPUT_MAX_AI_CALLS = 1
    const val INPUT_AI_TARGETED_QUESTION_MIN_CONFIDENCE = 0.85f
    const val ASK_RAG_MIN_HYBRID_SCORE = 0.45f
    const val ASK_RAG_TOP_K = 5

    private val cancelCommand = Regex(
        """^\s*(batal|batalkan|cancel|ga jadi|gak jadi|tidak jadi)\s*[.!]?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val formatCommand = Regex(
        """^\s*(format|format\?|format dong|contoh format|cara input)\s*[.!]?\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val helpCommand = Regex(
        """^\s*(help|bantuan|tolong bantu|cara pakai|gimana cara pakai)\s*[.!]?\s*$""",
        RegexOption.IGNORE_CASE
    )

    fun isExactCancel(text: String): Boolean = cancelCommand.matches(text)
    fun isExactFormat(text: String): Boolean = formatCommand.matches(text)
    fun isExactHelp(text: String): Boolean = helpCommand.matches(text)
    fun shouldRunRetrieval(mode: InteractionMode): Boolean = mode == InteractionMode.ASK
    fun notesInputConfidence(mode: InteractionMode, targetRole: DomainRole, text: String): Float =
        if (mode == InteractionMode.INPUT && targetRole == DomainRole.NOTES && text.isNotBlank()) 1.0f else 0.0f

    /** Newline is a strong command delimiter. Conjunction splitting remains parser-specific. */
    fun splitStrongCommands(text: String): List<String> = text.lineSequence()
        .map(String::trim)
        .filter(String::isNotBlank)
        .toList()

    fun resolveTargetRole(text: String, activeRole: DomainRole, mentionedRole: DomainRole?): DomainRole {
        mentionedRole?.let { return it }
        val clean = text.lowercase(Locale.ROOT).trim()
        return when {
            Regex("""^\s*catat\s+tugas\b""").containsMatchIn(clean) -> DomainRole.TODO
            Regex("""^\s*(tulis|buat)\s+(hasil\s+rapat|catatan|note)\b""").containsMatchIn(clean) -> DomainRole.NOTES
            clean.contains("catat biaya") || clean.contains("catat hasil rapat") -> DomainRole.NOTES
            Regex("""\btransfer\b""").containsMatchIn(clean) -> DomainRole.FINANCE
            else -> activeRole
        }
    }

    fun isExplicitEventQuery(text: String): Boolean {
        val clean = text.lowercase(Locale.ROOT)
        val readSignal = listOf(
            "lihat", "tampilkan", "cari", "daftar", "list", "apa saja",
            "apakah ada", "ada apa", "jadwal apa", "kapan"
        ).any(clean::contains)
        return readSignal && listOf("jadwal", "agenda", "acara", "event", "meeting", "rapat", "pertemuan")
            .any(clean::contains)
    }

    fun isAmbiguousTransfer(text: String): Boolean {
        val clean = text.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
        if (!Regex("""\btransfer\b""").containsMatchIn(clean)) return false
        if (Regex("""\bdi\s*transfer\b|\bditransfer\b""").containsMatchIn(clean)) return false
        val hasSource = Regex("""\bdari\s+[\p{L}0-9_-]+""").containsMatchIn(clean)
        val hasDestination = Regex("""\bke\s+[\p{L}0-9_-]+""").containsMatchIn(clean)
        return !hasSource || !hasDestination
    }

    fun isMixedDomainBatch(segments: List<String>, activeRole: DomainRole): Boolean {
        if (segments.size < 2) return false
        return segments.map { resolveTargetRole(it, activeRole, null) }.distinct().size > 1
    }

    // -----------------------------------------------------------------
    // R3 - Gerbang perintah destruktif (P1 "perintah bukan substring",
    //      P2 "destruktif butuh target eksplisit").
    // -----------------------------------------------------------------
    private fun normalizeCommand(text: String): String =
        text.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim().trimEnd('.', '!', '?', ' ')

    /**
     * True hanya bila salah satu [verbs] berdiri sendiri di AWAL kalimat dan
     * sisanya merupakan rujukan target: angka, kutipan judul, atau kata benda
     * domain pada [targetNouns]. Pencocokan `contains()` tidak pernah dipakai.
     */
    fun isDestructiveCommand(text: String, verbs: List<String>, targetNouns: List<String>): Boolean {
        val clean = normalizeCommand(text)
        val verb = verbs.firstOrNull { clean == it || clean.startsWith("$it ") } ?: return false
        val rest = clean.removePrefix(verb).trim()
        if (rest.isEmpty()) return true
        if (rest.first().isDigit()) return true
        if (rest.startsWith("\"") || rest.startsWith("'")) return true
        return targetNouns.any { rest == it || rest.startsWith("$it ") || rest.startsWith("$it:") }
    }

    /** Perintah destruktif tanpa target apa pun: wajib klarifikasi, bukan hapus spekulatif. */
    fun isBareDestructiveCommand(text: String, verbs: List<String>): Boolean {
        val clean = normalizeCommand(text)
        return verbs.any { clean == it }
    }

    // -----------------------------------------------------------------
    // R6 - Penyempitan fact envelope mode Tanya.
    // -----------------------------------------------------------------
    const val ASK_ENVELOPE_MAX_ROWS_PER_DOMAIN = 20
    const val ASK_ENVELOPE_NOTE_SNIPPET_CHARS = 160

    private val domainKeywords: Map<DomainRole, List<String>> = mapOf(
        DomainRole.FINANCE to listOf(
            "saldo", "uang", "duit", "transaksi", "pengeluaran", "pemasukan", "belanja",
            "dompet", "wallet", "budget", "anggaran", "hutang", "utang", "tabungan",
            "rupiah", "rp", "biaya", "harga", "bayar", "keuangan", "laporan"
        ),
        DomainRole.TODO to listOf(
            "tugas", "todo", "to-do", "deadline", "tenggat", "prioritas", "proyek",
            "project", "checklist", "pekerjaan", "overdue", "terlambat"
        ),
        DomainRole.EVENT to listOf(
            "acara", "event", "jadwal", "agenda", "meeting", "rapat", "pertemuan",
            "kalender", "undangan", "bentrok"
        ),
        DomainRole.NOTES to listOf(
            "catatan", "note", "notes", "tulisan", "memo", "tag", "folder", "arsip"
        )
    )

    /**
     * Domain yang relevan untuk sebuah pertanyaan: sinyal kata kunci domain plus
     * peran aktif. Domain lain tidak dikirim ke penyedia AI.
     */
    fun askDomains(text: String, targetRole: DomainRole): Set<DomainRole> {
        val clean = text.lowercase(Locale.ROOT)
        val matched = domainKeywords.filterValues { keywords ->
            keywords.any { kw ->
                Regex("\\b" + Regex.escape(kw) + "\\b", RegexOption.IGNORE_CASE).containsMatchIn(clean)
            }
        }.keys
        return if (matched.isEmpty()) setOf(targetRole) else matched + targetRole
    }

    /** Skor leksikal sederhana untuk mengurutkan baris envelope berdasarkan relevansi. */
    fun lexicalOverlapScore(query: String, text: String): Int {
        val terms = query.lowercase(Locale.ROOT)
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length > 2 }
            .toSet()
        if (terms.isEmpty()) return 0
        val haystack = text.lowercase(Locale.ROOT)
        return terms.count { haystack.contains(it) }
    }

    fun noteSnippet(content: String): String =
        content.replace(Regex("\\s+"), " ").trim().take(ASK_ENVELOPE_NOTE_SNIPPET_CHARS)
}

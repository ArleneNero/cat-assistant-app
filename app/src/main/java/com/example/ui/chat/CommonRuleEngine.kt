package com.example.ui.chat

import com.example.data.local.*
import com.example.parser.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class CatNote(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val content: String,
    val tags: List<String> = emptyList(),
    val timestamp: Long = System.currentTimeMillis(),
    val sourceRoleId: String? = null,
    val sourceRoomId: Int? = null,
    val sourceMessageId: String? = null,
    val folderId: Int? = null,
    val isPinned: Boolean = false
)

data class RuleEngineSession(
    val targetRole: String, // "Keuangan", "To-do", "Event", "Catatan"
    var financeDescription: String? = null,
    var financeUnitPrice: Long? = null,
    var financeCategory: String? = null,
    var financeQty: Int = 1,
    var financeType: String = "expense", // "expense" or "income"
    var financeDate: String? = null,
    var financeTotalAmount: Long? = null,
    var financeIsUnitPriceMode: Boolean = false,
    var financeWalletId: Int? = null,
    
    var todoTitle: String? = null,
    var todoDueDate: String? = null,
    var todoDueTime: String? = null,
    var todoPriority: String = "Sedang",
    var todoIsRecurring: Boolean = false,
    var todoCategory: String? = null,
    var todoNote: String? = null,
    var todoTemporalVague: Boolean = false,
    var todoNeedsDeadlineClarification: Boolean = false,
    
    var eventTitle: String? = null,
    var eventDate: String? = null,
    var eventStartTime: String? = null,
    var eventEndTime: String? = null,
    var eventAllDay: Boolean = false,
    var eventTimeInvalid: Boolean = false,
    var eventLocation: String? = null,
    
    var notesTitle: String? = null,
    var notesBody: String? = null,
    var notesTags: List<String> = emptyList(),
    
    val sourceRoleId: String? = null,
    val sourceRoomId: Int? = null,
    val sourceMessageId: String? = null,
    var requestContext: RequestContext? = null
)

val PLACEHOLDER_WORDS = setOf("transaksi", "transaction", "pengeluaran", "pemasukan", "-", "n/a")
val MONEY_UNITS = setOf("jt", "juta", "rb", "ribu", "k", "rp")
val MONEY = Regex("(\\d+[.,]?\\d*)\\s*(jt|juta|rb|ribu|k)?", RegexOption.IGNORE_CASE)
val QTY_PAT = Regex("(\\d+)\\s*(x|pcs|buah|porsi|biji|butir|bungkus|gelas|cup|kg|gram)", RegexOption.IGNORE_CASE)
val CANCEL = setOf("batal", "batalkan", "cancel", "gajadi", "ga jadi", "gak jadi", "udahan")

val REPORT = setOf("laporan", "rekap", "ringkasan", "report", "total pengeluaran", "total pemasukan")
val BALANCE = setOf("saldo", "sisa", "sisa uang", "balance", "berapa uangku", "uangku")
val GREET = setOf("hai", "halo", "hi", "hey", "selamat pagi", "selamat siang", "selamat sore", "selamat malam", "meow", "makasih", "terima kasih")
val HELP = setOf("help", "bantuan", "cara", "gimana", "bagaimana")

val INCOME_HINT  = setOf("gaji","gajian","dapat","terima","masuk","bonus","untung","cashback")
val EXPENSE_HINT = setOf("beli","bayar","keluar","belanja","jajan","top up","isi")

val TX_REF = Regex("@?(TRX-\\d{6}-\\d{3})", RegexOption.IGNORE_CASE)



fun isFormatRequest(text: String): Boolean {
    val clean = text.lowercase(Locale.ROOT)
    return clean.contains("format?") || clean.contains("contoh format") || clean.contains("formatnya gimana") || 
           clean.contains("gimana cara input") || clean.contains("cara nulisnya") || clean.contains("contoh?") ||
           clean.contains("cara input")
}

fun getFormatHelpMessage(activeRole: String, showAll: Boolean = false): String {
    val financeBlock = """
        Format yang bisa kamu gunakan
        Keuangan: (Kategori) (Deskripsi) (Qty) (Harga)
        Contoh: "Makanan ayam goreng 2 harganya 20 rb"
    """.trimIndent()
    
    val todoBlock = """
        Format yang bisa kamu gunakan
        To-do: (Nama Tugas) (Deadline — opsional: tanggal + jam) (Prioritas — opsional) (Berulang — opsional) (Kategori/Label — opsional) (Catatan — opsional)
        Contoh: "Kerjakan laporan bulanan besok jam 5 sore prioritas tinggi kategori kerjaan"
    """.trimIndent()
    
    val eventBlock = """
        Format yang bisa kamu gunakan
        Event: (Nama Acara) (Tanggal) (Jam — OPSIONAL) (Lokasi — opsional)
        Contoh: "Meeting tim Jumat jam 10-11 di ruang rapat"
    """.trimIndent()
    
    val notesBlock = """
        Format yang bisa kamu gunakan
        Catatan: (Judul) (Isi Catatan) (#Tag/Kategori)
        Contoh: "Ide fitur: tambahkan mode gelap dan sinkronisasi cloud #produk #ide"
    """.trimIndent()
    
    return if (showAll) {
        "${financeBlock}\n\n${todoBlock}\n\n${eventBlock}\n\n${notesBlock}"
    } else {
        when (activeRole) {
            "Keuangan" -> financeBlock
            "To-do" -> todoBlock
            "Event" -> eventBlock
            "Catatan" -> notesBlock
            else -> financeBlock
        }
    }
}

fun calculateRuleEngineConfidence(
    text: String,
    activeRole: String,
    categoriesList: List<Category>,
    hasActiveSession: Boolean
): Double {
    val clean = text.lowercase(Locale.ROOT)
    
    if (isFormatRequest(clean)) return 1.0
    if (hasActiveSession) return 1.0
    
    if (hasIntentMatch(clean, CANCEL)) return 1.0
    if (isGreeting(clean)) return 1.0
    if (hasIntentMatch(clean, REPORT)) return 1.0
    if (hasIntentMatch(clean, BALANCE)) return 1.0
    if (hasIntentMatch(clean, HELP)) return 1.0

    val financeVerbs = listOf("beli", "bayar", "belanja", "jual", "jajan", "gaji", "pemasukan", "pengeluaran", "transaksi", "pencatatan")
    val todoVerbs = listOf("buat tugas", "tambah tugas", "tugas baru", "todo baru", "selesaikan", "hapus tugas", "buka tugas", "cari tugas", "tugas", "todo")
    val eventVerbs = listOf("buat acara", "tambah acara", "jadwal", "kalender", "event baru", "acara baru", "buka acara", "hapus acara", "acara", "event", "meeting", "rapat", "pertemuan", "janji", "rapot", "kondangan")
    val noteVerbs = listOf("buat catatan", "tulis catatan", "catatan baru", "catat", "buka catatan", "hapus catatan", "cari catatan", "tampilkan catatan", "notes", "checklist")

    when (activeRole) {
        "Keuangan" -> {
            if (financeVerbs.any { clean.contains(it) }) {
                val hasMoney = MONEY.containsMatchIn(text)
                return if (hasMoney) 1.0 else 0.85
            }
            
            val categoryWords = categoriesList.map { it.name.lowercase(Locale.ROOT) }.toSet()
            val tokens = clean.split(Regex("\\s+"))
            val hasCategory = tokens.any { it in categoryWords }
            val hasMoney = MONEY.containsMatchIn(text)
            val hasQty = QTY_PAT.containsMatchIn(text)
            val cleanDesc = extractDescription(text, categoriesList, emptyList())
            val hasDesc = cleanDesc.isNotEmpty() && cleanDesc != "Transaksi"
            
            var score = 0.0
            if (hasMoney) score += 0.65
            if (hasCategory) score += 0.15
            if (hasQty) score += 0.10
            if (hasDesc) score += 0.10
            
            return minOf(1.0, score)
        }
        "To-do" -> {
            if (todoVerbs.any { clean.contains(it) }) return 1.0
            
            val isRec = parseIsRecurring(text)
            val priority = parsePriority(text)
            val hasDate = clean.contains("hari ini") || clean.contains("besok") || clean.contains("lusa") || 
                          clean.contains("senin") || clean.contains("selasa") || clean.contains("rabu") || 
                          clean.contains("kamis") || clean.contains("jumat") || clean.contains("sabtu") || 
                          clean.contains("minggu")
            
            var score = 0.0
            if (isRec) score += 0.25
            if (priority != "Sedang") score += 0.15
            if (hasDate) score += 0.25
            if (clean.isNotBlank()) score += 0.05
            
            return minOf(1.0, score)
        }
        "Event" -> {
            if (eventVerbs.any { clean.contains(it) }) return 1.0
            
            val hasDate = clean.contains("hari ini") || clean.contains("besok") || clean.contains("lusa") || 
                          clean.contains("senin") || clean.contains("selasa") || clean.contains("rabu") || 
                          clean.contains("kamis") || clean.contains("jumat") || clean.contains("sabtu") || 
                          clean.contains("minggu")
            val hasLocation = clean.contains("di ") || clean.contains("@")
            
            var score = 0.0
            if (hasDate) score += 0.25
            if (hasLocation) score += 0.15
            if (clean.isNotBlank()) score += 0.05
            
            return minOf(1.0, score)
        }
        "Catatan" -> {
            if (noteVerbs.any { clean.contains(it) }) return 1.0
            if (clean.startsWith("catat:") || clean.startsWith("catat ")) return 1.0
            
            return if (clean.isNotBlank()) 1.0 else 0.0
        }
    }
    return 0.0
}

data class RuleConfidenceResult(
    val intent: String,
    val entities: Map<String, String>,
    val confidence: Float
)

fun evaluateRuleConfidence(
    text: String,
    activeRole: String,
    categoriesList: List<Category>,
    hasActiveSession: Boolean
): RuleConfidenceResult {
    val clean = text.lowercase(Locale.ROOT)
    val entities = mutableMapOf<String, String>()
    
    val isFormat = isFormatRequest(clean)
    val hasCancel = hasIntentMatch(clean, CANCEL)
    val hasGreet = isGreeting(clean)
    val hasReport = hasIntentMatch(clean, REPORT)
    val hasBalance = hasIntentMatch(clean, BALANCE)
    val hasHelp = hasIntentMatch(clean, HELP)
    
    if (isFormat) {
        return RuleConfidenceResult("FORMAT_HELP", emptyMap(), 1.0f)
    }
    if (hasActiveSession) {
        return RuleConfidenceResult("ACTIVE_SESSION_RESUME", emptyMap(), 1.0f)
    }
    if (hasCancel) {
        return RuleConfidenceResult("CANCEL", emptyMap(), 1.0f)
    }
    if (hasGreet) {
        return RuleConfidenceResult("GREET", emptyMap(), 1.0f)
    }
    if (hasReport) {
        return RuleConfidenceResult("REPORT", emptyMap(), 1.0f)
    }
    if (hasBalance) {
        return RuleConfidenceResult("BALANCE", emptyMap(), 1.0f)
    }
    if (hasHelp) {
        return RuleConfidenceResult("HELP", emptyMap(), 1.0f)
    }

    val financeVerbs = listOf("beli", "bayar", "belanja", "jual", "jajan", "gaji", "pemasukan", "pengeluaran", "transaksi", "pencatatan")
    val todoVerbs = listOf("buat tugas", "tambah tugas", "tugas baru", "todo baru", "selesaikan", "hapus tugas", "buka tugas", "cari tugas", "tugas", "todo")
    val eventVerbs = listOf("buat acara", "tambah acara", "jadwal", "kalender", "event baru", "acara baru", "buka acara", "hapus acara", "acara", "event", "meeting", "rapat", "pertemuan", "janji", "rapot", "kondangan")
    val noteVerbs = listOf("buat catatan", "tulis catatan", "catatan baru", "catat", "buka catatan", "hapus catatan", "cari catatan", "tampilkan catatan", "notes", "checklist")

    when (activeRole) {
        "Keuangan" -> {
            val isIncome = INCOME_HINT.any { clean.contains(it) } || clean.contains("gaji") || clean.contains("pemasukan")
            val intentName = if (isIncome) "ADD_INCOME" else "ADD_EXPENSE"
            
            val isExpense = EXPENSE_HINT.any { clean.contains(it) }
            val hasMoney = MONEY.containsMatchIn(text)
            
            if (hasMoney || isIncome || isExpense || financeVerbs.any { clean.contains(it) }) {
                if (hasMoney) entities["amount"] = MONEY.find(text)?.value ?: ""
                val cleanDesc = extractDescription(text, categoriesList, emptyList())
                if (cleanDesc.isNotEmpty() && cleanDesc != "Transaksi") entities["description"] = cleanDesc
                return RuleConfidenceResult(
                    intent = intentName,
                    entities = entities,
                    confidence = 1.0f
                )
            }
        }
        "To-do" -> {
            val isRec = parseIsRecurring(text)
            val priority = parsePriority(text)
            val hasDate = clean.contains("hari ini") || clean.contains("besok") || clean.contains("lusa") || 
                          clean.contains("senin") || clean.contains("selasa") || clean.contains("rabu") || 
                          clean.contains("kamis") || clean.contains("jumat") || clean.contains("sabtu") || 
                          clean.contains("minggu")
            
            entities["title"] = text
            if (isRec) entities["recurring"] = "true"
            if (priority != "Sedang") entities["priority"] = priority
            if (hasDate) entities["deadline"] = "true"
            
            var confidence = 0.1f
            if (todoVerbs.any { clean.contains(it) }) {
                confidence += 0.5f
            }
            if (hasDate) confidence += 0.2f
            if (priority != "Sedang") confidence += 0.1f
            if (isRec) confidence += 0.1f
            if (clean.isNotBlank()) confidence += 0.1f
            
            return RuleConfidenceResult(
                intent = "ADD_TODO",
                entities = entities,
                confidence = minOf(1.0f, confidence)
            )
        }
        "Event" -> {
            val hasDate = clean.contains("hari ini") || clean.contains("besok") || clean.contains("lusa") || 
                          clean.contains("senin") || clean.contains("selasa") || clean.contains("rabu") || 
                          clean.contains("kamis") || clean.contains("jumat") || clean.contains("sabtu") || 
                          clean.contains("minggu")
            val hasLocation = clean.contains("di ") || clean.contains("@")
            
            entities["title"] = text
            if (hasDate) entities["date"] = "true"
            if (hasLocation) entities["location"] = "true"
            
            var confidence = 0.1f
            if (eventVerbs.any { clean.contains(it) }) {
                confidence += 0.5f
            }
            if (hasDate) confidence += 0.2f
            if (hasLocation) confidence += 0.2f
            
            return RuleConfidenceResult(
                intent = "ADD_EVENT",
                entities = entities,
                confidence = minOf(1.0f, confidence)
            )
        }
        "Catatan" -> {
            entities["content"] = text
            return RuleConfidenceResult(
                intent = "ADD_NOTE",
                entities = entities,
                confidence = if (clean.isNotBlank()) 1.0f else 0.0f
            )
        }
    }
    
    return RuleConfidenceResult("UNKNOWN", emptyMap(), 0.0f)
}

fun isUnderstandableByRuleEngine(
    text: String,
    activeRole: String,
    categoriesList: List<Category>,
    hasActiveSession: Boolean
): RuleConfidenceResult {
    return evaluateRuleConfidence(text, activeRole, categoriesList, hasActiveSession)
}

fun resolveMention(
    text: String,
    keuanganCat: String,
    todoCat: String,
    eventCat: String,
    catatanCat: String
): String? {
    val clean = text.lowercase(Locale.ROOT)
    
    val kCat = keuanganCat.lowercase(Locale.ROOT)
    val tCat = todoCat.lowercase(Locale.ROOT)
    val eCat = eventCat.lowercase(Locale.ROOT)
    val cCat = catatanCat.lowercase(Locale.ROOT)
    
    if (clean.contains("@$kCat")) return "Keuangan"
    if (clean.contains("@$tCat")) return "To-do"
    if (clean.contains("@$eCat")) return "Event"
    if (clean.contains("@$cCat")) return "Catatan"
    
    if (clean.contains("@keuangan") || clean.contains("@finance")) return "Keuangan"
    if (clean.contains("@todo") || clean.contains("@to-do")) return "To-do"
    if (clean.contains("@event")) return "Event"
    if (clean.contains("@catatan") || clean.contains("@notes")) return "Catatan"
    
    return null
}

fun removeMention(
    text: String,
    keuanganCat: String,
    todoCat: String,
    eventCat: String,
    catatanCat: String
): String {
    val kCat = keuanganCat.lowercase(Locale.ROOT)
    val tCat = todoCat.lowercase(Locale.ROOT)
    val eCat = eventCat.lowercase(Locale.ROOT)
    val cCat = catatanCat.lowercase(Locale.ROOT)
    
    val patterns = listOf(
        "@$kCat", "@$tCat", "@$eCat", "@$cCat",
        "@keuangan", "@finance",
        "@todo", "@to-do",
        "@event",
        "@catatan", "@notes"
    )
    
    var result = text
    for (pat in patterns) {
        val escapedPat = Regex.escape(pat)
        val regex = Regex("(?i)$escapedPat\\s*|\\s*(?i)$escapedPat")
        result = regex.replace(result, "")
    }
    return result.trim()
}

enum class TxType { INCOME, EXPENSE }

data class TxDraft(
    var type: TxType? = null,
    var description: String? = null,
    var category: String? = null,
    var qty: Int? = null,
    var qtyOmitted: Boolean = false,
    var amount: Long? = null,
    var amountIsTotal: Boolean? = null,
    var wallet: String? = null,
    var date: Long? = null,
    var lowBalanceConfirmed: Boolean = false,
) {
    val unitPrice: Long? get() {
        val safeAmount = amount ?: return null
        val safeQty = qty ?: return null
        return if (amountIsTotal == true) safeAmount / safeQty.coerceAtLeast(1) else safeAmount
    }
    val total: Long? get() {
        val safeAmount = amount ?: return null
        if (qtyOmitted) return safeAmount
        val safeQty = qty ?: return safeAmount
        return if (amountIsTotal == true) safeAmount else safeAmount * safeQty
    }
}

sealed interface Decision {
    object Finalize : Decision
    data class Ask(
        val slot: Slot,
        val text: String,
        val options: List<Option> = emptyList(),
        val mode: InputMode = InputMode.TEXT
    ) : Decision
}

enum class RefIntent { EDIT, DELETE, ADD, UNKNOWN }

val quizCatalog: Map<String, Map<String, QuizQuestion>> = mapOf(
    "FINANCE" to mapOf(
        "financeDescription" to QuizQuestion("financeDescription", "Ini transaksi untuk apa?", emptyList()),
        "financeAmount"      to QuizQuestion("financeAmount", "Berapa nominal transaksinya?", emptyList()),
        "financeCategory"    to QuizQuestion("financeCategory", "Masuk kategori apa?", listOf("Makanan", "Transport", "Belanja", "Hiburan", "Tagihan")),
    ),
    "TODO" to mapOf(
        "todoTitle"   to QuizQuestion("todoTitle", "Tugasnya apa?", emptyList()),
        "todoDueDate" to QuizQuestion("todoDueDate", "Deadline-nya kapan?", listOf("Hari ini", "Besok", "Lusa", "Tidak ada")),
    ),
    "EVENT" to mapOf(
        "eventTitle" to QuizQuestion("eventTitle", "Nama acaranya apa?", emptyList()),
        "eventDate"  to QuizQuestion("eventDate", "Acaranya tanggal berapa?", listOf("Hari ini", "Besok", "Lusa")),
        "eventTime"  to QuizQuestion("eventTime", "Ada jam mulainya?", listOf("Pagi (09:00)", "Siang (13:00)", "Sore (16:00)", "Seharian")),
    ),
    "NOTES" to mapOf(
        "notesBody"  to QuizQuestion("notesBody", "Isi catatannya apa?", emptyList()),
    ),
)

fun buildQuiz(role: String, emptySlots: List<String>): List<QuizQuestion> {
    val catalogRole = when (role) {
        "Keuangan" -> "FINANCE"
        "To-do" -> "TODO"
        "Event" -> "EVENT"
        "Catatan" -> "NOTES"
        else -> role
    }
    return emptySlots.mapNotNull { slot -> quizCatalog[catalogRole]?.get(slot) }
}

fun getEmptySlots(session: RuleEngineSession): List<String> {
    val list = mutableListOf<String>()
    when (session.targetRole) {
        "Keuangan" -> {
            if (session.financeDescription.isNullOrBlank()) {
                list.add("financeDescription")
            }
            if (session.financeTotalAmount == null || session.financeTotalAmount!! <= 0) {
                list.add("financeAmount")
            }
            if (session.financeType != "income" && session.financeCategory.isNullOrBlank()) {
                list.add("financeCategory")
            }
        }
        "To-do" -> {
            if (session.todoTitle.isNullOrBlank()) {
                list.add("todoTitle")
            }
            if ((session.todoTemporalVague || session.todoNeedsDeadlineClarification) && session.todoDueDate.isNullOrBlank()) {
                list.add("todoDueDate")
            }
        }
        "Event" -> {
            if (session.eventTitle.isNullOrBlank()) {
                list.add("eventTitle")
            }
            if (session.eventDate.isNullOrBlank()) {
                list.add("eventDate")
            }
            if (session.eventTimeInvalid || (session.eventStartTime.isNullOrBlank() && !session.eventAllDay)) {
                list.add("eventTime")
            }
        }
        "Catatan" -> {
            if (session.notesBody.isNullOrBlank()) {
                list.add("notesBody")
            }
        }
    }
    return list
}

fun hasIntentMatch(cleanQuery: String, keywords: Set<String>): Boolean {
    val tokens = cleanQuery.split(Regex("\\s+|\\p{Punct}")).toSet()
    return keywords.any { kw ->
        if (kw.contains(" ")) {
            cleanQuery.contains(kw)
        } else {
            tokens.contains(kw)
        }
    }
}

fun isGreeting(cleanQuery: String): Boolean {
    if (hasIntentMatch(cleanQuery, GREET)) return true
    val tokens = cleanQuery.split(Regex("\\s+|\\p{Punct}")).filter { it.isNotBlank() }
    if (tokens.size <= 2) {
        val greetSingle = setOf("pagi", "siang", "sore", "malam")
        val hasSingleGreet = tokens.any { greetSingle.contains(it) }
        val hasTimeContext = tokens.any { it.toIntOrNull() != null || it == "jam" || it == "pukul" || it == "pkl" }
        if (hasSingleGreet && !hasTimeContext) {
            return true
        }
    }
    return false
}

fun getEmptyFieldAndQuestion(session: RuleEngineSession): Pair<String, String>? {
    when (session.targetRole) {
        "Keuangan" -> {
            if (session.financeDescription.isNullOrBlank()) {
                return "financeDescription" to "Ini transaksi untuk apa?"
            }
            if (session.financeTotalAmount == null || session.financeTotalAmount!! <= 0) {
                return "financeAmount" to "Berapa nominal transaksinya?"
            }
            if (session.financeType != "income" && session.financeCategory.isNullOrBlank()) {
                return "financeCategory" to "Masuk kategori apa? (mis. Makanan, Transport)"
            }
        }
        "To-do" -> {
            if (session.todoTitle.isNullOrBlank()) {
                return "todoTitle" to "Tugasnya apa?"
            }
            if ((session.todoTemporalVague || session.todoNeedsDeadlineClarification) && session.todoDueDate.isNullOrBlank()) {
                return "todoDueDate" to "Deadline-nya kapan?"
            }
        }
        "Event" -> {
            if (session.eventTitle.isNullOrBlank()) {
                return "eventTitle" to "Nama acaranya apa?"
            }
            if (session.eventDate.isNullOrBlank()) {
                return "eventDate" to "Acaranya tanggal berapa?"
            }
            if (session.eventTimeInvalid || (session.eventStartTime.isNullOrBlank() && !session.eventAllDay)) {
                return "eventTime" to "Ada jam mulainya? (sebutkan jamnya, atau ketik 'seharian' untuk acara all-day)"
            }
        }
        "Catatan" -> {
            if (session.notesBody.isNullOrBlank()) {
                return "notesBody" to "Isi catatannya apa?"
            }
        }
    }
    return null
}

fun fillSessionField(session: RuleEngineSession, field: String, rawInput: String, categoriesList: List<Category>) {
    val clean = rawInput.trim()
    val lower = clean.lowercase(Locale.ROOT)
    
    when (field) {
        "financeDescription" -> {
            if (clean.isNotEmpty()) {
                session.financeDescription = clean
            }
        }
        "financeAmount", "financeUnitPrice" -> {
            val amount = parseNumberOrMoney(rawInput)
            if (amount != null && amount > 0) {
                session.financeUnitPrice = amount
                session.financeTotalAmount = amount
            }
        }
        "financeCategory" -> {
            if (clean.isNotEmpty()) {
                val matched = categoriesList.firstOrNull { it.name.equals(clean, ignoreCase = true) }
                session.financeCategory = matched?.name ?: clean.replaceFirstChar { it.uppercase() }
            }
        }
        "todoTitle" -> {
            if (clean.isNotEmpty()) {
                session.todoTitle = clean
            }
        }
        "todoDueDate" -> {
            if (lower == "tidak ada" || lower == "skip" || lower == "tidak") {
                session.todoDueDate = "Tidak ada"
                session.todoDueTime = null
            } else {
                parseIndonesianDateOrNull(rawInput)?.let {
                    session.todoDueDate = it
                    session.todoDueTime = parseIndonesianTime(rawInput).first
                }
            }
        }
        "eventTitle" -> {
            if (clean.isNotEmpty()) {
                session.eventTitle = clean
            }
        }
        "eventDate" -> {
            parseIndonesianDateOrNull(rawInput)?.let { session.eventDate = it }
        }
        "eventTime" -> {
            if (lower == "seharian" || lower == "tidak ada" || lower == "tidak" || lower == "skip") {
                session.eventStartTime = null
                session.eventEndTime = null
                session.eventAllDay = true
                session.eventTimeInvalid = false
            } else {
                val (start, end) = parseIndonesianTime(rawInput)
                if (start != null) {
                    session.eventStartTime = start
                    session.eventEndTime = end
                    session.eventAllDay = false
                    session.eventTimeInvalid = false
                }
            }
        }
        "notesBody" -> {
            if (clean.isNotEmpty()) {
                session.notesBody = clean
                val lines = clean.split("\n")
                session.notesTitle = lines.firstOrNull()?.trim() ?: "Catatan"
                session.notesTags = parseTags(clean)
            }
        }
    }
}

/**
 * Parses a clarification as a complete domain patch. This prevents answers such as
 * "besok jam 10 di Senayan" from being stuffed into only the first empty slot.
 */
fun mergeSessionAnswer(session: RuleEngineSession, rawInput: String, categoriesList: List<Category>) {
    when (session.targetRole) {
        "Keuangan" -> {
            val patch = parseFinance(rawInput, categoriesList, null)
            if (session.financeDescription.isNullOrBlank() && !patch.financeDescription.isNullOrBlank() && patch.financeDescription != "Transaksi")
                session.financeDescription = patch.financeDescription
            if (session.financeTotalAmount == null && patch.financeTotalAmount != null) {
                session.financeTotalAmount = patch.financeTotalAmount
                session.financeUnitPrice = patch.financeUnitPrice
                session.financeQty = patch.financeQty
                session.financeIsUnitPriceMode = patch.financeIsUnitPriceMode
            }
            if (session.financeCategory.isNullOrBlank() && !patch.financeCategory.isNullOrBlank())
                session.financeCategory = patch.financeCategory
        }
        "To-do" -> {
            val patch = parseTodo(rawInput)
            if (session.todoTitle.isNullOrBlank() && !patch.todoTitle.isNullOrBlank()) session.todoTitle = patch.todoTitle
            if (session.todoDueDate.isNullOrBlank() && !patch.todoDueDate.isNullOrBlank()) session.todoDueDate = patch.todoDueDate
            if (session.todoDueTime.isNullOrBlank() && !patch.todoDueTime.isNullOrBlank()) session.todoDueTime = patch.todoDueTime
            session.todoTemporalVague = patch.todoTemporalVague && session.todoDueDate.isNullOrBlank()
            session.todoNeedsDeadlineClarification = patch.todoNeedsDeadlineClarification && session.todoDueDate.isNullOrBlank()
        }
        "Event" -> {
            val patch = parseEvent(rawInput)
            if (session.eventTitle.isNullOrBlank() && !patch.eventTitle.isNullOrBlank()) session.eventTitle = patch.eventTitle
            if (session.eventDate.isNullOrBlank() && !patch.eventDate.isNullOrBlank()) session.eventDate = patch.eventDate
            if (session.eventStartTime.isNullOrBlank() && !patch.eventStartTime.isNullOrBlank()) {
                session.eventStartTime = patch.eventStartTime
                session.eventEndTime = patch.eventEndTime
                session.eventAllDay = false
                session.eventTimeInvalid = false
            }
            if (!session.eventAllDay && patch.eventAllDay) {
                session.eventAllDay = true
                session.eventTimeInvalid = false
            }
            if (session.eventLocation.isNullOrBlank() && !patch.eventLocation.isNullOrBlank()) session.eventLocation = patch.eventLocation
        }
        "Catatan" -> {
            val patch = parseNotes(rawInput)
            if (session.notesTitle.isNullOrBlank() && !patch.notesTitle.isNullOrBlank()) session.notesTitle = patch.notesTitle
            if (session.notesBody.isNullOrBlank() && !patch.notesBody.isNullOrBlank()) session.notesBody = patch.notesBody
            if (patch.notesTags.isNotEmpty()) session.notesTags = (session.notesTags + patch.notesTags).distinct()
        }
    }
}

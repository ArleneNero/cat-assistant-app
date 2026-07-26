package com.example.parser

import com.example.data.local.Category
import com.example.data.local.Wallet
import com.example.ui.chat.RuleEngineSession
import java.util.Locale

data class WalletResolution(
    val walletId: Int? = null,
    val explicit: Boolean = false,
    val ambiguous: Boolean = false,
    val candidates: List<Wallet> = emptyList()
)

fun resolveFinanceWallet(
    text: String,
    wallets: List<Wallet>,
    selectedWalletId: Int?
): WalletResolution {
    fun normalized(value: String) = value.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
    val normalizedInput = normalized(text)
    val exact = wallets.filter { normalizedInput.contains(normalized(it.name)) }
    if (exact.size == 1) return WalletResolution(exact.single().id, explicit = true)
    if (exact.size > 1) return WalletResolution(ambiguous = true, candidates = exact)

    val aliases = mapOf(
        "uangtunai" to listOf("cash", "tunai"),
        "gopay" to listOf("gopay", "gopaywallet"),
        "ovo" to listOf("ovo"),
        "dana" to listOf("dana"),
        "shopeepay" to listOf("shopeepay", "spay")
    )
    val aliasMatches = wallets.filter { wallet ->
        val walletKey = normalized(wallet.name)
        aliases.any { (canonical, values) ->
            (walletKey.contains(canonical) || canonical.contains(walletKey)) && values.any(normalizedInput::contains)
        }
    }
    if (aliasMatches.size == 1) return WalletResolution(aliasMatches.single().id, explicit = true)
    if (aliasMatches.size > 1) return WalletResolution(ambiguous = true, candidates = aliasMatches)

    if (text.lowercase(Locale.ROOT).contains("wallet ini") || text.lowercase(Locale.ROOT).contains("dompet ini")) {
        return WalletResolution(selectedWalletId)
    }
    selectedWalletId?.let { return WalletResolution(it) }
    if (wallets.size == 1) return WalletResolution(wallets.single().id)
    return WalletResolution(ambiguous = wallets.size > 1, candidates = wallets)
}

// ─────────────────────────────────────────────────────────────────────────────
// Utility: clean and parse a raw number string (handles thousand separators)
// ─────────────────────────────────────────────────────────────────────────────
fun cleanAndParseNumber(numStr: String): Double? {
    var s = numStr.trim()
    when {
        s.contains(".") && !s.contains(",") -> {
            val parts = s.split(".")
            if (parts.size > 1 && parts.drop(1).all { it.length == 3 }) s = s.replace(".", "")
        }
        s.contains(",") && !s.contains(".") -> {
            val parts = s.split(",")
            s = if (parts.size > 1 && parts.drop(1).all { it.length == 3 }) s.replace(",", "")
                else s.replace(",", ".")
        }
        s.contains(".") && s.contains(",") -> {
            s = if (s.indexOf(".") < s.indexOf(",")) s.replace(",", "")
                else s.replace(".", "").replace(",", ".")
        }
    }
    return s.toDoubleOrNull()
}

fun parseRawMoney(valStr: String, unitStr: String): Long {
    val num = cleanAndParseNumber(valStr.trim()) ?: 0.0
    val mult = when (unitStr.lowercase(Locale.ROOT)) {
        "rb", "ribu", "k" -> 1_000.0
        "jt", "juta"      -> 1_000_000.0
        else               -> 1.0
    }
    return (num * mult).toLong()
}

// ─────────────────────────────────────────────────────────────────────────────
//  FINANCE RULE ENGINE
//
//  Mode A — UNIT PRICE (total = qty × unitPrice) — hanya jika:
//    • "pizza 2 x 15rb"   → operator perkalian
//    • "pizza 2 harga 15rb" / "per 15rb" / "masing-masing 15rb" / "@15rb"
//
//  Mode B — TOTAL (DEFAULT):
//    "pizza 2 100rb" → total = 100rb  (qty=2 hanya info, TIDAK dikali)
//    "ayam 3 porsi 45rb" → total = 45rb
//    "es teh 15rb" → total = 15rb
//
//  NOTE: "35.000" (dot-thousand tanpa unit) juga dideteksi sebagai 35000.
// ─────────────────────────────────────────────────────────────────────────────

private val MULT_REGEX = Regex(
    """(\d+)\s*(?:porsi|pcs|buah|biji|butir|bungkus|gelas|cup|kg|gram)?\s*[x*×]\s*(?:rp\.?\s*)?(\d+(?:[.,]\d+)*)\s*(jt|juta|rb|ribu|k)?""",
    RegexOption.IGNORE_CASE
)

private val UNIT_PRICE_KW = Regex(
    """(?:harga|per|masing-masing|masing|@)\s*(?:rp\.?\s*)?(\d+(?:[.,]\d+)*)\s*(jt|juta|rb|ribu|k)?""",
    RegexOption.IGNORE_CASE
)

private val MONEY_REGEX = Regex(
    """(?:rp\.?\s*)?(\d+(?:[.,]\d+)*)\s*(jt|juta|rb|ribu|k)\b""",
    RegexOption.IGNORE_CASE
)

// Dot-thousand separator tanpa unit: "35.000", "1.500.000"
private val DOT_THOUSAND_REGEX = Regex("""\b(\d{1,3}(?:\.\d{3})+)(?![.,\d])""")

private val QTY_SUFFIX_REGEX = Regex(
    """(\d+)\s*(porsi|pcs|buah|biji|butir|bungkus|gelas|cup|kg|gram)\b""",
    RegexOption.IGNORE_CASE
)

private val SMALL_QTY_REGEX = Regex("""\b(\d{1,3})\b""")

data class FinanceParsed(
    val qty: Int,
    val totalAmount: Long,         // selalu total Rupiah
    val isUnitPriceMode: Boolean
)

fun parseFinanceAmounts(text: String): FinanceParsed {
    val slangAmount = when {
        Regex("(?i)\\bgoceng\\b").containsMatchIn(text) -> 5_000L
        Regex("(?i)\\bceban\\b").containsMatchIn(text) -> 10_000L
        Regex("(?i)\\bgopek\\b").containsMatchIn(text) -> 500L
        else -> null
    }
    if (slangAmount != null) {
        return FinanceParsed(qty = 1, totalAmount = slangAmount, isUnitPriceMode = false)
    }
    // Step 1: Explicit multiplication "2 x 15rb"
    val multMatch = MULT_REGEX.find(text)
    if (multMatch != null) {
        val qty       = multMatch.groupValues[1].toIntOrNull() ?: 1
        val unitPrice = parseRawMoney(multMatch.groupValues[2], multMatch.groupValues[3])
        return FinanceParsed(qty, unitPrice * qty, isUnitPriceMode = true)
    }

    // Step 2: Keyword unit-price "harga X" / "per X" / "@X"
    val kwMatch = UNIT_PRICE_KW.find(text)
    if (kwMatch != null) {
        // PERUBAHAN: Hanya anggap ini sebagai Unit Price Mode jika ada tanda x atau kata porsi/pcs dll
        val isExplicitMult = text.contains(Regex("[x*×]|porsi|pcs|buah|biji|butir|bungkus|gelas|cup|kg|gram", RegexOption.IGNORE_CASE))
        if (isExplicitMult) {
            val unitPrice = parseRawMoney(kwMatch.groupValues[1], kwMatch.groupValues[2])
            val before    = text.substring(0, kwMatch.range.first)
            val qty = QTY_SUFFIX_REGEX.find(before)?.groupValues?.get(1)?.toIntOrNull()
                ?: SMALL_QTY_REGEX.findAll(before).lastOrNull()?.groupValues?.get(1)?.toIntOrNull()
                ?: 1
            return FinanceParsed(qty, unitPrice * qty, isUnitPriceMode = true)
        }
    }

    // Step 3: DEFAULT — amount IS the total
    val explicitQty = QTY_SUFFIX_REGEX.find(text)?.groupValues?.get(1)?.toIntOrNull()

    val totalAmount: Long = when {
        MONEY_REGEX.containsMatchIn(text) -> {
            MONEY_REGEX.find(text)?.let { m ->
                parseRawMoney(m.groupValues[1], m.groupValues[2])
            } ?: 0L
        }
        DOT_THOUSAND_REGEX.containsMatchIn(text) -> {
            DOT_THOUSAND_REGEX.find(text)?.groupValues?.getOrNull(1)
                ?.replace(".", "")?.toLongOrNull() ?: 0L
        }
        else -> {
            // bare large number ≥ 1000
            Regex("(?<!\\d)\\b(\\d{4,})\\b(?!\\d)").findAll(text)
                .mapNotNull { it.groupValues[1].toLongOrNull() }.maxOrNull() ?: 0L
        }
    }

    val moneyMatch = MONEY_REGEX.find(text) ?: DOT_THOUSAND_REGEX.find(text)
    val qty: Int = explicitQty ?: run {
        if (moneyMatch != null) {
            val before = text.substring(0, moneyMatch.range.first)
            SMALL_QTY_REGEX.findAll(before)
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .filter { it in 1..999 }
                .lastOrNull() ?: 1
        } else 1
    }

    return FinanceParsed(qty, totalAmount, isUnitPriceMode = false)
}

fun parseFinance(
    text: String,
    categoriesList: List<Category>,
    selectedType: String? = null
): RuleEngineSession {
    val clean = text.lowercase(Locale.ROOT)

    val explicitIncome = listOf("gaji", "gajian", "masuk", "terima", "pemasukan", "income",
        "dapat", "bonus", "cashback", "untung", "ditransfer", "di transfer").any { clean.contains(it) }
    val explicitExpense = listOf("beli", "bayar", "belanja", "jajan", "pengeluaran", "expense", "keluar")
        .any { clean.contains(it) }
    // Explicit wording always wins. The toolbar selection is only a fallback.
    val isIncome = when {
        explicitIncome -> true
        explicitExpense -> false
        selectedType != null -> selectedType == "Pemasukan"
        else -> false
    }
    val type = if (isIncome) "income" else "expense"

    val parsed = parseFinanceAmounts(text)

    // Synonym map moved to FuzzyCategoryMapper
    var category: String? = FuzzyCategoryMapper.mapToCategoryName(text, categoriesList.map { it.name })
    if (category == null) {
        category = Regex("(?:kategori|tag)\\s+([a-zA-Z0-9]+)")
            .find(clean)?.groupValues?.get(1)?.replaceFirstChar { it.uppercase() }
    }

    val desc = extractDescription(text, categoriesList, emptyList())
    val date = parseIndonesianDate(text)

    return RuleEngineSession(
        targetRole             = "Keuangan",
        financeDescription     = desc,
        // financeUnitPrice tetap diisi unit price untuk kompatibilitas schema
        financeUnitPrice       = parsed.totalAmount.takeIf { it > 0 }?.let {
            if (parsed.qty > 0) it / parsed.qty else it
        },
        financeCategory        = category,
        financeQty             = parsed.qty,
        financeType            = type,
        financeDate            = date,
        // BARU: simpan total langsung supaya ViewModel tidak kali ulang
        financeTotalAmount     = parsed.totalAmount.takeIf { it > 0 },
        financeIsUnitPriceMode = parsed.isUnitPriceMode
    )
}

fun extractDescription(text: String, categoriesList: List<Category>, extraIgnored: List<String>): String {
    var clean = text
    clean = clean.replace(Regex("@\\w+"), "").trim()
    clean = clean.replace(Regex("(?i)\\bformat\\??\\b"), "").trim()
    clean = clean.replace(Regex("(?i)(?:rp\\.?\\s*)?\\d+(?:[.,]\\d+)*\\s*(jt|juta|rb|ribu|k)\\b"), "").trim()
    clean = clean.replace(Regex("(?i)\\b(goceng|ceban|gopek)\\b"), "").trim()
    clean = clean.replace(Regex("(?<!\\d)\\d{5,}(?!\\d)"), "").trim()
    clean = clean.replace(Regex("(?i)\\d+\\s*(porsi|pcs|buah|biji|butir|bungkus|gelas|cup|kg|gram)\\b"), "").trim()
    clean = clean.replace(Regex("(?i)\\d+\\s*[x*×]\\s*"), "").trim()
    clean = clean.replace(Regex("(?<![\\w])\\d{1,4}(?![\\w])"), "").trim()
    for (cat in categoriesList)
        clean = clean.replace(Regex("(?i)\\b${Regex.escape(cat.name)}\\b"), "").trim()
    for (ign in extraIgnored)
        clean = clean.replace(Regex("(?i)\\b${Regex.escape(ign)}\\b"), "").trim()
    val aux = listOf("beli","bayar","keluar","belanja","jajan","gaji","gajian",
        "harganya","harga","seharga","untuk","buat","pembayaran","pemasukan",
        "pengeluaran","senilai","total","per","masing-masing","masing","ditransfer","di transfer","transfer")
    for (a in aux)
        clean = clean.replace(Regex("(?i)\\b${Regex.escape(a)}\\b"), "").trim()
    clean = clean.replace(Regex("\\s+"), " ").trim()
    if (clean.isEmpty()) {
        val lowerText = text.lowercase(Locale.ROOT)
        if (lowerText.contains("gaji") || lowerText.contains("gajian")) return "Gaji"
        if (lowerText.contains("bonus")) return "Bonus"
        if (lowerText.contains("cashback")) return "Cashback"
        if (lowerText.contains("pemasukan")) return "Pemasukan"
        val noMoney = text.replace(MONEY_REGEX, "").replace(DOT_THOUSAND_REGEX, "").trim()
        if (noMoney.isNotBlank()) return noMoney.replaceFirstChar { it.uppercase() }
        return "Transaksi"
    }
    return clean.replaceFirstChar { it.uppercase() }
}

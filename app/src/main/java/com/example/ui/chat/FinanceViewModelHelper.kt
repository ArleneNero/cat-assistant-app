package com.example.ui.chat

import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.parser.*
import com.example.data.repository.FinanceQuery
import com.example.services.FinanceQueryService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun ChatViewModel.nextMissingSlot(d: TxDraft, state: ChatUiState.Success): Slot? {
    val categoryWords = state.categories.map { it.name.lowercase(Locale.ROOT) }.toSet()
    val descLower = d.description?.trim()?.lowercase(Locale.ROOT) ?: ""
    val isDescInvalid = descLower.isEmpty() ||
            categoryWords.contains(descLower) ||
            PLACEHOLDER_WORDS.contains(descLower)

    val walletName = d.wallet ?: state.selectedWallet?.name ?: "Cash"
    val wallet = state.wallets.firstOrNull { it.name.equals(walletName, ignoreCase = true) }
    val balance = wallet?.balance ?: 0L
    val totalCost = d.total ?: 0L

    return when {
        d.type == null -> Slot.TYPE
        isDescInvalid -> Slot.DESCRIPTION
        d.type == TxType.EXPENSE && d.category.isNullOrBlank() -> Slot.CATEGORY
        d.qty == null && !d.qtyOmitted -> Slot.QTY
        d.amount == null -> Slot.PRICE
        (d.qty ?: 0) > 1 && d.amountIsTotal == null -> Slot.PRICE_KIND
        d.type == TxType.EXPENSE && !d.lowBalanceConfirmed && balance < totalCost -> Slot.WALLET
        else -> null
    }
}

fun ChatViewModel.decide(d: TxDraft, state: ChatUiState.Success): Decision {
    val nextSlot = nextMissingSlot(d, state) ?: return Decision.Finalize

    return when (nextSlot) {
        Slot.TYPE -> Decision.Ask(
            slot = Slot.TYPE,
            text = "Ini pemasukan atau pengeluaran meow?",
            options = listOf(Option("Pemasukan", "INCOME"), Option("Pengeluaran", "EXPENSE")),
            mode = InputMode.QUIZ
        )
        Slot.DESCRIPTION -> {
            val qText = if (d.type == TxType.EXPENSE) "Kamu beli apa meow? Tulis keterangannya ya." else "Terima uang dari mana meow? Tulis keterangannya ya."
            Decision.Ask(
                slot = Slot.DESCRIPTION,
                text = qText,
                mode = InputMode.TEXT
            )
        }
        Slot.CATEGORY -> {
            val autoInferred = autoInferCategory(d.description ?: "", state.categories)
            if (autoInferred != null) {
                d.category = autoInferred
                decide(d, state)
            } else {
                val options = state.categories.map { Option(it.name, it.name) } + Option("Lainnya...", "OTHER")
                Decision.Ask(
                    slot = Slot.CATEGORY,
                    text = "Kategori transaksi ini apa meow?",
                    options = options,
                    mode = InputMode.QUIZ_OR_TEXT
                )
            }
        }
        Slot.QTY -> {
            Decision.Ask(
                slot = Slot.QTY,
                text = "Berapa qty meow?",
                options = listOf(
                    Option("1", "1"),
                    Option("2", "2"),
                    Option("3", "3"),
                    Option("- (Tidak ada)", "-"),
                    Option("Ketik...", "__TYPE__")
                ),
                mode = InputMode.QUIZ_OR_TEXT
            )
        }
        Slot.PRICE -> {
            Decision.Ask(
                slot = Slot.PRICE,
                text = "Harganya berapa meow?",
                mode = InputMode.TEXT
            )
        }
        Slot.PRICE_KIND -> {
            Decision.Ask(
                slot = Slot.PRICE_KIND,
                text = "${formatMoney(d.amount ?: 0L)} itu harga satuan atau total meow?",
                options = listOf(Option("Satuan", "UNIT"), Option("Total", "TOTAL")),
                mode = InputMode.QUIZ
            )
        }
        Slot.WALLET -> {
            val walletName = d.wallet ?: state.selectedWallet?.name ?: "Cash"
            val wallet = state.wallets.firstOrNull { it.name.equals(walletName, ignoreCase = true) }
            val balance = wallet?.balance ?: 0.0
            Decision.Ask(
                slot = Slot.WALLET,
                text = "Saldo $walletName tidak cukup (sisa ${formatMoney(balance.toLong())}). Tambah saldo atau pilih wallet lain sebelum mencatat pengeluaran meow.",
                options = listOf(Option("Batalkan transaksi", "NO")),
                mode = InputMode.QUIZ
            )
        }
        else -> Decision.Finalize
    }
}

fun ChatViewModel.autoInferCategory(desc: String, categories: List<Category>): String? {
    val clean = desc.lowercase(Locale.ROOT)
    categories.forEach { cat ->
        val catName = cat.name.lowercase(Locale.ROOT)
        if (clean == catName || clean.contains(catName) || catName.contains(clean)) {
            return cat.name
        }
    }
    if (clean.contains("ayam") || clean.contains("makan") || clean.contains("goreng") || clean.contains("kopi") || clean.contains("minum") || clean.contains("nasi") || clean.contains("catfood") || clean.contains("biskuit")) {
        return "Makanan"
    }
    if (clean.contains("bensin") || clean.contains("ojek") || clean.contains("mobil") || clean.contains("motor") || clean.contains("transport") || clean.contains("gojek") || clean.contains("grab")) {
        return "Transport"
    }
    if (clean.contains("baju") || clean.contains("celana") || clean.contains("sepatu") || clean.contains("jaket") || clean.contains("belanja") || clean.contains("shopee") || clean.contains("tokopedia")) {
        return "Belanja"
    }
    if (clean.contains("game") || clean.contains("nonton") || clean.contains("bioskop") || clean.contains("hiburan") || clean.contains("netflix") || clean.contains("spotify")) {
        return "Hiburan"
    }
    if (clean.contains("listrik") || clean.contains("air") || clean.contains("internet") || clean.contains("tagihan") || clean.contains("cicilan") || clean.contains("wifi")) {
        return "Tagihan"
    }
    return null
}

fun ChatViewModel.parseToDraft(seg: ParseResult, inferredType: TxType, originalText: String, state: ChatUiState.Success): TxDraft {
    val rawDesc = seg.description.trim()
    val categoryWords = state.categories.map { it.name.lowercase(Locale.ROOT) }.toSet()
    
    val cleanDesc = if (rawDesc.lowercase(Locale.ROOT) in categoryWords || 
                        rawDesc.lowercase(Locale.ROOT) in PLACEHOLDER_WORDS || 
                        rawDesc.isEmpty()) {
        null
    } else {
        rawDesc
    }

    val amount = if (seg.amount > 0) seg.amount else null
    val qty = if (seg.qty > 1) seg.qty else null

    var amountIsTotal: Boolean? = null
    val cleanText = originalText.lowercase(Locale.ROOT)
    if (cleanText.contains("total") || cleanText.contains("semua") || cleanText.contains("seluruh")) {
        amountIsTotal = true
    } else if (cleanText.contains("per") || cleanText.contains("satuan") || cleanText.contains("masing")) {
        amountIsTotal = false
    }

    var category: String? = null
    if (cleanDesc != null) {
        category = autoInferCategory(cleanDesc, state.categories)
    } else {
        val words = originalText.lowercase(Locale.ROOT).split(Regex("\\s+"))
        val matchedCat = state.categories.firstOrNull { it.name.lowercase(Locale.ROOT) in words }
        if (matchedCat != null) {
            category = matchedCat.name
        }
    }

    val resolvedWallet = resolveFinanceWallet(originalText, state.wallets, state.selectedWallet?.id)
        .walletId?.let { id -> state.wallets.firstOrNull { it.id == id }?.name }
    return TxDraft(
        type = inferredType,
        description = cleanDesc,
        category = category,
        qty = qty,
        amount = amount,
        amountIsTotal = amountIsTotal,
        wallet = resolvedWallet
    )
}

fun ChatViewModel.extractDescription(text: String, categories: List<Category>, wallets: List<Wallet>): String? {
    val categoryWords = categories.map { it.name.lowercase(Locale.ROOT) }.toSet()
    val walletWords = wallets.map { it.name.lowercase(Locale.ROOT) }.toSet()
    val tokens = text.lowercase(Locale.ROOT).split(Regex("\\s+")).filter { t ->
        t.isNotBlank() &&
        !t.matches(Regex("\\d+")) &&
        t !in MONEY_UNITS &&
        t !in categoryWords &&
        t !in PLACEHOLDER_WORDS &&
        t !in walletWords
    }
    return tokens.joinToString(" ").trim().ifBlank { null }?.replaceFirstChar { it.uppercase() }
}

fun ChatViewModel.parseQtyWord(text: String): Int? {
    val clean = text.lowercase(Locale.ROOT)
    val match = QTY_PAT.find(clean)
    return match?.groupValues?.get(1)?.toIntOrNull()
}

fun ChatViewModel.parseAmountFromText(text: String): Long? {
    val clean = text.lowercase(Locale.ROOT)
        .replace("rp", "")
        .replace(" ", "")
        .replace(",", "")
        .trim()

    val mul = when {
        clean.endsWith("jt") || clean.endsWith("juta") -> 1000000L
        clean.endsWith("rb") || clean.endsWith("ribu") -> 1000L
        clean.endsWith("k") -> 1000L
        else -> 1L
    }

    val numPart = clean.replace(Regex("[^0-9.]"), "")
    val num = numPart.toDoubleOrNull() ?: return null
    return (num * mul).toLong()
}

fun ChatViewModel.toggleAiAssistant() {
    viewModelScope.launch {
        val currentSetting = repository.getSetting() ?: AppSetting()
        val updated = currentSetting.copy(isAiAssistantEnabled = !currentSetting.isAiAssistantEnabled)
        repository.updateSetting(updated)
    }
}

fun ChatViewModel.formatMoney(amount: Long): String {
    return String.format(java.util.Locale.US, "Rp %,.0f", amount.toDouble()).replace(",", ".")
}

suspend fun ChatViewModel.handleFinanceAnalysisQuery(
    rawInput: String,
    context: RequestContext,
    state: ChatUiState.Success
): Boolean {
    val clean = rawInput.lowercase(Locale.ROOT)
    val isAnalysis = listOf(
        "analisis", "total pemasukan", "total pengeluaran", "ringkasan keuangan",
        "rekap keuangan", "berapa pemasukan", "berapa pengeluaran"
    ).any(clean::contains)
    if (!isAnalysis) return false

    fun normalized(value: String) = value.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
    val normalizedInput = normalized(rawInput)
    val explicitlyMentioned = state.wallets.filter { normalizedInput.contains(normalized(it.name)) }
    if (explicitlyMentioned.size > 1) {
            val choices = explicitlyMentioned.joinToString("\n") { "• [${it.id}] ${it.name}" }
            appendAiFlat("Pilih wallet untuk analisis:\n$choices", context.roomId, context.targetRole.toRoleString())
            return true
    }
    val queryResult = FinanceQueryService(repository).query(
        rawInput = rawInput,
        wallets = state.wallets,
        categories = state.categories,
        selectedWalletId = context.write.walletId,
        defaultWalletIds = context.query.walletIds
    )
    val walletIds = queryResult.walletIds
    val aggregate = queryResult.aggregate
    val scope = walletIds?.let { ids ->
        state.wallets.filter { it.id in ids }.joinToString { it.name }
    } ?: "semua wallet"
    appendAiFlat(
        "Ringkasan $scope:\n• Pemasukan bruto: ${formatMoney(aggregate.totalIncome)}\n• Pengeluaran: ${formatMoney(aggregate.totalExpense)}",
        context.roomId,
        context.targetRole.toRoleString()
    )
    return true
}

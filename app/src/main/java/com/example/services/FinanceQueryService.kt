package com.example.services

import com.example.data.local.Category
import com.example.data.local.FinanceAggregate
import com.example.data.local.Wallet
import com.example.data.repository.FinanceQuery
import com.example.data.repository.FinanceRepository
import com.example.parser.DateRangeResolver
import java.time.Clock
import java.util.Locale

data class FinanceQueryResult(val aggregate: FinanceAggregate, val walletIds: Set<Int>?)

class FinanceQueryService(
    private val repository: FinanceRepository,
    private val clock: Clock = Clock.system(DateRangeResolver.JAKARTA)
) {
    suspend fun query(rawInput: String, wallets: List<Wallet>, categories: List<Category>, selectedWalletId: Int?, defaultWalletIds: Set<Int>?): FinanceQueryResult {
        val clean = rawInput.lowercase(Locale.ROOT)
        fun normalized(value: String) = value.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        val normalizedInput = normalized(rawInput)
        val explicit = wallets.filter { normalizedInput.contains(normalized(it.name)) }
        val walletIds = when {
            explicit.size == 1 -> setOf(explicit.single().id)
            clean.contains("wallet ini") || clean.contains("dompet ini") -> selectedWalletId?.let(::setOf)
            else -> defaultWalletIds
        }
        val categoryIds = categories.filter { clean.contains(it.name.lowercase(Locale.ROOT)) }.map { it.id }.toSet().takeIf { it.isNotEmpty() }
        val hasDate = Regex("hari ini|kemarin|minggu ini|minggu lalu|bulan ini|\\b20\\d{2}-\\d{1,2}-\\d{1,2}\\b|\\d{1,2}\\s+[a-z]+").containsMatchIn(clean)
        val range = if (hasDate) DateRangeResolver.resolve(clean, clock) else null
        val aggregate = repository.aggregateFinance(FinanceQuery(walletIds, categoryIds, range?.startMillis, range?.endMillisExclusive))
        return FinanceQueryResult(aggregate, walletIds)
    }
}

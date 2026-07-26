package com.example.parser

import java.util.Locale

data class ParseResult(
    val description: String,
    val amount: Long,
    val qty: Int, // Default to 1, or from parsing
    val unitWord: String? = null,
    val isMultiTransaction: Boolean = false
)

object TransactionParser {

    private val UNIT_WORDS = setOf(
        "pcs", "buah", "biji", "porsi", "lembar", "botol", "kg", "gram", "gr", "liter", "lt", "bungkus", "mangkok", "piring"
    )

    fun parse(text: String): List<ParseResult> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Split on multi-transaction indicators
        val parts = trimmed.split(Regex("\\s+dan\\s+|\\s+&\\s+", RegexOption.IGNORE_CASE))
        val results = parts.map { parseSegment(it) }
        
        // Mark if it's a multi-transaction
        val isMulti = results.size > 1
        return results.map { it.copy(isMultiTransaction = isMulti) }
    }

    private fun parseSegment(segment: String): ParseResult {
        var cleanSegment = segment.trim()
        
        // 1. Check for Qty + Unit word pattern: e.g. "ayam goreng 2 pcs 15rb"
        var foundQty = 1
        var foundUnit: String? = null
        
        // We look for: [number] [unit_word]
        val unitPattern = Regex("(\\d+)\\s*([a-zA-Z]+)", RegexOption.IGNORE_CASE)
        val matchResults = unitPattern.findAll(cleanSegment).toList()
        for (match in matchResults) {
            val numStr = match.groupValues[1]
            val word = match.groupValues[2].lowercase(Locale.ROOT)
            if (UNIT_WORDS.contains(word)) {
                foundQty = numStr.toIntOrNull() ?: 1
                foundUnit = word
                // Remove the "2 pcs" or "2pcs" part from the segment for further parsing
                cleanSegment = cleanSegment.replace(match.value, "").trim()
                break
            }
        }

        // 2. Extract numbers / nominals
        // Let's find all nominal structures. We match numbers optionally followed by thousand suffixes.
        // Suffixes: k, rb, ribu, jt, juta.
        // We support numbers like: "30", "1.5", "1,5", "150000"
        val suffixRegex = Regex("(\\d+[,.]?\\d*)\\s*(k|rb|ribu|jt|juta)?", RegexOption.IGNORE_CASE)
        val matches = suffixRegex.findAll(cleanSegment).toList()

        var parsedNominal: Long? = null
        var isQtyFoundBySpacePattern = false

        if (matches.isNotEmpty()) {
            // Check if there's a space-separated pattern like "2 15 ribu" or "2 15000" where no unit word was matched
            if (matches.size >= 2 && foundUnit == null) {
                val firstMatchValue = matches[0].value
                val firstNumVal = matches[0].groupValues[1].toDoubleOrNull()
                val firstSuffix = matches[0].groupValues[2]

                // If the first matches looks like a simple integer (no suffix) and second match has a nominal suffix or is a standard big number,
                // treat first as Qty and second as Nominal.
                if (firstSuffix.isEmpty() && firstNumVal != null && firstNumVal < 100) {
                    foundQty = firstNumVal.toInt()
                    isQtyFoundBySpacePattern = true
                    // Parse the second match as nominal
                    parsedNominal = parseNominalValue(matches[1].groupValues[1], matches[1].groupValues[2])
                    
                    // Remove both numbers from string for description
                    cleanSegment = cleanSegment.replace(matches[0].value, "")
                    cleanSegment = cleanSegment.replace(matches[1].value, "")
                }
            }

            if (parsedNominal == null) {
                // If we didn't use the multi-match space pattern, find the most plausible nominal match
                // We'll scan from right to left (usually nominal is at the end of the sentence)
                for (match in matches.reversed()) {
                    val numPart = match.groupValues[1]
                    val suffixPart = match.groupValues[2]
                    val value = parseNominalValue(numPart, suffixPart)
                    if (value > 0) {
                        parsedNominal = value
                        cleanSegment = cleanSegment.replace(match.value, "")
                        break
                    }
                }
            }
        }

        // Fallback to 0 if no nominal was parsed
        val nominal = parsedNominal ?: 0L

        // Description is whatever is left, cleaned up
        var description = cleanSegment
            .replace(Regex("\\s+"), " ")
            .trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

        if (description.isEmpty()) {
            description = "Transaksi"
        }

        return ParseResult(
            description = description,
            amount = nominal,
            qty = foundQty,
            unitWord = foundUnit
        )
    }

    private fun parseNominalValue(numStr: String, suffix: String): Long {
        val normalizedNumStr = numStr.replace(",", ".")
        val num = normalizedNumStr.toDoubleOrNull() ?: return 0L
        
        return when (suffix.lowercase(Locale.ROOT)) {
            "k" -> (num * 1000).toLong()
            "rb", "ribu" -> (num * 1000).toLong()
            "jt", "juta" -> (num * 1000000).toLong()
            else -> {
                // If no suffix, check if it's a raw number or if there were dots like "20.000"
                // Actually, if we had "20.000", `numStr` is "20.000". Double parsed it as 20.0 if we split by ".",
                // so let's check if the raw substring in segment had a thousands multiplier
                if (numStr.contains(".") && !numStr.contains(Regex("\\.\\d$")) && !numStr.contains(Regex("\\.\\d{2}$"))) {
                    // Looks like "20.000" - let's remove dots and parse as raw Long
                    numStr.replace(".", "").toLongOrNull() ?: num.toLong()
                } else {
                    num.toLong()
                }
            }
        }
    }
}

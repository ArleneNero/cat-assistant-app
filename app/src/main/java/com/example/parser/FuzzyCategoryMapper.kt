package com.example.parser

import java.util.Locale

object FuzzyCategoryMapper {
    private val synonymMap = mapOf(
        "makan" to "makanan",
        "jajan" to "makanan",
        "beli" to "belanja",
        "bayar" to "tagihan",
        "transport" to "transportasi",
        "grab" to "transportasi",
        "gojek" to "transportasi"
    )

    fun mapToCategoryName(input: String, categoryNames: List<String>): String? {
        val cleanInput = input.lowercase(Locale.ROOT)
        
        // 1. Direct match
        for (cat in categoryNames) {
            if (cleanInput.contains(cat.lowercase(Locale.ROOT))) {
                return cat
            }
        }
        
        // 2. Fuzzy match via synonyms
        for ((key, value) in synonymMap) {
            if (cleanInput.contains(key)) {
                for (cat in categoryNames) {
                    if (cat.lowercase(Locale.ROOT).contains(value)) {
                        return cat
                    }
                }
            }
        }
        
        return null
    }
}

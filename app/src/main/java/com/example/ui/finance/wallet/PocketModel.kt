package com.example.ui.finance.wallet

import androidx.compose.ui.graphics.Color
import com.example.data.local.Wallet

data class PocketUiItem(
    val wallet: Wallet,
    val color: Color,
    val textColor: Color,
    val secondaryTextColor: Color,
    val iconEmoji: String,
    val badgeText: String? = null
)

object PocketThemeMapper {
    // List of elegant pastel theme colors for pockets as requested (pastel pockets)
    val PastelColors = listOf(
        Color(0xFFFFF9E6), // Light Cream Yellow (Main Pocket)
        Color(0xFFE2F3F0), // Light Mint (Dana Simpanan)
        Color(0xFFE3F2FD), // Light Soft Blue
        Color(0xFFFFF0EB), // Light Peach
        Color(0xFFF3E5F5), // Light Lavender (Dana Siaga)
        Color(0xFFFFF4F2), // Pale Soft Red
        Color(0xFFE8F5E9)  // Pale Green
    )

    val DarkText = Color(0xFF1C1C1E)
    val DarkTextSecondary = Color(0xFF636366)

    fun mapToUi(wallet: Wallet): PocketUiItem {
        // Deterministic index based on wallet id and name to make color persist
        val colorIndex = (wallet.id + wallet.name.length) % PastelColors.size
        val color = PastelColors[colorIndex]

        // Map icons based on names or types
        val iconEmoji = when {
            wallet.name.contains("gopay", ignoreCase = true) -> "📱"
            wallet.name.contains("siaga", ignoreCase = true) -> "📦"
            wallet.name.contains("simpanan", ignoreCase = true) -> "💰"
            wallet.name.contains("spending", ignoreCase = true) || wallet.name.contains("transaksi", ignoreCase = true) -> "🛍️"
            wallet.name.contains("term deposit", ignoreCase = true) || wallet.name.contains("deposito", ignoreCase = true) -> "🔒"
            wallet.name.contains("expenses", ignoreCase = true) || wallet.name.contains("pengeluaran", ignoreCase = true) -> "💳"
            wallet.type.lowercase() == "savings" -> "🐷"
            wallet.type.lowercase() == "cash" -> "💵"
            wallet.type.lowercase() == "atm" -> "💳"
            wallet.type.lowercase() == "e-wallet" || wallet.type.lowercase() == "ewallet" -> "📱"
            wallet.type.lowercase() == "investment" || wallet.type.lowercase() == "investasi" -> "📈"
            else -> "👛"
        }

        val badgeText = when {
            wallet.name.contains("gopay", ignoreCase = true) -> "Get 1.5% p.a."
            wallet.name.contains("deposito", ignoreCase = true) || wallet.name.contains("term deposit", ignoreCase = true) -> "Up to 6.25% p.a."
            wallet.name.contains("siaga", ignoreCase = true) -> "Extra limit"
            else -> null
        }

        return PocketUiItem(
            wallet = wallet,
            color = color,
            textColor = DarkText,
            secondaryTextColor = DarkTextSecondary,
            iconEmoji = iconEmoji,
            badgeText = badgeText
        )
    }
}

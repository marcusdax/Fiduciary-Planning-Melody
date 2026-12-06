package com.example.domain.engine

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class PreferredCurrency(
    val code: String,
    val symbol: String,
    val displayName: String
) {
    USD("USD", "$", "US Dollar ($)"),
    EUR("EUR", "€", "Euro (€)"),
    GBP("GBP", "£", "British Pound (£)"),
    CAD("CAD", "CA$", "Canadian Dollar (CA$)"),
    JPY("JPY", "¥", "Japanese Yen (¥)");

    companion object {
        fun fromCode(code: String?): PreferredCurrency =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: USD
    }
}

object Formatters {
    @Volatile
    var activeCurrency: PreferredCurrency = PreferredCurrency.USD

    private val integerFormatter: NumberFormat = NumberFormat.getIntegerInstance(Locale.US).apply {
        isGroupingUsed = true
    }

    fun money(
        value: Double,
        showPositiveSign: Boolean = false,
        currency: PreferredCurrency = activeCurrency
    ): String {
        val safe = if (value.isFinite()) value else 0.0
        val rounded = abs(safe.roundToLong())
        val numberPart = synchronized(integerFormatter) {
            integerFormatter.format(rounded)
        }
        val formatted = "${currency.symbol}$numberPart"
        return when {
            safe < -0.5 -> "-$formatted"
            showPositiveSign && safe > 0.5 -> "+$formatted"
            else -> formatted
        }
    }

    fun compactMoney(
        value: Double,
        currency: PreferredCurrency = activeCurrency
    ): String {
        val safe = if (value.isFinite()) value else 0.0
        val absVal = abs(safe)
        val sign = if (safe < -0.5) "-" else ""
        return when {
            absVal >= 1_000_000.0 -> "$sign${currency.symbol}${String.format(Locale.US, "%.1fM", absVal / 1_000_000.0)}"
            absVal >= 1_000.0 -> "$sign${currency.symbol}${String.format(Locale.US, "%.0fk", absVal / 1_000.0)}"
            else -> "$sign${currency.symbol}${absVal.roundToLong()}"
        }
    }

    fun pct(value: Double, decimals: Int = 1): String {
        val safe = if (value.isFinite()) value else 0.0
        return String.format(Locale.US, "%.${decimals}f%%", safe)
    }

    fun ratio(value: Double): String {
        val safe = if (value.isFinite()) value else 0.0
        return String.format(Locale.US, "%.2fx", safe)
    }
}

package com.kmp.base.core.common.money

import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs

actual object MoneyFormatter {
    actual fun format(
        money: Money,
        currencyCode: String
    ): String =
        try {
            val format = NumberFormat.getCurrencyInstance()
            format.currency = Currency.getInstance(currencyCode)
            format.format(money.toDouble())
        } catch (e: Exception) {
            "$${money.toDouble()}"
        }

    actual fun formatAmount(
        money: Money,
        currencyCode: String
    ): String =
        try {
            val format = NumberFormat.getNumberInstance()
            format.minimumFractionDigits = 2
            format.maximumFractionDigits = 2
            format.format(money.toDouble())
        } catch (e: Exception) {
            money.toDouble().toString()
        }

    actual fun formatPercent(
        value: Double,
        showSign: Boolean
    ): String {
        // Round first: -0.001 would otherwise print as "-0.00", and -0.0 (which is >= 0) as "+-0.00".
        val rounded = kotlin.math.round(value * PERCENT_SCALE) / PERCENT_SCALE
        val normalized = if (rounded == 0.0) 0.0 else rounded
        val sign = if (showSign && normalized >= 0) "+" else ""
        return "$sign${"%.2f".format(normalized)}%"
    }

    private const val PERCENT_SCALE = 100.0
}

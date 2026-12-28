package com.kmp.base.core.common.money

import java.math.BigDecimal
import java.text.NumberFormat

actual object MoneyFormatter {
    actual fun format(money: Money): String {
        val currency = runCatching { java.util.Currency.getInstance(money.currency.code) }.getOrNull()
            // A code this device does not know: the code itself is unambiguous, "$" would lie.
            ?: return "${money.currency.code} ${formatAmount(money)}"
        val format = NumberFormat.getCurrencyInstance()
        format.currency = currency
        return format.exactly(money)
    }

    actual fun formatAmount(money: Money): String = NumberFormat.getNumberInstance().exactly(money)

    private fun NumberFormat.exactly(money: Money): String {
        val digits = money.currency.minorDigits
        minimumFractionDigits = digits
        maximumFractionDigits = digits
        return format(BigDecimal.valueOf(money.minor, digits))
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

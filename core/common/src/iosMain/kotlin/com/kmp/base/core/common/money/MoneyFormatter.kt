package com.kmp.base.core.common.money

import platform.Foundation.NSDecimalNumber
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSNumberFormatterPercentStyle

actual object MoneyFormatter {
    actual fun format(money: Money): String {
        val formatter = NSNumberFormatter()
        formatter.numberStyle = NSNumberFormatterCurrencyStyle
        formatter.currencyCode = money.currency.code
        return formatter.exactly(money)
    }

    actual fun formatAmount(money: Money): String {
        val formatter = NSNumberFormatter()
        formatter.numberStyle = NSNumberFormatterDecimalStyle
        return formatter.exactly(money)
    }

    private fun NSNumberFormatter.exactly(money: Money): String {
        val digits = money.currency.minorDigits
        minimumFractionDigits = digits.toULong()
        maximumFractionDigits = digits.toULong()
        val amount = NSDecimalNumber.decimalNumberWithMantissa(
            // Long.MIN_VALUE negates to itself, whose unsigned value is the right magnitude.
            mantissa = (if (money.isNegative) -money.minor else money.minor).toULong(),
            exponent = (-digits).toShort(),
            isNegative = money.isNegative,
        )
        return stringFromNumber(amount) ?: money.toString()
    }

    actual fun formatPercent(
        value: Double,
        showSign: Boolean
    ): String {
        // Same rule as Android: no "+-0.00%" for -0.0 or tiny negatives.
        val rounded = kotlin.math.round(value * 100.0) / 100.0
        val normalized = if (rounded == 0.0) 0.0 else rounded
        val sign = if (showSign && normalized >= 0) "+" else ""
        val formatter = NSNumberFormatter()
        formatter.numberStyle = NSNumberFormatterDecimalStyle
        formatter.minimumFractionDigits = 2u
        formatter.maximumFractionDigits = 2u
        val formatted = formatter.stringFromNumber(NSNumber(double = normalized))
            ?: normalized.toString() // Fallback to simple toString() instead of JVM format
        return "$sign$formatted%"
    }
}

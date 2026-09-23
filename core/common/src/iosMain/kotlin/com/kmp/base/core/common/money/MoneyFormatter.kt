package com.kmp.base.core.common.money

import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSNumberFormatterPercentStyle

actual object MoneyFormatter {
    actual fun format(
        money: Money,
        currencyCode: String
    ): String {
        val formatter = NSNumberFormatter()
        formatter.numberStyle = NSNumberFormatterCurrencyStyle
        formatter.currencyCode = currencyCode
        return formatter.stringFromNumber(NSNumber(double = money.toDouble()))
            ?: "$${money.toDouble()}"
    }

    actual fun formatAmount(
        money: Money,
        currencyCode: String
    ): String {
        val formatter = NSNumberFormatter()
        formatter.numberStyle = NSNumberFormatterDecimalStyle
        formatter.minimumFractionDigits = 2u
        formatter.maximumFractionDigits = 2u
        return formatter.stringFromNumber(NSNumber(double = money.toDouble()))
            ?: money.toDouble().toString()
    }

    actual fun formatPercent(
        value: Double,
        showSign: Boolean
    ): String {
        val sign = when {
            !showSign -> ""
            value >= 0 -> "+"
            else -> ""
        }
        val formatter = NSNumberFormatter()
        formatter.numberStyle = NSNumberFormatterDecimalStyle
        formatter.minimumFractionDigits = 2u
        formatter.maximumFractionDigits = 2u
        val formatted = formatter.stringFromNumber(NSNumber(double = value))
            ?: value.toString() // Fallback to simple toString() instead of JVM format
        return "$sign$formatted%"
    }
}

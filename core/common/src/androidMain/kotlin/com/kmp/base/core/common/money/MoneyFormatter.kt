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
        val sign = when {
            !showSign -> ""
            value >= 0 -> "+"
            else -> ""
        }
        return "$sign${"%.2f".format(value)}%"
    }
}

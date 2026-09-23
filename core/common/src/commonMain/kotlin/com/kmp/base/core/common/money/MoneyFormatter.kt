package com.kmp.base.core.common.money

/**
 * Platform-aware currency formatter.
 *
 * Uses [java.text.NumberFormat] on Android and [platform.Foundation.NSNumberFormatter] on iOS
 * to produce locale-correct currency strings. This avoids the naive `split(".")` + string
 * concatenation pattern which breaks for locales that use comma as decimal separator.
 *
 * Do NOT call this from a hot path (e.g., per-frame). Results can be cached per-symbol.
 */
expect object MoneyFormatter {
    /** Format with currency symbol: "$1,852.00" (en-US) / "1.852,00 $" (de-DE) */
    fun format(
        money: Money,
        currencyCode: String = "USD"
    ): String

    /** Format without currency symbol: "1,852.00" */
    fun formatAmount(
        money: Money,
        currencyCode: String = "USD"
    ): String

    /** Format percentage with sign: "+2.45%" or "-1.20%" */
    fun formatPercent(
        value: Double,
        showSign: Boolean = true
    ): String
}

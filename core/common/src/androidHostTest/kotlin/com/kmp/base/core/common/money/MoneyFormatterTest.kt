package com.kmp.base.core.common.money

import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MoneyFormatterTest {
    private val original = Locale.getDefault()

    @BeforeTest
    fun useUsLocale() = Locale.setDefault(Locale.US)

    @AfterTest
    fun restoreLocale() = Locale.setDefault(original)

    private fun format(
        minor: Long,
        currency: String,
    ) = Money(minor, Currency(currency)).format()

    @Test
    fun formatsEachCurrencyWithItsOwnDecimals() {
        assertEquals("$1,234.56", format(123_456, "USD"))
        assertEquals("€0.05", format(5, "EUR"))
        assertEquals("¥1,000", format(1_000, "JPY"))
        assertEquals("₫50,000", format(50_000, "VND"))
        assertEquals("1.234", Money(1_234, Currency("KWD")).formatAmount())
    }

    @Test
    fun largeAmountsStayExact() {
        // Past 2^53 a Double would already have lost the cents.
        assertEquals("$90,071,992,547,409.93", format(9_007_199_254_740_993, "USD"))
    }

    @Test
    fun anUnknownCurrencyShowsItsCodeInsteadOfCrashing() {
        assertEquals("ZZZ 12.50", format(1_250, "ZZZ"))
    }

    @Test
    fun formatsPlainAmountsWithTwoDecimals() {
        assertEquals("1,000.00", Money(100_000, Currency.USD).formatAmount())
        assertEquals("-3.10", Money(-310, Currency.USD).formatAmount())
    }

    @Test
    fun percentSignFollowsTheRoundedValue() {
        assertEquals("+12.35%", MoneyFormatter.formatPercent(12.346))
        assertEquals("-4.20%", MoneyFormatter.formatPercent(-4.2))
        assertEquals("+0.00%", MoneyFormatter.formatPercent(-0.0))
        assertEquals("+0.00%", MoneyFormatter.formatPercent(-0.001))
        assertEquals("7.00%", MoneyFormatter.formatPercent(7.0, showSign = false))
    }
}

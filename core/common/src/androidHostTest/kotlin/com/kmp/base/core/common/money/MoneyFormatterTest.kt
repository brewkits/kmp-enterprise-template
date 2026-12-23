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

    @Test
    fun formatsCurrencyFromCents() {
        assertEquals("$1,234.56", MoneyFormatter.format(Money(123_456), "USD"))
        assertEquals("€0.05", MoneyFormatter.format(Money(5), "EUR"))
    }

    @Test
    fun anUnknownCurrencyFallsBackInsteadOfCrashing() {
        assertEquals("$12.5", MoneyFormatter.format(Money(1_250), "NOT_A_CODE"))
    }

    @Test
    fun formatsPlainAmountsWithTwoDecimals() {
        assertEquals("1,000.00", MoneyFormatter.formatAmount(Money(100_000)))
        assertEquals("-3.10", MoneyFormatter.formatAmount(Money(-310)))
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

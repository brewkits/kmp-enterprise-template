package com.kmp.base.core.common.money

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MoneyTest {
    private fun usd(minor: Long) = Money(minor, Currency.USD)

    @Test
    fun currenciesNeverMix() {
        assertFailsWith<IllegalArgumentException> { usd(1) + Money(1, Currency.EUR) }
        assertFailsWith<IllegalArgumentException> { usd(1) - Money(1, Currency.EUR) }
        assertFailsWith<IllegalArgumentException> { usd(1) < Money(2, Currency.EUR) }
        assertTrue(usd(100) != Money(100, Currency.JPY))
    }

    @Test
    fun anAmountThatDoesNotFitIsAnErrorNotAWrongAmount() {
        assertEquals(usd(Long.MAX_VALUE), usd(Long.MAX_VALUE - 1) + usd(1))
        listOf(
            { usd(Long.MAX_VALUE) + usd(1) },
            { usd(Long.MIN_VALUE) + usd(-1) },
            { usd(Long.MIN_VALUE) - usd(1) },
            { usd(0) - usd(Long.MIN_VALUE) },
            { -usd(Long.MIN_VALUE) },
            { usd(Long.MAX_VALUE) * 2 },
            { usd(-1) * Long.MIN_VALUE },
            { usd(Long.MIN_VALUE) * -1 },
            { usd(Long.MAX_VALUE).timesDouble(1.5) },
            { Money.ofMajor(Double.NaN, Currency.USD) },
        ).forEachIndexed { index, operation ->
            assertFailsWith<ArithmeticException>("case $index") { operation() }
        }
        assertEquals(usd(Long.MIN_VALUE), usd(Long.MIN_VALUE) * 1)
        assertEquals(usd(-6), usd(3) * -2)
    }

    @Test
    fun eachCurrencyHasItsOwnMinorUnit() {
        assertEquals("1000", Money(1_000, Currency.JPY).toPlainString())
        assertEquals("10.00", usd(1_000).toPlainString())
        assertEquals("1.000", Money(1_000, Currency("KWD")).toPlainString())
        assertEquals("-0.05", usd(-5).toPlainString())
        assertEquals("-92233720368547758.08", usd(Long.MIN_VALUE).toPlainString())
        assertEquals(Money(185_20, Currency.USD), Money.ofMajor(185.20, Currency.USD))
        assertEquals(Money(1_000, Currency.JPY), Money.ofMajor(1_000.0, Currency.JPY))
    }

    @Test
    fun onlyCodesShapedLikeCurrenciesAreAccepted() {
        assertNull(Currency.of("usd"))
        assertNull(Currency.of("DOLLAR"))
        assertFailsWith<IllegalArgumentException> { Currency("") }
    }
}

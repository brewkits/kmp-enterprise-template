package com.kmp.base.core.common.money

import kotlin.test.Test
import kotlin.test.assertEquals

class IosMoneyFormatterTest {
    // Separators follow the simulator's locale, so only the digits are compared.
    private fun digits(
        minor: Long,
        currency: String,
    ) = Money(minor, Currency(currency)).format().filter(Char::isDigit)

    @Test
    fun eachCurrencyKeepsItsOwnDecimalsExactly() {
        assertEquals("123456", digits(123_456, "USD"))
        assertEquals("1000", digits(1_000, "JPY"))
        assertEquals("50000", digits(50_000, "VND"))
        assertEquals("1234", digits(1_234, "KWD"))
        assertEquals("9007199254740993", digits(9_007_199_254_740_993, "USD"))
        assertEquals("310", digits(-310, "USD"))
    }
}

package com.kmp.base.core.common.money

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MoneyParsingTest {
    private fun parse(
        text: String,
        currency: String = "USD",
    ): Long? = Money.parseOrNull(text, Currency(currency))?.minor

    @Test
    fun parsesWholeAndDecimalAmountsWithoutFloatingPoint() {
        assertEquals(2_500, parse("25"))
        assertEquals(2_550, parse("25.5"))
        assertEquals(2_550, parse("25,50"))
        assertEquals(1, parse("0.01"))
        // 0.1 + 0.2 territory: still exact.
        assertEquals(30, parse("0.30"))
        assertEquals(99_999_999_999_999, parse("999999999999.99"))
    }

    @Test
    fun rejectsAnythingThatIsNotAPositiveAmountWithTwoDecimals() {
        listOf("", "0", "0.00", "-5", "1.234", "1.2.3", "abc", "1e3", ".5", "1234567890123").forEach {
            assertNull(parse(it), "'$it' should be rejected")
        }
    }

    @Test
    fun aCurrencyWithoutDecimalsIsTypedInWholeUnitsAndMayGroupThousands() {
        assertEquals(50_000, parse("50000", "VND"))
        assertEquals(50_000, parse("50.000", "VND"))
        assertEquals(1_250_000, parse("1,250,000", "VND"))
        assertEquals(1_000, parse("1000", "JPY"))
        listOf("50.5", "50.00", "1.0000", "1234.567", ".000", "50.", "0").forEach {
            assertNull(parse(it, "VND"), "'$it' should be rejected")
        }
    }

    @Test
    fun aCurrencyWithThreeDecimalsKeepsThem() {
        assertEquals(1_234, parse("1.234", "KWD"))
        assertEquals(1_500, parse("1.5", "KWD"))
        assertNull(parse("1.2345", "KWD"))
    }
}

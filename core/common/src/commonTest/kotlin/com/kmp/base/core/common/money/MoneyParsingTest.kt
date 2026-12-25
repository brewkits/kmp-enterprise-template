package com.kmp.base.core.common.money

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MoneyParsingTest {
    @Test
    fun parsesWholeAndDecimalAmountsWithoutFloatingPoint() {
        assertEquals(Money(2_500), Money.parseOrNull("25"))
        assertEquals(Money(2_550), Money.parseOrNull("25.5"))
        assertEquals(Money(2_550), Money.parseOrNull("25,50"))
        assertEquals(Money(1), Money.parseOrNull("0.01"))
        // 0.1 + 0.2 territory: still exact.
        assertEquals(Money(30), Money.parseOrNull("0.30"))
    }

    @Test
    fun rejectsAnythingThatIsNotAPositiveAmountWithTwoDecimals() {
        listOf("", "0", "0.00", "-5", "1.234", "1.2.3", "abc", "1e3", ".5", "1234567890").forEach {
            assertNull(Money.parseOrNull(it), "'$it' should be rejected")
        }
    }
}

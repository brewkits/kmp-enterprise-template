package com.kmp.base.miniapp.splitbill

import com.kmp.base.core.common.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SplitTest {
    @Test
    fun anEvenBillSplitsEvenly() {
        assertEquals(Split(Money(9_000), 3, Money(3_000), 0), split(Money(9_000), tipPercent = 0, people = 3))
    }

    @Test
    fun leftoverCentsGoToTheFirstFewSoTheSharesAddUp() {
        val result = split(Money(10_000), tipPercent = 0, people = 3)
        assertEquals(Money(3_333), result.share)
        assertEquals(1, result.extraCents)
        assertEquals(result.total.cents, result.share.cents * result.people + result.extraCents)
    }

    @Test
    fun theTipIsRoundedToTheCentBeforeSplitting() {
        // 15% of $33.33 is $4.9995: $5.00 after rounding, $38.33 in all.
        val result = split(Money(3_333), tipPercent = 15, people = 4)
        assertEquals(Money(3_833), result.total)
        assertEquals(Money(958), result.share)
        assertEquals(1, result.extraCents)
    }

    @Test
    fun nobodyCannotPay() {
        assertFailsWith<IllegalArgumentException> { split(Money(100), 0, people = 0) }
    }
}

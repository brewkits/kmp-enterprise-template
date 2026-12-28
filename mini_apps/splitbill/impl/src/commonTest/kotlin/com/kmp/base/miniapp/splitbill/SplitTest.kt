package com.kmp.base.miniapp.splitbill

import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SplitTest {
    @Test
    fun anEvenBillSplitsEvenly() {
        assertEquals(Split(usd(9_000), 3, usd(3_000), 0), split(usd(9_000), tipPercent = 0, people = 3))
    }

    @Test
    fun leftoverCentsGoToTheFirstFewSoTheSharesAddUp() {
        val result = split(usd(10_000), tipPercent = 0, people = 3)
        assertEquals(usd(3_333), result.share)
        assertEquals(1, result.extraMinor)
        assertEquals(result.total.minor, result.share.minor * result.people + result.extraMinor)
    }

    @Test
    fun theTipIsRoundedToTheCentBeforeSplitting() {
        // 15% of $33.33 is $4.9995: $5.00 after rounding, $38.33 in all.
        val result = split(usd(3_333), tipPercent = 15, people = 4)
        assertEquals(usd(3_833), result.total)
        assertEquals(usd(958), result.share)
        assertEquals(1, result.extraMinor)
    }

    @Test
    fun nobodyCannotPay() {
        assertFailsWith<IllegalArgumentException> { split(usd(100), 0, people = 0) }
    }

    @Test
    fun aYenBillSplitsInWholeYen() {
        val result = split(Money(1_000, Currency.JPY), tipPercent = 0, people = 3)
        assertEquals(Money(333, Currency.JPY), result.share)
        assertEquals(1, result.extraMinor)
    }

    private fun usd(minor: Long) = Money(minor, Currency.USD)
}

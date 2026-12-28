package com.kmp.base.core.common.money

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/** Amounts are typed by users: parsing must refuse garbage and never invent or lose a cent. */
class MoneyParsingFuzzTest {
    private val alphabet = "0123456789.,- +eE\u00a0\u0660\u0661\u06f1\uff11abc"

    private val currencies = listOf("USD", "VND", "KWD", "CLF").map(::Currency)

    @Test
    fun anyTextIsParsedOrRefusedNeverACrash() {
        val seed = 42
        val random = Random(seed)
        repeat(50_000) {
            val length = random.nextInt(0, 24)
            val text = buildString { repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) } }
            try {
                val money = Money.parseOrNull(text, currencies[it % currencies.size])
                if (money != null && !money.isPositive) fail("seed $seed: '$text' parsed to a non-positive $money")
            } catch (e: Exception) {
                fail("seed $seed: ${e::class.simpleName} for '$text'")
            }
        }
    }

    @Test
    fun everyAmountRoundTripsToTheExactCent() {
        val random = Random(7)
        repeat(20_000) {
            val cents = random.nextLong(1, 999_999_999_99)
            val whole = cents / 100
            val fraction = (cents % 100).toString().padStart(2, '0')
            val forms = listOf("$whole.$fraction", "$whole,$fraction", " $whole.$fraction ")
            val expected = Money(cents, Currency.USD)
            for (form in forms) assertEquals(expected, Money.parseOrNull(form, Currency.USD), "for '$form'")
            if (cents % 100 == 0L) assertEquals(expected, Money.parseOrNull("$whole", Currency.USD))
        }
    }
}

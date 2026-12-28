package com.kmp.base.core.common.money

import kotlinx.serialization.Serializable
import kotlin.math.absoluteValue
import kotlin.math.roundToLong

/**
 * An amount of money: a whole number of [minor] units of [currency] (cents for the dollar, whole
 * yen for the yen, 1/1000 for the dinar).
 *
 * An integer, because floating point is inexact (`10.0 * 185.20 == 1852.0000000000002`). With
 * its currency, because the same integer means different amounts in different currencies:
 * arithmetic and comparison refuse to mix them, and refuse to overflow, instead of returning a
 * wrong amount.
 *
 * ```kotlin
 * val price = Money(185_20, Currency.USD)
 * (price * 10).format()                       // "$1,852.00"
 * Money(50_000, Currency.VND).format()        // "₫50,000"
 * price + Money(1, Currency.EUR)              // IllegalArgumentException
 * ```
 */
@Serializable
data class Money(
    val minor: Long,
    val currency: Currency,
) : Comparable<Money> {
    // ─── Arithmetic: throws ArithmeticException on overflow ──────────────────

    operator fun plus(other: Money): Money {
        requireSameCurrency(this, other)
        val sum = minor + other.minor
        // Overflowed when both operands have the sign the result does not.
        if ((minor xor sum) and (other.minor xor sum) < 0) overflow()
        return copy(minor = sum)
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(this, other)
        val difference = minor - other.minor
        if ((minor xor other.minor) and (minor xor difference) < 0) overflow()
        return copy(minor = difference)
    }

    operator fun unaryMinus(): Money = if (minor == Long.MIN_VALUE) overflow() else copy(minor = -minor)

    operator fun times(factor: Long): Money {
        val product = minor * factor
        // minor * factor overflowed when dividing back does not return the factor. The one case
        // that check misses is -1 * Long.MIN_VALUE, which wraps to itself.
        val wraps = minor == -1L && factor == Long.MIN_VALUE
        val overflowed = minor != 0L && (wraps || product / minor != factor)
        return if (overflowed) overflow() else copy(minor = product)
    }

    /** Multiplies by a fraction (a quantity of shares, a ratio), rounded to the nearest minor unit. */
    fun timesDouble(factor: Double): Money = copy(minor = (minor * factor).toMinorUnits())

    // ─── Comparison ──────────────────────────────────────────────────────────

    override fun compareTo(other: Money): Int {
        requireSameCurrency(this, other)
        return minor.compareTo(other.minor)
    }

    val isPositive: Boolean get() = minor > 0
    val isNegative: Boolean get() = minor < 0
    val isZero: Boolean get() = minor == 0L

    // ─── Display ─────────────────────────────────────────────────────────────

    /** With the currency symbol, in the device's locale: "$1,852.00". */
    fun format(): String = MoneyFormatter.format(this)

    /** Without the symbol: "1,852.00". */
    fun formatAmount(): String = MoneyFormatter.formatAmount(this)

    override fun toString(): String = "${toPlainString()} $currency"

    companion object {
        fun zero(currency: Currency): Money = Money(0L, currency)

        /**
         * From a decimal number of major units, rounded to the nearest minor unit. For APIs that
         * send prices as JSON numbers: call it once, where the response is read.
         */
        fun ofMajor(
            amount: Double,
            currency: Currency,
        ): Money = Money((amount * currency.minorPerMajor).toMinorUnits(), currency)
    }
}

/** Exact and locale-independent: "1852.00", "50000". */
fun Money.toPlainString(): String {
    val digits = currency.minorDigits
    // Not absoluteValue on the whole amount: Long.MIN_VALUE has none.
    val whole = (minor / currency.minorPerMajor).absoluteValue
    val fraction = (minor % currency.minorPerMajor).absoluteValue
    val sign = if (isNegative) "-" else ""
    return if (digits == 0) "$sign$whole" else "$sign$whole.${fraction.toString().padStart(digits, '0')}"
}

private fun requireSameCurrency(
    a: Money,
    b: Money,
) = require(a.currency == b.currency) { "Cannot combine ${a.currency} with ${b.currency}" }

private fun overflow(): Nothing = throw ArithmeticException("Money amount out of range")

// roundToLong() would silently clamp a value that does not fit.
private fun Double.toMinorUnits(): Long {
    if (isNaN() || absoluteValue >= Long.MAX_VALUE) overflow()
    return roundToLong()
}

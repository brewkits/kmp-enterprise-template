package com.kmp.base.core.common.money

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.math.roundToLong

/**
 * Immutable monetary value stored as integer **cents** (USD: 1/100 of a dollar).
 *
 * ## Why not Double?
 * Floating-point arithmetic is imprecise for money:
 *   `10.0 * 185.20 == 1852.0000000000002`
 * Industry standard (Robinhood, Cash App, Revolut) is to store money as integer cents
 * and only convert to a decimal string at display time.
 *
 * ## Usage
 * ```kotlin
 * val price = Money.fromDollars(185.20)   // 18520 cents
 * val qty   = 10_000L                     // 10.000 shares (stored as 10.000 * 1000 = 10000)
 * val total = price * qty                 // safe integer multiplication
 * println(total.format())                 // "$1,852.00"
 * ```
 *
 * ## Serialization
 * Serialized as a Long (cents) for cross-platform JSON compatibility.
 * When receiving Double from a REST API, call [Money.fromDollars] immediately at the
 * deserialization boundary — do NOT propagate Doubles further into the domain layer.
 */
@Serializable
@JvmInline
value class Money(
    val cents: Long
) : Comparable<Money> {
    // ─── Arithmetic ──────────────────────────────────────────────────────────

    operator fun plus(other: Money) = Money(cents + other.cents)

    operator fun minus(other: Money) = Money(cents - other.cents)

    operator fun unaryMinus() = Money(-cents)

    /**
     * Multiply by a whole number (e.g., quantity in whole units).
     * For fractional quantities (crypto 0.5 BTC), use [timesDouble].
     */
    operator fun times(factor: Long) = Money(cents * factor)

    /**
     * Multiply by a fractional factor (e.g., a crypto quantity or ratio).
     * Rounds to nearest cent using `roundToLong` to avoid systematic truncation bias.
     */
    fun timesDouble(factor: Double): Money = Money((cents * factor).roundToLong())

    // ─── Comparison ──────────────────────────────────────────────────────────

    override fun compareTo(other: Money) = cents.compareTo(other.cents)

    val isPositive: Boolean get() = cents > 0
    val isNegative: Boolean get() = cents < 0
    val isZero: Boolean get() = cents == 0L

    // ─── Formatting (see MoneyFormatter expect/actual) ───────────────────────

    /**
     * Format for display using the platform's locale-aware currency formatter.
     * Delegates to [MoneyFormatter.format] — see androidMain / iosMain actual implementations.
     */
    fun format(currencyCode: String = "USD"): String = MoneyFormatter.format(this, currencyCode)

    /**
     * Compact display (no currency symbol) e.g. "1,852.00" — useful for table columns.
     */
    fun formatAmount(currencyCode: String = "USD"): String = MoneyFormatter.formatAmount(this, currencyCode)

    // ─── Conversion ──────────────────────────────────────────────────────────

    /** Convert to Double for display/charting only. NEVER use for arithmetic. */
    fun toDouble(): Double = cents / 100.0

    // ─── Companion ───────────────────────────────────────────────────────────

    companion object {
        val ZERO = Money(0L)

        /**
         * Construct from a Double dollar value (e.g., API response).
         * Rounds to nearest cent using [roundToLong] to neutralize floating-point drift.
         *
         * Call this ONCE at the JSON deserialization boundary — do not propagate Doubles
         * further into the domain layer.
         */
        fun fromDollars(dollars: Double): Money = Money((dollars * 100).roundToLong())

        /** Construct from already-known integer cents. */
        fun fromCents(cents: Long): Money = Money(cents)
    }
}

/**
 * Extension on [Double] for ergonomic construction at deserialization boundaries.
 * ```kotlin
 * val price = 185.20.toMoney()  // Money(18520)
 * ```
 */
fun Double.toMoney(currencyCode: String = "USD"): Money = Money.fromDollars(this)

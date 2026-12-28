package com.kmp.base.core.common.money

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/** An ISO 4217 currency, by its three-letter [code]. */
@Serializable
@JvmInline
value class Currency(
    val code: String,
) {
    init {
        require(isCode(code)) { "Not an ISO 4217 code: '$code'" }
    }

    /** Decimals of the minor unit: 2 for most (cents), 0 for the yen and the dong, 3 for dinars. */
    val minorDigits: Int
        get() = when (code) {
            in NO_DECIMALS -> 0
            in THREE_DECIMALS -> THREE
            in FOUR_DECIMALS -> FOUR
            else -> 2
        }

    /** Minor units in one major unit: 100 cents in a dollar, 1 yen in a yen. */
    val minorPerMajor: Long get() = powerOfTen(minorDigits)

    override fun toString(): String = code

    companion object {
        val USD = Currency("USD")
        val EUR = Currency("EUR")
        val JPY = Currency("JPY")
        val VND = Currency("VND")

        /** Null when [code] is not shaped like a currency code. */
        fun of(code: String): Currency? = if (isCode(code)) Currency(code) else null

        private fun isCode(code: String) = code.length == THREE && code.all { it in 'A'..'Z' }

        // ISO 4217, table A.1: every active currency whose minor unit is not 1/100.
        private val NO_DECIMALS = setOf(
            "BIF",
            "CLP",
            "DJF",
            "GNF",
            "ISK",
            "JPY",
            "KMF",
            "KRW",
            "PYG",
            "RWF",
            "UGX",
            "UYI",
            "VND",
            "VUV",
            "XAF",
            "XOF",
            "XPF",
        )
        private val THREE_DECIMALS = setOf("BHD", "IQD", "JOD", "KWD", "LYD", "OMR", "TND")
        private val FOUR_DECIMALS = setOf("CLF", "UYW")
    }
}

private const val THREE = 3
private const val FOUR = 4
private const val TEN = 10L

private fun powerOfTen(exponent: Int): Long {
    var result = 1L
    repeat(exponent) { result *= TEN }
    return result
}

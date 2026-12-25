package com.kmp.base.core.common.money

private const val MAX_WHOLE_DIGITS = 9
private const val CENTS_DIGITS = 2
private const val CENTS_PER_UNIT = 100L

/**
 * Parses what a user typed ("25", "25.5", "25,50") into cents without going through a
 * floating-point number. Null for anything that is not a positive amount with at most two
 * decimals.
 */
fun Money.Companion.parseOrNull(text: String): Money? {
    val parts = text.trim().replace(',', '.').split('.')
    val whole = parts.getOrNull(0).orEmpty()
    val fraction = parts.getOrNull(1).orEmpty()
    val valid = parts.size <= 2 &&
        whole.length in 1..MAX_WHOLE_DIGITS &&
        whole.all(Char::isDigit) &&
        fraction.length <= CENTS_DIGITS &&
        fraction.all(Char::isDigit)
    if (!valid) return null
    val cents = whole.toLong() * CENTS_PER_UNIT + fraction.padEnd(CENTS_DIGITS, '0').toLong()
    return Money(cents).takeIf { it.isPositive }
}

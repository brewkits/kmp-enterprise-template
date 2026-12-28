package com.kmp.base.core.common.money

private const val MAX_WHOLE_DIGITS = 12
private const val GROUP_DIGITS = 3

/**
 * Parses what a user typed into an amount of [currency], without going through a floating-point
 * number. Null for anything that is not a positive amount with at most the currency's decimals.
 *
 * Both "." and "," are accepted as the decimal separator ("25.5", "25,50"). A currency without
 * decimals has no use for one, so there they can only group thousands: "50.000" is fifty
 * thousand dong, never fifty.
 */
fun Money.Companion.parseOrNull(
    text: String,
    currency: Currency,
): Money? {
    val digits = currency.minorDigits
    val parts = text.trim().replace(',', '.').split('.')
    // Without decimals the parts are thousands groups, joined into one whole number.
    val (whole, fraction) = when {
        digits > 0 && parts.size <= 2 -> parts.first() to parts.getOrElse(1) { "" }
        digits == 0 && parts.areThousandsGroups() -> parts.joinToString("") to ""
        else -> "" to ""
    }
    val valid = whole.length in 1..MAX_WHOLE_DIGITS &&
        fraction.length <= digits &&
        (whole + fraction).all(Char::isDigit)
    if (!valid) return null
    val minor = (whole + fraction.padEnd(digits, '0')).toLong()
    return Money(minor, currency).takeIf { it.isPositive }
}

private fun List<String>.areThousandsGroups(): Boolean {
    val groups = drop(1)
    return groups.isEmpty() || (first().length in 1..GROUP_DIGITS && groups.all { it.length == GROUP_DIGITS })
}

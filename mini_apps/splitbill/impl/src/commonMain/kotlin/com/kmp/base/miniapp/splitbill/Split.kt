package com.kmp.base.miniapp.splitbill

import com.kmp.base.core.common.money.Money

/**
 * A bill shared by [people]: [share] each, and [extraMinor] of them pay one minor unit
 * (a cent, a yen) more so the shares add up to the total exactly: nothing is lost or invented.
 */
data class Split(
    val total: Money,
    val people: Int,
    val share: Money,
    val extraMinor: Int,
)

private const val PERCENT = 100

/** [bill] plus a [tipPercent] tip (rounded half up to the minor unit), split between [people]. */
fun split(
    bill: Money,
    tipPercent: Int,
    people: Int,
): Split {
    require(people > 0) { "people must be positive" }
    require(tipPercent >= 0) { "tip must not be negative" }
    val tip = ((bill * tipPercent.toLong()).minor + PERCENT / 2) / PERCENT
    val total = bill + Money(tip, bill.currency)
    return Split(
        total = total,
        people = people,
        share = Money(total.minor / people, bill.currency),
        extraMinor = (total.minor % people).toInt(),
    )
}

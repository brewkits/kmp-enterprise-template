package com.kmp.base.miniapp.splitbill

import com.kmp.base.core.common.money.Money

/**
 * A bill shared by [people]: [share] each, and [extraCents] of them pay one cent more so the
 * shares add up to the total exactly. Cents never get lost or invented in a split.
 */
data class Split(
    val total: Money,
    val people: Int,
    val share: Money,
    val extraCents: Int,
)

private const val PERCENT = 100

/** [bill] plus a [tipPercent] tip (rounded half up to the cent), split between [people]. */
fun split(
    bill: Money,
    tipPercent: Int,
    people: Int,
): Split {
    require(people > 0) { "people must be positive" }
    require(tipPercent >= 0) { "tip must not be negative" }
    val tip = (bill.cents * tipPercent + PERCENT / 2) / PERCENT
    val total = bill.cents + tip
    return Split(
        total = Money(total),
        people = people,
        share = Money(total / people),
        extraCents = (total % people).toInt(),
    )
}

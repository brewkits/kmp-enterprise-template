package com.kmp.base.feature.wallet.presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.kmp.base.core.common.money.Money
import kotlin.math.roundToLong

private const val COUNT_MS = 700

/**
 * [target] formatted, counting from the previous value when it changes. Only the frames in
 * between are approximate (a Float animation); once the count stops the exact amount is shown,
 * so a rounding step can never be what the user reads last.
 */
@Composable
internal fun animatedMoney(
    target: Money,
    currency: String,
): String {
    val animation = remember { Animatable(0f) }
    LaunchedEffect(target) {
        animation.animateTo(target.cents.toFloat(), tween(COUNT_MS, easing = FastOutSlowInEasing))
    }
    return if (animation.isRunning) Money(animation.value.roundToLong()).format(currency) else target.format(currency)
}

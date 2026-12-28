package com.kmp.base.core.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import kotlin.time.TimeSource
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.runtime.mutableStateOf

/**
 * Click guard that prevents double-tap / "Crazy Clicker" events from reaching the handler.
 *
 * ## Why Ktor's IdempotencyKeyPlugin is NOT enough for UI-driven duplicates
 *
 * The Ktor plugin generates a stable key per RETRY of the same request — it correctly prevents
 * server duplication when the network layer retries an in-flight POST. However, if the user
 * taps "Transfer Money" 3 times quickly, Ktor sees 3 SEPARATE new requests with 3 DIFFERENT
 * UUIDs. The idempotency layer has no visibility into user intent — it can't tell these
 * are conceptually the same action.
 *
 * The correct fix is in the UI layer: disable or throttle the interaction immediately
 * after the first tap, before any coroutine fires.
 *
 * ## Usage
 *
 * Replace `Modifier.clickable { viewModel.onTransfer() }` with:
 * ```kotlin
 * val guardedClick = rememberThrottledClick { viewModel.onTransfer() }
 * Box(Modifier.clickable(onClick = guardedClick)) { ... }
 * ```
 *
 * Or use the all-in-one modifier:
 * ```kotlin
 * Box(Modifier.throttledClickable { viewModel.onTransfer() }) { ... }
 * ```
 */

private const val THROTTLE_INTERVAL_MS = 800L

/** Returns a click lambda that ignores calls within [THROTTLE_INTERVAL_MS] of the last call. */
@Composable
fun rememberThrottledClick(
    intervalMs: Long = THROTTLE_INTERVAL_MS,
    onClick: () -> Unit
): () -> Unit {
    val lastClickMark = remember { mutableStateOf<kotlin.time.TimeMark?>(null) }
    return remember(onClick) {
        {
            val now = TimeSource.Monotonic.markNow()
            val last = lastClickMark.value
            if (last == null || last.elapsedNow() >= intervalMs.milliseconds) {
                lastClickMark.value = now
                onClick()
            }
        }
    }
}

/** Modifier variant — drops clicks within [intervalMs] of the previous accepted click. */
@Composable
fun Modifier.throttledClickable(
    intervalMs: Long = THROTTLE_INTERVAL_MS,
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier {
    val guardedClick = rememberThrottledClick(intervalMs, onClick)
    return this.clickable(
        enabled = enabled,
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = guardedClick
    )
}

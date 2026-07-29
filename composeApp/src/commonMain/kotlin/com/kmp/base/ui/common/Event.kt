package com.kmp.base.ui.common

import kotlin.concurrent.Volatile

/**
 * Event wrapper to prevent re-triggering on configuration changes
 *
 * Used for one-time events like navigation, showing toasts, etc.
 * Ensures events are consumed only once and not re-emitted on recomposition.
 *
 * Usage:
 * ```
 * val event = Event("Navigate to KYC")
 * event.getContentIfNotHandled()?.let { content ->
 *     // Handle event
 * }
 * ```
 */
open class Event<out T>(private val content: T) {
    private val hasBeenHandled = kotlinx.atomicfu.atomic(false)

    /**
     * Returns the content and prevents its use again.
     * Returns null if already handled.
     */
    fun getContentIfNotHandled(): T? {
        return if (hasBeenHandled.compareAndSet(expect = false, update = true)) {
            content
        } else {
            null
        }
    }

    /**
     * Returns the content, even if it's already been handled.
     */
    fun peekContent(): T = content
}

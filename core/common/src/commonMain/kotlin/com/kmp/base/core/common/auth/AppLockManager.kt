package com.kmp.base.core.common.auth

import kotlin.time.TimeSource
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Enterprise-grade App Lock Manager.
 *
 * Tracks app background duration and transitions to locked state when the idle
 * period exceeds [lockTimeoutSeconds]. Accepts an injectable [TimeSource] so
 * tests can fast-forward time without sleeping.
 *
 * Thread-safety: [lastBackgroundTime] is @Volatile to prevent read/write races
 * between the main thread (lifecycle callbacks) and background threads.
 */
class AppLockManager(
    val lockTimeoutSeconds: Long = DEFAULT_LOCK_TIMEOUT_SECONDS,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {
    companion object {
        const val DEFAULT_LOCK_TIMEOUT_SECONDS = 300L
    }

    @kotlin.concurrent.Volatile
    private var lastBackgroundTime: kotlin.time.TimeMark? = null

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    fun onBackground() {
        lastBackgroundTime = timeSource.markNow()
    }

    fun onForeground() {
        val backgroundTime = lastBackgroundTime ?: return
        if (backgroundTime.elapsedNow() >= lockTimeoutSeconds.seconds) {
            _isLocked.value = true
        }
        lastBackgroundTime = null
    }

    fun unlock() {
        _isLocked.value = false
        lastBackgroundTime = null
    }

    fun lock() {
        _isLocked.value = true
    }
}

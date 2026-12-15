package com.kmp.base.core.common.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Interface to track and retrieve the current Activity on Android.
 * Essential for BiometricPrompt and other context-sensitive APIs.
 */
interface CurrentActivityProvider {
    val currentActivity: Any? // Any? to stay multiplatform-compatible in signature
}

/**
 * Simple global holder for the current Activity.
 * In a real SuperApp, this is managed via ActivityLifecycleCallbacks.
 */
object ActivityHolder {
    private val _currentActivity = MutableStateFlow<Any?>(null)
    val currentActivity: StateFlow<Any?> = _currentActivity

    fun updateActivity(activity: Any?) {
        _currentActivity.value = activity
    }

    /** Releases [activity] when it is destroyed, unless a newer one has already replaced it. */
    fun clearActivity(activity: Any) {
        _currentActivity.compareAndSet(activity, null)
    }
}

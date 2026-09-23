package com.kmp.base.core.network

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.channels.BufferOverflow
import com.kmp.base.core.logger.AppLogger

/**
 * Enterprise-grade Event Bus for network-related global events.
 */
sealed class GlobalEvent {
    data object Logout : GlobalEvent()

    data class ShowSystemMaintenance(
        val message: String
    ) : GlobalEvent()
}

class GlobalEventBus {
    // 🚀 Use replay = 0, extraBufferCapacity = 1 to ensure new subscribers do not get cached events,
    // solving the sticky event bug (e.g. instantly logging out again upon re-subscribing)
    private val _events = MutableSharedFlow<GlobalEvent>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events = _events.asSharedFlow()

    fun emit(event: GlobalEvent) {
        if (!_events.tryEmit(event)) {
            // Buffer full — should never happen with capacity=64; log for Crashlytics visibility.
            AppLogger.e("GlobalEventBus", "Event dropped: $event")
        }
    }
}

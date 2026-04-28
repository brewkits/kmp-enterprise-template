package com.kmp.base.core.common.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asSharedFlow
import com.kmp.base.core.logger.AppLogger

/**
 * A high-performance Command Relay for one-way events.
 * Thread-safe and supports multiple collectors (Multi-cast).
 *
 * **iOS Usage (SKIE):** Ensure you collect this flow inside a dedicated Swift Task and
 * cancel it on ViewController `deinit` to prevent memory leaks if SKIE's auto-cancellation is not active.
 */
class Relay<T : Any>(
    replay: Int = 0,
    extraBufferCapacity: Int = 64
) {
    private val _sharedFlow = MutableSharedFlow<T>(
        replay = replay,
        extraBufferCapacity = extraBufferCapacity
    )
    val events: Flow<T> = _sharedFlow.asSharedFlow()

    /**
     * Dispatches an event to the stream.
     * Returns true if successfully sent, false otherwise.
     */
    fun dispatch(event: T): Boolean {
        return _sharedFlow.tryEmit(event).also { success ->
            if (!success) {
                AppLogger.e("KRelay", "Failed to dispatch event: $event. Buffer is full.")
            }
        }
    }

    /**
     * Clears the event buffer replay cache.
     */
    fun clear() {
        _sharedFlow.resetReplayCache()
    }
}

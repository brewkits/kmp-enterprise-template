package com.kmp.base.core.common.util

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.onSubscription
import com.kmp.base.core.logger.AppLogger

/**
 * A high-performance Command Relay for one-way events.
 * Thread-safe and supports multiple collectors (Multi-cast).
 *
 * **Delivery while nobody is collecting.** A replay-0 SharedFlow silently drops a value emitted
 * when it has no subscribers (its buffer only serves existing ones). With [queueWhileInactive],
 * such events are queued (up to `extraBufferCapacity`) and delivered to the next collector,
 * e.g. a navigation command issued during an Activity recreation. It is opt-in because a late
 * event can be worse than a lost one: a queued global "logout" delivered to a later collector
 * would sign out a new session. While collectors are active, events are multicast as before.
 *
 * **iOS Usage (SKIE):** Ensure you collect this flow inside a dedicated Swift Task and
 * cancel it on ViewController `deinit` to prevent memory leaks if SKIE's auto-cancellation is not active.
 */
class Relay<T : Any>(
    replay: Int = 0,
    private val extraBufferCapacity: Int = 64,
    private val queueWhileInactive: Boolean = false
) {
    private val _sharedFlow = MutableSharedFlow<T>(
        replay = replay,
        extraBufferCapacity = extraBufferCapacity
    )

    // Guards the decision "is anyone collecting?" together with enqueue/drain, so an event can
    // neither be queued after the queue was drained nor emitted into a flow with no collector.
    private val lock = SynchronizedObject()
    private val pending = ArrayDeque<T>()

    val events: Flow<T> =
        _sharedFlow.asSharedFlow().onSubscription {
            // Runs after this collector is registered, i.e. once subscriptionCount > 0.
            val queued = synchronized(lock) { pending.toList().also { pending.clear() } }
            queued.forEach { emit(it) }
        }

    /**
     * Dispatches an event to the stream.
     * Returns true if it was delivered or queued for the next collector, false if dropped.
     */
    fun dispatch(event: T): Boolean =
        synchronized(lock) {
            if (queueWhileInactive && _sharedFlow.subscriptionCount.value == 0) {
                if (pending.size >= extraBufferCapacity) pending.removeFirst()
                pending.addLast(event)
                true
            } else {
                _sharedFlow.tryEmit(event)
            }
        }.also { success ->
            if (!success) {
                AppLogger.e("KRelay", "Failed to dispatch event: $event. Buffer is full.")
            }
        }

    /**
     * Clears the replay cache and any events still waiting for a collector.
     */
    fun clear() {
        synchronized(lock) { pending.clear() }
        _sharedFlow.resetReplayCache()
    }
}

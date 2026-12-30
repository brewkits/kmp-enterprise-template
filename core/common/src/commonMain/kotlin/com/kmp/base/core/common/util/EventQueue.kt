package com.kmp.base.core.common.util

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.sync.Semaphore

/**
 * One-shot events for a single collector at a time. Each event waits until a collector takes it,
 * and is handed over once.
 *
 * Not a `Channel`: a channel gives the element to the waiting collector before that collector is
 * dispatched, so cancelling it in between (a screen going away) loses the event
 * ([kotlinx.coroutines#2886](https://github.com/Kotlin/kotlinx.coroutines/issues/2886)). Here a
 * cancelled wait gives its permit back and the event is still in the queue for the next collector.
 * Between taking an event and calling the collector there is no suspension point.
 *
 * An event counts as delivered once the collector is called: if a handler suspends and is
 * cancelled halfway, the event is not repeated.
 *
 * When [capacity] events are waiting, the oldest is dropped to make room for a new one.
 */
class EventQueue<T : Any>(
    private val capacity: Int = 64
) {
    private val lock = SynchronizedObject()
    private val pending = ArrayDeque<T>()
    private var closed = false

    // One permit per waiting event, plus one once closed.
    private val available = Semaphore(permits = Int.MAX_VALUE, acquiredPermits = Int.MAX_VALUE)

    init {
        require(capacity > 0) { "capacity must be positive" }
    }

    /** Collecting ends when the queue is closed and empty. */
    val events: Flow<T> = object : Flow<T> {
        // Calls the collector directly: the flow { } builder checks for cancellation in emit(),
        // which would lose an event that is already out of the queue.
        override suspend fun collect(collector: FlowCollector<T>) {
            while (true) {
                collector.emit(next() ?: return)
            }
        }
    }

    /** Never suspends. Ignored once closed. */
    fun send(event: T) {
        synchronized(lock) {
            if (closed) return
            val full = pending.size >= capacity
            if (full) pending.removeFirst()
            pending.addLast(event)
            if (!full) available.release()
        }
    }

    /** Events already waiting are still delivered. */
    fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            available.release()
        }
    }

    /** The next event, or null once the queue is closed and empty. */
    private suspend fun next(): T? {
        // acquire() returns at once, without checking for cancellation, when an event is waiting.
        currentCoroutineContext().ensureActive()
        available.acquire()
        return synchronized(lock) {
            // Empty means closed: give the permit back so every collector ends.
            pending.removeFirstOrNull() ?: null.also { available.release() }
        }
    }
}

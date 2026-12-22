package com.kmp.base.core.common.mvi

import com.kmp.base.core.common.util.Relay
import kotlinx.coroutines.flow.Flow

/**
 * Global event bus for system-wide actions like Logout, Force Update, etc.
 * Accessible from any BaseMviViewModel.
 *
 * Uses [Relay] (KRelay) instead of raw MutableSharedFlow for:
 *  - Larger buffer (64 vs 1) → no dropped events under burst conditions.
 *  - Safe [tryEmit] with error logging when buffer is full.
 *  - Multi-cast: all active collectors receive the same event simultaneously.
 *  - Thread-safe without additional synchronization.
 *  - Queues events while nobody collects. The network layer raises [GlobalMviEvent.Logout]
 *    when the refresh token is rejected, which can happen before the UI subscribes or while
 *    it is gone (background work, activity destroyed). Dropping that event left the session
 *    cache saying "signed in" with no tokens, so every later call failed with 401.
 */
object GlobalMviEvents {
    private val _relay = Relay<GlobalMviEvent>(queueWhileInactive = true)
    val events: Flow<GlobalMviEvent> = _relay.events

    /**
     * Suspend-safe emit (delegates to [Relay.dispatch] which uses tryEmit).
     * Retained as suspend for source-compatible call sites that use `suspend fun emit(...)`.
     */
    suspend fun emit(event: GlobalMviEvent) {
        _relay.dispatch(event)
    }

    /**
     * Non-suspend variant for use in [CoroutineExceptionHandler] callbacks where
     * a suspend context is unavailable. Returns `false` if the buffer is full.
     */
    fun tryEmit(event: GlobalMviEvent): Boolean = _relay.dispatch(event)
}

sealed class GlobalMviEvent {
    data object Logout : GlobalMviEvent()

    data class ForceUpdate(
        val url: String
    ) : GlobalMviEvent()

    data class ShowSystemMessage(
        val message: String
    ) : GlobalMviEvent()
}

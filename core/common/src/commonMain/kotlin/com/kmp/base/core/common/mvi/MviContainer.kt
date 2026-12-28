package com.kmp.base.core.common.mvi

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * A generic scope for MVI operations within a single Intent.
 */
interface MviScope<STATE : Any, SIDE_EFFECT : Any> {
    /**
     * Updates the state using a reducer function.
     */
    suspend fun reduce(reducer: STATE.() -> STATE)

    /**
     * Emits a one-time side effect.
     */
    suspend fun postSideEffect(effect: SIDE_EFFECT)
}

/**
 * Interface that can be implemented by a State class to provide a "slimmed down"
 * version of itself for persistence (SavedStateHandle).
 *
 * This is used to solve the "Silent State Drop" and "Main Thread Jank" issues:
 * 1. It avoids serializing huge lists (which cause transaction overflows).
 * 2. It reduces the time spent on Json.encodeToString on the Main Thread.
 */
interface PartialSavableState<T : Any> {
    /**
     * Returns a version of the state that is safe to persist (no large lists, just IDs/metadata).
     */
    fun toSavableState(): T
}

/**
 * A generic contract for MVI (Model-View-Intent) pattern.
 */
interface MviContainer<STATE : Any, SIDE_EFFECT : Any> {
    val state: StateFlow<STATE>
    val sideEffect: Flow<SIDE_EFFECT>

    /**
     * Executes a block of code within an MVI intent.
     */
    fun execute(
        timeoutMs: Long? = null,
        onCancel: (suspend (Exception) -> Unit)? = null,
        block: suspend ExtendedMviScope<STATE, SIDE_EFFECT>.() -> Unit
    )
}

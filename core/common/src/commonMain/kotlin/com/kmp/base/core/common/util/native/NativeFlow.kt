package com.kmp.base.core.common.util.native

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach

/**
 * A wrapper for Kotlin Flow that provides a seamless experience for iOS (Swift).
 */
public open class NativeFlow<T>(
    private val origin: Flow<T>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Main
) : Flow<T> by origin {
    public fun subscribe(
        onEach: (T) -> Unit,
        onCompletion: (Throwable?) -> Unit
    ): NativeCancellable {
        val scope = CoroutineScope(SupervisorJob() + dispatcher)

        origin
            .onEach { onEach(it) }
            .onCompletion { throwable ->
                onCompletion(throwable)
                scope.cancel() // Auto-cleanup scope when flow completes
            }
            .launchIn(scope)

        return NativeCancellable {
            scope.cancel()
        }
    }
}

/**
 * Specifically for StateFlow to expose the 'value' property to Swift.
 */
public class NativeStateFlow<T>(
    private val origin: StateFlow<T>,
    dispatcher: CoroutineDispatcher = Dispatchers.Main
) : NativeFlow<T>(origin, dispatcher) {
    public val value: T get() = origin.value
}

public fun interface NativeCancellable {
    public fun cancel()
}

public fun <T> Flow<T>.asNativeFlow(): NativeFlow<T> = NativeFlow(this)

public fun <T> StateFlow<T>.asNativeStateFlow(): NativeStateFlow<T> = NativeStateFlow(this)

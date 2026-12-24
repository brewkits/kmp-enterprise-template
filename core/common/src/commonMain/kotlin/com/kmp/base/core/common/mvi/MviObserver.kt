package com.kmp.base.core.common.mvi

import com.kmp.base.core.logger.AppLogger

/**
 * Global Observer that logs MVI lifecycle events and state transitions.
 * Equivalent to Flutter's AppBlocObserver.
 */
interface MviObserver {
    fun onViewModelCreated(viewModelName: String)

    fun onViewModelCleared(viewModelName: String)

    fun onIntentExecuted(
        viewModelName: String,
        intentName: String
    )

    fun onStateChanged(
        viewModelName: String,
        previousState: Any,
        nextState: Any
    )

    fun onSideEffectDispatched(
        viewModelName: String,
        effect: Any
    )

    fun onError(
        viewModelName: String,
        error: Throwable
    )
}

/**
 * Default implementation of [MviObserver] that outputs to [AppLogger].
 */
object GlobalMviObserver : MviObserver {
    // Flag to toggle detailed state/intent logging (usually true only in Debug)
    var isDebugLoggingEnabled: Boolean = true

    /**
     * Where the demo's X-ray view reads events from. Null unless a showcase build installs one,
     * so every other build records nothing.
     */
    @kotlin.concurrent.Volatile
    var timeline: MviTimeline? = null

    private fun Any.typeName(): String = this::class.simpleName ?: "Unknown"

    override fun onViewModelCreated(viewModelName: String) {
        timeline?.record(viewModelName, MviEventKind.CREATED, "")
        AppLogger.d("MVI_OBSERVER", "🟢 [CREATE] $viewModelName")
    }

    override fun onViewModelCleared(viewModelName: String) {
        timeline?.record(viewModelName, MviEventKind.CLEARED, "")
        AppLogger.d("MVI_OBSERVER", "🔴 [CLOSE]  $viewModelName")
    }

    override fun onIntentExecuted(
        viewModelName: String,
        intentName: String
    ) {
        if (isDebugLoggingEnabled) {
            AppLogger.d("MVI_OBSERVER", "📨 [INTENT] $viewModelName\n   └─ $intentName")
        }
    }

    override fun onStateChanged(
        viewModelName: String,
        previousState: Any,
        nextState: Any
    ) {
        timeline?.record(viewModelName, MviEventKind.STATE, nextState.typeName())
        if (isDebugLoggingEnabled) {
            val prevClassName = previousState::class.simpleName ?: "Unknown"
            val nextClassName = nextState::class.simpleName ?: "Unknown"
            // If the state is a data class and has a toString(), it can be very noisy.
            // We just log the class names or a truncated version of the state.
            AppLogger.d("MVI_OBSERVER", "🔄 [CHANGE] $viewModelName\n   ├─ prev: $prevClassName\n   └─ next: $nextClassName")
        }
    }

    override fun onSideEffectDispatched(
        viewModelName: String,
        effect: Any
    ) {
        timeline?.record(viewModelName, MviEventKind.EFFECT, effect.typeName())
        if (isDebugLoggingEnabled) {
            AppLogger.d("MVI_OBSERVER", "⚡ [EFFECT] $viewModelName\n   └─ $effect")
        }
    }

    override fun onError(
        viewModelName: String,
        error: Throwable
    ) {
        timeline?.record(viewModelName, MviEventKind.ERROR, error.typeName())
        AppLogger.e("MVI_OBSERVER", "❌ [ERROR] in $viewModelName", error)
    }
}

package com.kmp.base.feature.market.api.model

sealed class WebSocketConnectionState {
    data object Connecting : WebSocketConnectionState()

    data object Connected : WebSocketConnectionState()

    data object Disconnected : WebSocketConnectionState()

    data class Reconnecting(
        val attemptNumber: Int,
        val delayMs: Long
    ) : WebSocketConnectionState()

    data class Error(
        val cause: Throwable
    ) : WebSocketConnectionState()
}

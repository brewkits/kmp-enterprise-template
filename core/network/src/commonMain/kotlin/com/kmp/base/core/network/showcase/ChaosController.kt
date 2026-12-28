package com.kmp.base.core.network.showcase

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update

/**
 * Faults the demo backend injects on request, so the real resilience code can be watched at
 * work: the connectivity fail-fast, retries with backoff, the circuit breaker and the
 * token refresh. Nothing here imitates a reaction: each fault only changes what the
 * in-process demo server answers (or whether the device reports a connection), and the
 * production code path handles it exactly as it would a real outage.
 */
data class ChaosState(
    /** The device reports no connection: requests fail fast in the connectivity plugin. */
    val offline: Boolean = false,
    /** Added to every demo-server response. */
    val extraLatencyMs: Long = 0L,
    /** Every non-auth endpoint answers 503 until switched off. */
    val serverErrors: Boolean = false,
    /** The next authenticated request answers 401, as if its access token had expired. */
    val expireNextToken: Boolean = false,
    /**
     * Every authenticated request answers 401 until the client refreshes its token, as when
     * the server revokes a session: requests already in flight all fail at once.
     */
    val sessionExpired: Boolean = false,
    /**
     * The next request is altered on its way to the server, after it was signed, as a
     * man-in-the-middle would. With request signing on, the server refuses it.
     */
    val tamperNextRequest: Boolean = false,
) {
    val isCalm: Boolean get() = this == ChaosState()
}

class ChaosController {
    private val _state = MutableStateFlow(ChaosState())
    val state: StateFlow<ChaosState> = _state.asStateFlow()

    fun setOffline(offline: Boolean) = _state.update { it.copy(offline = offline) }

    fun setExtraLatency(millis: Long) = _state.update { it.copy(extraLatencyMs = millis.coerceIn(0L, MAX_LATENCY_MS)) }

    fun setServerErrors(enabled: Boolean) = _state.update { it.copy(serverErrors = enabled) }

    fun expireNextToken() = _state.update { it.copy(expireNextToken = true) }

    fun expireSession() = _state.update { it.copy(sessionExpired = true) }

    fun tamperNextRequest() = _state.update { it.copy(tamperNextRequest = true) }

    /** Claims the pending tamper, if any: exactly one request is altered. */
    internal fun takeTamper(): Boolean = _state.getAndUpdate { it.copy(tamperNextRequest = false) }.tamperNextRequest

    /** A token refresh reached the server: the session is valid again. */
    internal fun renewSession() = _state.update { it.copy(sessionExpired = false) }

    fun reset() {
        _state.value = ChaosState()
    }

    /** Claims the pending token expiry, if any: exactly one request sees it. */
    internal fun takeTokenExpiry(): Boolean = _state.getAndUpdate { it.copy(expireNextToken = false) }.expireNextToken

    companion object {
        const val MAX_LATENCY_MS: Long = 10_000L
    }
}

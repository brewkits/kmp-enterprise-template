package com.kmp.base.core.network.showcase

import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.http.encodedPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.TimeSource

/**
 * One request as it left the device, after every plugin (trace id, idempotency key, retry,
 * HMAC signature, bearer token) had run. Holds facts only, never values: no header value,
 * query string or body is kept, so the inspector is safe to screenshot.
 */
data class NetworkEvent(
    val sequence: Long,
    val method: String,
    /** Path without query string. */
    val path: String,
    /** HTTP status, or null when the attempt failed before a response. */
    val status: Int?,
    val durationMs: Long,
    /** 0 for the first attempt, n for the n-th retry (from `X-Retry-Count`). */
    val retry: Int,
    /**
     * First eight characters of the random `X-Trace-ID`. A replay after a token refresh keeps
     * it; each retry of HttpRequestRetry gets a new one. Empty for the token client's calls.
     */
    val traceId: String,
    val authenticated: Boolean,
    val signed: Boolean,
    val idempotencyKey: Boolean,
    /** Simple class name of the failure, when there was no response. */
    val error: String? = null,
)

/** Keeps the most recent [capacity] requests for the in-app inspector. */
class NetworkInspector(
    private val capacity: Int = DEFAULT_CAPACITY
) {
    private val _events = MutableStateFlow<List<NetworkEvent>>(emptyList())
    val events: StateFlow<List<NetworkEvent>> = _events.asStateFlow()
    private var sequence = 0L

    internal fun record(event: (Long) -> NetworkEvent) {
        val next = event(++sequence)
        _events.update { current -> (listOf(next) + current).take(capacity) }
    }

    fun clear() {
        _events.value = emptyList()
    }

    companion object {
        const val DEFAULT_CAPACITY: Int = 100
    }
}

private const val TRACE_PREVIEW = 8

/**
 * Records every physical attempt. Installed last, it is the innermost `Send` interceptor, so
 * it sees each retry and each replay after a token refresh with the headers that were sent.
 */
internal fun networkInspectorPlugin(inspector: NetworkInspector) =
    createClientPlugin("ShowcaseNetworkInspector") {
        on(Send) { request ->
            val mark = TimeSource.Monotonic.markNow()
            try {
                val call = proceed(request)
                inspector.record { seq ->
                    request.toEvent(seq, mark.elapsedNow().inWholeMilliseconds, status = call.response.status.value)
                }
                call
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Throwable
            ) {
                inspector.record { seq ->
                    request.toEvent(seq, mark.elapsedNow().inWholeMilliseconds, error = e::class.simpleName ?: "Error")
                }
                throw e
            }
        }
    }

private fun HttpRequestBuilder.toEvent(
    sequence: Long,
    durationMs: Long,
    status: Int? = null,
    error: String? = null,
) = NetworkEvent(
    sequence = sequence,
    method = method.value,
    path = url.encodedPath,
    status = status,
    durationMs = durationMs,
    retry = headers["X-Retry-Count"]?.toIntOrNull() ?: 0,
    traceId = headers["X-Trace-ID"]?.take(TRACE_PREVIEW).orEmpty(),
    authenticated = headers.contains("Authorization"),
    signed = headers.contains("X-Signature"),
    idempotencyKey = headers.contains("X-Idempotency-Key"),
    error = error,
)

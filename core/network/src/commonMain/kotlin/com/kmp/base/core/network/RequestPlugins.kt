package com.kmp.base.core.network

import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.api.SendingRequest
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode

private const val MAX_RETRIES = 3

/** How long a GET waits for the network to come back, e.g. from Wi-Fi to mobile data. */
private const val HANDOFF_WAIT_MS = 1500L

private val RETRYABLE = setOf(
    HttpStatusCode.InternalServerError,
    HttpStatusCode.BadGateway,
    HttpStatusCode.ServiceUnavailable,
    HttpStatusCode.GatewayTimeout,
)

/**
 * Ktor client plugin that checks network connectivity before each request.
 *
 * If the device is offline, it throws [NoConnectivityException] immediately without
 * spending time on a TCP handshake or waiting for a timeout. This gives the UI a fast,
 * predictable signal to show an offline banner instead of a generic error after a 30-second wait.
 *
 * The [isConnected] lambda is injected by the caller — `core:network` cannot depend on
 * `core:common` (where `ConnectivityObserver` lives), so a lambda bridges the boundary
 * without introducing a circular module dependency.
 *
 * Usage in DI:
 * ```kotlin
 * single<NetworkClient> {
 *     NetworkClient(
 *         ...,
 *         connectivityChecker = { get<ConnectivityObserver>().isConnected.value }
 *     )
 * }
 * ```
 */
internal fun createConnectivityPlugin(isConnected: () -> Boolean) =
    createClientPlugin("ConnectivityCheck") {
        on(SendingRequest) { request, _ ->
            if (!isConnected()) {
                // TRANSIENT NETWORK HANDOFF: Wait 1500ms before failing.
                // We ONLY do this for GET requests. For time-sensitive mutations (POST/PUT trades),
                // we fail fast to let the UI react instantly rather than causing a 1500ms stutter.
                if (request.method == HttpMethod.Get) {
                    kotlinx.coroutines.delay(HANDOFF_WAIT_MS)
                }

                if (!isConnected()) {
                    throw NoConnectivityException()
                }
            }
        }
    }

// Inject a unique X-Trace-ID on every request so server logs can be correlated
// with client-side AppTrace spans using the same ID.
internal val TraceIdPlugin = createClientPlugin("TraceId") {
    on(SendingRequest) { request, _ ->
        if (request.headers["X-Trace-ID"] == null) {
            request.headers.append("X-Trace-ID", randomUUID())
        }
    }
}

// Add an X-Idempotency-Key to every mutating request (POST/PUT/PATCH/DELETE) that does
// not already carry one. The generated key is per request: it covers a resend of the
// same request (Ktor's Auth plugin replaying it after a token refresh), NOT a user
// tapping twice or retrying from the UI — those are new requests with new keys. For a
// duplicate-sensitive operation (payment, order), create the key once per logical
// operation, keep it across retries, and set the header yourself:
//     header("X-Idempotency-Key", operationId)
internal val IdempotencyKeyPlugin = createClientPlugin("IdempotencyKey") {
    val mutatingMethods = setOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch, HttpMethod.Delete)
    on(SendingRequest) { request, _ ->
        if (request.method in mutatingMethods && request.headers["X-Idempotency-Key"] == null) {
            request.headers.append("X-Idempotency-Key", randomUUID())
        }
    }
}

internal fun HttpClientConfig<*>.installRetries() {
    install(HttpRequestRetry) {
        // Only retry idempotent methods — never POST/PUT/PATCH/DELETE.
        // Auto-retrying non-idempotent requests risks duplicate transactions
        // (e.g. a POST /transfer that timed out may have already been committed).
        val idempotentMethods = setOf(HttpMethod.Get, HttpMethod.Head, HttpMethod.Options)

        retryIf(maxRetries = MAX_RETRIES) { request, response ->
            request.method in idempotentMethods &&
                response.status in RETRYABLE
        }
        retryOnExceptionIf(maxRetries = MAX_RETRIES) { request, cause ->
            request.method in idempotentMethods &&
                // Retrying these is pure latency. NoConnectivityException is raised by
                // ConnectivityPlugin *before* any socket work, and each retry re-enters
                // that plugin's 1500ms transient-network handoff: an offline GET took
                // 4 x 1500ms plus exponential backoff — about six seconds — to report a
                // condition already known at request time, defeating the plugin's own
                // "fail fast when offline" purpose.
                cause !is NoConnectivityException &&
                // The session is intact but the refresh endpoint is unhealthy; hammering
                // it does not help and the caller is told to retry later.
                cause !is TokenRefreshTransientException
        }
        exponentialDelay()
        modifyRequest { request ->
            // Must remove before appending — .append() stacks duplicate header values
            request.headers.remove("X-Retry-Count")
            request.headers.append("X-Retry-Count", retryCount.toString())
        }
    }
}

internal fun HttpClientConfig<*>.installTimeouts(timeouts: TimeoutConfig) {
    install(HttpTimeout) {
        requestTimeoutMillis = timeouts.requestTimeoutMillis
        connectTimeoutMillis = timeouts.connectTimeoutMillis
        socketTimeoutMillis = timeouts.socketTimeoutMillis
    }
}

internal fun HttpClientConfig<*>.installLogging(environment: Environment) {
    install(Logging) {
        level = if (environment.flavor == AppFlavor.PRODUCTION) LogLevel.INFO else LogLevel.ALL
        logger = SanitizedLogger()
    }
}

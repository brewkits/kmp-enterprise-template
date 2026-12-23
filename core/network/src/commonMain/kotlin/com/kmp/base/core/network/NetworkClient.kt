package com.kmp.base.core.network

import com.kmp.base.core.network.showcase.NetworkInspector
import com.kmp.base.core.network.showcase.networkInspectorPlugin
import io.ktor.http.Url
import io.ktor.client.statement.request
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.authProviders
import io.ktor.client.plugins.auth.providers.BearerAuthProvider
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.api.SendingRequest
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.http.HttpMethod
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import io.ktor.client.plugins.websocket.WebSockets
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.model.RefreshTokenRequest
import com.kmp.base.core.network.model.parseRefreshResponse
import io.ktor.client.statement.bodyAsText
import com.kmp.base.core.network.resilience.CircuitOpenException
import com.kmp.base.core.network.security.HmacPlugin

/**
 * Exception thrown by [ConnectivityPlugin] when a request is attempted without an active
 * network connection. Callers receive a typed exception instead of Ktor's cryptic
 * `ConnectException` or `UnknownHostException`.
 */
class NoConnectivityException(
    message: String = "No internet connection. Please check your network settings."
) : Exception(message)

/**
 * Thrown by [BaseRemoteDataSource.postMultipart] when [fileBytes] exceeds [limitBytes].
 * Use [BaseRemoteDataSource.postMultipartStreaming] for large files.
 */
class FileTooLargeException(
    sizeBytes: Long,
    limitBytes: Long,
) : Exception(
        "File size ${sizeBytes / (1024 * 1024)} MB exceeds the ${limitBytes / (1024 * 1024)} MB limit. " +
            "Compress the file before uploading or use postMultipartStreaming() for large files."
    )

/**
 * Thrown by [StandardRestTransformer] when the server returns a 2xx response with no `data`
 * field and no `error` field — an ambiguous contract violation that would silently produce
 * a null payload in calling code.
 */
class DataPayloadMissingException(
    httpStatus: Int
) : Exception(
        "Server returned HTTP $httpStatus with an empty data payload and no error field."
    )

/**
 * Thrown during token refresh when the refresh endpoint returns a transient server error
 * (5xx, 408, 429). Distinct from [TokenExpiredException]: the session is still valid,
 * the request should be retried when the network recovers — the user must NOT be logged out.
 */
class TokenRefreshTransientException(
    statusCode: Int
) : Exception(
        "Token refresh failed with transient error ($statusCode). " +
            "Session preserved — original request aborted. Retry when network recovers."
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
private fun createConnectivityPlugin(isConnected: () -> Boolean) =
    createClientPlugin("ConnectivityCheck") {
        on(io.ktor.client.plugins.api.SendingRequest) { request, _ ->
            if (!isConnected()) {
                // 🛡️ TRANSIENT NETWORK HANDOFF: Wait 1500ms before failing.
                // We ONLY do this for GET requests. For time-sensitive mutations (POST/PUT trades),
                // we fail fast to let the UI react instantly rather than causing a 1500ms stutter.
                if (request.method == io.ktor.http.HttpMethod.Get) {
                    kotlinx.coroutines.delay(1500L)
                }

                if (!isConnected()) {
                    throw NoConnectivityException()
                }
            }
        }
    }

/** HTTP 4xx. */
private val CLIENT_ERRORS = 400..499

// Every parameter is an independent collaborator supplied by Koin with an explicit name at the
// single call site, and the last three have defaults. Folding them into a config object would
// add indirection without removing any of the coupling.
@Suppress("LongParameterList")
class NetworkClient(
    private val environment: Environment,
    private val tokenProvider: TokenProvider,
    private val authConfig: AuthConfig,
    private val json: Json,
    private val engine: HttpClientEngine? = null,
    /**
     * Optional connectivity check. When provided, every request is pre-checked
     * for network availability and throws [NoConnectivityException] immediately
     * if offline — giving the UI a fast, typed signal rather than waiting for a timeout.
     *
     * Pass `null` (default) to disable the check, e.g. in unit tests or DEMO flavor.
     */
    private val connectivityChecker: (() -> Boolean)? = null,
    /**
     * Request/connect/socket timeouts applied to the main client. Defaults to the 15-second
     * [TimeoutConfig.DEFAULT] policy this module has always documented but never enforced.
     */
    private val timeoutConfig: TimeoutConfig = TimeoutConfig.DEFAULT,
    /** Device id used in the HMAC secret. Injectable because the platform lookup needs a device. */
    private val deviceIdProvider: suspend () -> String = { hashedDeviceIdentifier() },
    /** Records each request for the in-app inspector (DEMO and DEV only); null records nothing. */
    private val networkInspector: NetworkInspector? = null,
) {
    /**
     * 🛡️ RACE CONDITION GUARD: prevents multiple parallel 401 responses from each
     * triggering their own logout flow. Only the first caller that wins
     * the [logoutMutex] fires the logout — all others are silently ignored.
     *
     * Uses a simple Mutex + Boolean instead of AtomicBoolean because atomicfu is
     * not a dependency of :core:network. Reset to false when a new valid access
     * token is written via [TokenProvider.updateAccessToken].
     */
    private val logoutMutex = Mutex()
    private var isLoggingOut = false

    fun getEnvironment() = environment

    // 🚀 LRU Cache for custom Ktor clients (S3, CDN, 3rd party APIs)
    // Avoids instantiating hundreds of clients when contacting many external hosts.
    // Keeps a maximum of 10 instances in memory.
    private val customClientCache = LinkedHashMap<String, io.ktor.client.HttpClient>()
    private val cacheMutex = Mutex()

    suspend fun getCustomClient(customBaseUrl: String): io.ktor.client.HttpClient {
        return cacheMutex.withLock {
            val existing = customClientCache[customBaseUrl]
            if (existing != null) {
                // Manually move to the end to simulate LRU access order
                customClientCache.remove(customBaseUrl)
                customClientCache[customBaseUrl] = existing
                return@withLock existing
            }

            if (customClientCache.size >= 10) {
                val oldestKey = customClientCache.keys.first()
                customClientCache.remove(oldestKey)?.close()
            }

            val newClient = createHttpClient(environment, engine) {
                defaultRequest {
                    url(customBaseUrl)
                    header("Accept", "application/json")
                    header("Accept-Charset", "UTF-8")
                }
                install(ContentNegotiation) { json(json) }
                // Same timeout policy as the main client; without it a third-party host ran on
                // the engine defaults (10s OkHttp, 60s Darwin).
                install(io.ktor.client.plugins.HttpTimeout) {
                    requestTimeoutMillis = timeoutConfig.requestTimeoutMillis
                    connectTimeoutMillis = timeoutConfig.connectTimeoutMillis
                    socketTimeoutMillis = timeoutConfig.socketTimeoutMillis
                }
                install(Logging) {
                    level = if (environment.flavor == AppFlavor.PRODUCTION) LogLevel.INFO else LogLevel.ALL
                    logger = SanitizedLogger()
                }
            }
            customClientCache[customBaseUrl] = newClient
            newClient
        }
    }

    suspend fun clearCustomClientCache() {
        cacheMutex.withLock {
            customClientCache.values.forEach { client ->
                runCatching { client.close() }
            }
            customClientCache.clear()
            AppLogger.d("NetworkClient", "Cleared custom HttpClient cache.")
        }
    }

    /**
     * Drops the bearer tokens Ktor's Auth plugin has cached. `loadTokens` runs once and its result
     * is kept for the client's lifetime, so without this, the next user to sign in on the device
     * keeps sending the previous user's access token until a 401 forces a refresh. Call it
     * whenever the session changes (logout and login).
     */
    fun clearCachedAuthTokens() {
        client.authProviders.filterIsInstance<BearerAuthProvider>().forEach { it.clearToken() }
    }

    suspend fun resetLoggingOut() {
        logoutMutex.withLock { isLoggingOut = false }
    }

    private val apiHost: String get() = Url(environment.baseUrl).host

    // 🚩 BUG FIX: Separate client for refreshing tokens to prevent infinite 401 loops
    private val tokenClient = createHttpClient(environment, engine) {
        // Same signing and timeouts as the main client: a backend that enforces signatures would
        // otherwise reject every refresh and log the user out.
        if (environment.xApiKey.isNotBlank()) {
            install(HmacPlugin) {
                apiKey = environment.xApiKey
                deviceIdProvider = this@NetworkClient.deviceIdProvider
            }
        }
        install(io.ktor.client.plugins.HttpTimeout) {
            requestTimeoutMillis = timeoutConfig.requestTimeoutMillis
            connectTimeoutMillis = timeoutConfig.connectTimeoutMillis
            socketTimeoutMillis = timeoutConfig.socketTimeoutMillis
        }
        install(ContentNegotiation) {
            json(json)
        }
        install(Logging) {
            level = if (environment.flavor == AppFlavor.PRODUCTION) LogLevel.INFO else LogLevel.ALL
            logger = SanitizedLogger()
        }
        networkInspector?.let { install(networkInspectorPlugin(it)) }
    }

    val client = createHttpClient(environment, engine) {
        // BANKING-GRADE SECURITY: Enable Certificate Pinning if configured in environment
        // The implementation is platform-specific in Ktor engine (OkHttp/Darwin)
        configureClient()
    }

    private suspend fun persistRefreshedTokens(
        accessToken: String,
        rotatedRefreshToken: String?
    ) {
        try {
            if (rotatedRefreshToken != null) tokenProvider.updateRefreshToken(rotatedRefreshToken)
            tokenProvider.updateAccessToken(accessToken)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            AppLogger.e("NetworkClient", "Could not persist refreshed tokens; keeping them in memory", e)
        }
    }

    private fun HttpClientConfig<*>.configureClient() {
        defaultRequest {
            url(environment.baseUrl)
            header("Accept", "application/json")
            header("Accept-Charset", "UTF-8")
        }

        // Fast offline detection: fail immediately with a typed exception rather than
        // letting the TCP layer time out after 30+ seconds.
        connectivityChecker?.let { install(createConnectivityPlugin(it)) }

        // Inject a unique X-Trace-ID on every request so server logs can be correlated
        // with client-side AppTrace spans using the same ID.
        val tracePlugin = createClientPlugin("TraceId") {
            on(SendingRequest) { request, _ ->
                if (request.headers["X-Trace-ID"] == null) {
                    request.headers.append("X-Trace-ID", randomUUID())
                }
            }
        }
        install(tracePlugin)

        // Add an X-Idempotency-Key to every mutating request (POST/PUT/PATCH/DELETE) that does
        // not already carry one. The generated key is per request: it covers a resend of the
        // same request (Ktor's Auth plugin replaying it after a token refresh), NOT a user
        // tapping twice or retrying from the UI — those are new requests with new keys. For a
        // duplicate-sensitive operation (payment, order), create the key once per logical
        // operation, keep it across retries, and set the header yourself:
        //     header("X-Idempotency-Key", operationId)
        val idempotencyPlugin = createClientPlugin("IdempotencyKey") {
            val mutatingMethods = setOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch, HttpMethod.Delete)
            on(SendingRequest) { request, _ ->
                if (request.method in mutatingMethods && request.headers["X-Idempotency-Key"] == null) {
                    request.headers.append("X-Idempotency-Key", randomUUID())
                }
            }
        }
        install(idempotencyPlugin)

        install(HttpRequestRetry) {
            // Only retry idempotent methods — never POST/PUT/PATCH/DELETE.
            // Auto-retrying non-idempotent requests risks duplicate transactions
            // (e.g. a POST /transfer that timed out may have already been committed).
            val idempotentMethods = setOf(HttpMethod.Get, HttpMethod.Head, HttpMethod.Options)

            retryIf(maxRetries = 3) { request, response ->
                request.method in idempotentMethods &&
                    response.status.value in setOf(500, 502, 503, 504)
            }
            retryOnExceptionIf(maxRetries = 3) { request, cause ->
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

        // HMAC Request Signing — signs every outgoing request to prevent
        // replay attacks and parameter tampering. Only active when xApiKey
        // is configured (disabled in tests and DEMO flavor by default).
        //
        // Must be installed AFTER HttpRequestRetry: HttpSend interceptors registered earlier
        // wrap later ones, so a retry only re-enters interceptors installed after it. Installed
        // before, every retry was sent with the first attempt's nonce and timestamp, which a
        // server enforcing nonce uniqueness rejects.
        if (environment.xApiKey.isNotBlank()) {
            install(HmacPlugin) {
                apiKey = environment.xApiKey
                deviceIdProvider = this@NetworkClient.deviceIdProvider
            }
        }

        // TimeoutConfig has existed in this module since the beginning but was never installed,
        // so every request ran on the engine's own defaults (OkHttp: 10s connect/read/write;
        // Darwin: 60s) — neither matching the documented 15s policy nor consistent across
        // platforms. Installing it makes TimeoutConfig.DEFAULT actually mean something.
        install(io.ktor.client.plugins.HttpTimeout) {
            requestTimeoutMillis = timeoutConfig.requestTimeoutMillis
            connectTimeoutMillis = timeoutConfig.connectTimeoutMillis
            socketTimeoutMillis = timeoutConfig.socketTimeoutMillis
        }

        install(ContentNegotiation) {
            json(json)
        }

        install(WebSockets) {
            pingIntervalMillis = 20_000
        }

        install(Logging) {
            level = if (environment.flavor == AppFlavor.PRODUCTION) LogLevel.INFO else LogLevel.ALL
            logger = SanitizedLogger()
        }

        install(Auth) {
            bearer {
                loadTokens {
                    val token = tokenProvider.getAccessToken() ?: ""
                    val refreshToken = tokenProvider.getRefreshToken() ?: ""
                    if (token.isNotEmpty()) {
                        BearerTokens(token, refreshToken)
                    } else {
                        null
                    }
                }

                refreshTokens {
                    // A 401 from a foreign host says nothing about our session, and answering it
                    // would send our token there.
                    if (response.call.request.url.host != apiHost) return@refreshTokens null

                    val oldRefreshToken = tokenProvider.getRefreshToken() ?: ""
                    if (oldRefreshToken.isEmpty()) return@refreshTokens null

                    try {
                        // 🛡️ Guard against infinite refresh loops: If the refresh call itself returns 401,
                        // it means the refresh token is absolutely invalid.
                        val refreshUrl = environment.baseUrl.trimEnd('/') + "/" + environment.refreshTokenPath.trimStart('/')
                        val response = tokenClient.post(refreshUrl) {
                            setBody(RefreshTokenRequest(refreshToken = oldRefreshToken))
                            contentType(ContentType.Application.Json)
                        }

                        val status = response.status.value

                        // 1. Refresh Token expired or revoked (401/403) -> Fatal, force logout
                        if (status == 401 || status == 403) {
                            AppLogger.e("NetworkClient", "Refresh token invalid ($status) — forcing logout")
                            val shouldLogout = logoutMutex.withLock {
                                if (isLoggingOut) {
                                    false
                                } else {
                                    isLoggingOut = true
                                    true
                                }
                            }
                            if (shouldLogout) {
                                tokenProvider.clearTokens()
                                tokenProvider.notifyUnauthenticated()
                            } else {
                                AppLogger.w("NetworkClient", "Logout already in progress — skipping duplicate call")
                            }
                            return@refreshTokens null
                        }

                        // 2. Any other client error except 408/429 (400, 404, 422, ...) -> the
                        // refresh request itself is wrong or the token is unusable; retrying
                        // cannot fix it. Previously only 400 was handled here: a 404 from a
                        // misconfigured refresh path fell through to parsing, failed, and was
                        // reported as a transient 503, so the user saw "retry" forever.
                        if (status in CLIENT_ERRORS && status != 408 && status != 429) {
                            AppLogger.e("NetworkClient", "Refresh failed with $status — ending the session")
                            val shouldLogout = logoutMutex.withLock {
                                if (isLoggingOut) {
                                    false
                                } else {
                                    isLoggingOut = true
                                    true
                                }
                            }
                            if (shouldLogout) {
                                tokenProvider.clearTokens()
                                tokenProvider.notifyUnauthenticated()
                            }
                            return@refreshTokens null
                        }

                        // 3. Transient server/network error — session is still valid.
                        // Throwing here (instead of returning null) lets safeApiCallInternal
                        // normalize it as a network error, so the UI shows "retry" rather than
                        // kicking the user back to the login screen unjustly.
                        if (status >= 500 || status == 408 || status == 429) {
                            AppLogger.w("NetworkClient", "Transient error during refresh ($status) — preserving session, aborting request")
                            throw TokenRefreshTransientException(status)
                        }

                        val tokenBody = parseRefreshResponse(response.bodyAsText())
                        // Honour refresh-token rotation: a rotated token must be kept, or the
                        // next refresh presents a revoked one, takes a 401 and logs the user out.
                        // A backend that does not rotate sends no refresh_token.
                        //
                        // Refresh token first, and a storage failure only logged: the provider
                        // caches both in memory before persisting, so the session keeps working.
                        // Throwing here would report a successful refresh as transient and drop
                        // the rotated token — the next refresh would then end the session.
                        val effectiveRefreshToken = tokenBody.refreshToken ?: oldRefreshToken
                        persistRefreshedTokens(tokenBody.accessToken, tokenBody.refreshToken)

                        logoutMutex.withLock { isLoggingOut = false } // reset guard on success
                        BearerTokens(tokenBody.accessToken, effectiveRefreshToken)
                    } catch (e: Exception) {
                        if (e is TokenRefreshTransientException) throw e
                        if (e is kotlinx.coroutines.CancellationException) throw e

                        AppLogger.e("NetworkClient", "Token refresh failed with network/timeout exception", e)
                        throw TokenRefreshTransientException(503)
                    }
                }

                sendWithoutRequest { request ->
                    // Use AuthConfig to determine if the path is public
                    val url = request.url.build()
                    // Only our own backend gets the token proactively; a request to any other
                    // host made through this client must not carry the user's credentials.
                    url.host == apiHost && !authConfig.isPublicPath(url.encodedPath)
                }
            }
        }

        // Last on purpose: the innermost Send interceptor sees every physical attempt, retries
        // and post-refresh replays included, with the headers the other plugins added.
        networkInspector?.let { install(networkInspectorPlugin(it)) }
    }
}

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
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.http.HttpMethod
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import io.ktor.client.plugins.websocket.WebSockets
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.model.RefreshTokenRequest
import com.kmp.base.core.network.model.RevokeSessionRequest
import com.kmp.base.core.network.model.parseRefreshResponse
import io.ktor.client.statement.bodyAsText
import com.kmp.base.core.network.resilience.CircuitOpenException
import com.kmp.base.core.network.security.HmacPlugin

private const val MAX_CUSTOM_CLIENTS = 10
private const val WEBSOCKET_PING_MS = 20_000L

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
    fun getEnvironment() = environment

    /** What a request sent now would be told; true when no connectivity check is installed. */
    fun isOnline(): Boolean = connectivityChecker?.invoke() ?: true

    // LRU Cache for custom Ktor clients (S3, CDN, 3rd party APIs)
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

            if (customClientCache.size >= MAX_CUSTOM_CLIENTS) {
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
                installTimeouts(timeoutConfig)
                installLogging(environment)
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

    suspend fun resetLoggingOut() = sessionRefresher.reset()

    private val apiHost: String get() = Url(environment.baseUrl).host

    // Separate client for refreshing tokens to prevent infinite 401 loops
    private val tokenClient = createHttpClient(environment, engine) {
        // Same signing and timeouts as the main client: a backend that enforces signatures would
        // otherwise reject every refresh and log the user out.
        if (environment.xApiKey.isNotBlank()) {
            install(HmacPlugin) {
                apiKey = environment.xApiKey
                deviceIdProvider = this@NetworkClient.deviceIdProvider
            }
        }
        installTimeouts(timeoutConfig)
        install(ContentNegotiation) {
            json(json)
        }
        installLogging(environment)
        networkInspector?.let { install(networkInspectorPlugin(it)) }
    }

    private val sessionRefresher = SessionRefresher(environment, tokenProvider, tokenClient)

    val client = createHttpClient(environment, engine) {
        // BANKING-GRADE SECURITY: Enable Certificate Pinning if configured in environment
        // The implementation is platform-specific in Ktor engine (OkHttp/Darwin)
        configureClient()
    }

    /**
     * Asks the backend to revoke [refreshToken], so a signed-out session cannot be renewed by
     * anyone holding a copy. Best effort: false when offline or refused. Sent without a bearer
     * token, because the local ones are already gone by then.
     */
    suspend fun revokeSession(refreshToken: String): Boolean =
        try {
            val url = environment.baseUrl.trimEnd('/') + "/" + environment.logoutPath.trimStart('/')
            val response = tokenClient.post(url) {
                setBody(RevokeSessionRequest(refreshToken))
                contentType(ContentType.Application.Json)
            }
            response.status.isSuccess()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            AppLogger.w("NetworkClient", "Could not revoke the session on the server", e)
            false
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

        install(TraceIdPlugin)
        install(IdempotencyKeyPlugin)
        installRetries()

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
        installTimeouts(timeoutConfig)

        install(ContentNegotiation) {
            json(json)
        }

        install(WebSockets) {
            pingIntervalMillis = WEBSOCKET_PING_MS
        }

        installLogging(environment)

        installAuth()

        // Last on purpose: the innermost Send interceptor sees every physical attempt, retries
        // and post-refresh replays included, with the headers the other plugins added.
        networkInspector?.let { install(networkInspectorPlugin(it)) }
    }

    private fun HttpClientConfig<*>.installAuth() {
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
                    if (response.call.request.url.host == apiHost) sessionRefresher.refresh() else null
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
    }
}

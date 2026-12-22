@file:OptIn(ExperimentalAtomicApi::class)

package com.kmp.base.core.network

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NetworkResilienceTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val environment = Environment.DEMO

    private class FakeTokenProvider(
        var accessToken: String? = "token",
        var refreshToken: String? = "refresh",
    ) : TokenProvider {
        var clearCalled = false
        var notifyCalled = false
        var refreshCallCount = 0

        override suspend fun getAccessToken() = accessToken

        override suspend fun getRefreshToken() = refreshToken

        override suspend fun updateAccessToken(token: String) {
            accessToken = token
        }

        override suspend fun updateRefreshToken(newToken: String) {
            refreshToken = newToken
        }

        override suspend fun clearTokens() {
            clearCalled = true
        }

        override suspend fun notifyUnauthenticated() {
            notifyCalled = true
        }
    }

    // ── 1. POST request is never retried even on 500 ─────────────────────────

    @Test
    fun `POST request is not retried on 500`() =
        runTest {
            val callCount = AtomicInt(0)
            val engine = MockEngine {
                callCount.incrementAndFetch()
                respond("", HttpStatusCode.InternalServerError)
            }
            val client = NetworkClient(environment, FakeTokenProvider(), AuthConfig.EMPTY, json, engine)

            try {
                client.client.post("/data") { setBody("{}") }
            } catch (_: Exception) {
            }

            assertEquals(1, callCount.load(), "POST must never be retried — risk of duplicate transactions")
        }

    // ── 2. GET retries up to maxRetries then succeeds ────────────────────────

    @Test
    fun `GET retries on 503 and succeeds on last attempt`() =
        runTest {
            val callCount = AtomicInt(0)
            val engine = MockEngine {
                callCount.incrementAndFetch()
                if (callCount.load() < 4) {
                    respond("", HttpStatusCode.ServiceUnavailable)
                } else {
                    respond("ok", HttpStatusCode.OK)
                }
            }
            val client = NetworkClient(environment, FakeTokenProvider(), AuthConfig.EMPTY, json, engine)

            val response = client.client.get("/data")

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(4, callCount.load(), "Should have made 3 retries + 1 successful attempt")
        }

    // ── 3. Connectivity check rejects request when offline ───────────────────

    @Test
    fun `request is rejected immediately when offline`() =
        runTest {
            var connected = false
            val engine = MockEngine { respond("") }
            val client = NetworkClient(
                environment,
                FakeTokenProvider(),
                AuthConfig.EMPTY,
                json,
                engine,
                connectivityChecker = { connected }
            )

            var threw = false
            try {
                client.client.get("/")
            } catch (e: NoConnectivityException) {
                threw = true
            }

            assertTrue(threw, "Expected NoConnectivityException when offline")
        }

    // ── 4. Refresh token 401 triggers logout, not infinite retry ────────────

    @Test
    fun `refresh token 401 forces logout`() =
        runTest {
            val tokenProvider = FakeTokenProvider()
            val engine = MockEngine {
                respond("", HttpStatusCode.Unauthorized, headersOf(HttpHeaders.WWWAuthenticate, "Bearer"))
            }
            val client = NetworkClient(environment, tokenProvider, AuthConfig.EMPTY, json, engine)

            try {
                client.client.get("/secure")
            } catch (_: Exception) {
            }

            assertTrue(tokenProvider.clearCalled, "clearTokens must be called after refresh 401")
            assertTrue(tokenProvider.notifyCalled, "notifyUnauthenticated must be called after refresh 401")
        }

    // ── 5. Concurrent 401s produce at most one refresh call ─────────────────

    @Test
    fun `concurrent 401s trigger only one refresh`() =
        runTest {
            val tokenProvider = FakeTokenProvider()
            val refreshCount = AtomicInt(0)

            val engine = MockEngine { request ->
                val path = request.url.pathSegments.last()
                if (path == "refresh") {
                    refreshCount.incrementAndFetch()
                    respond(
                        json.encodeToString(
                            com.kmp.base.core.network.model.RefreshTokenResponse
                                .serializer(),
                            com.kmp.base.core.network.model
                                .RefreshTokenResponse("new_token")
                        ),
                        HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, "application/json")
                    )
                } else {
                    val auth = request.headers[HttpHeaders.Authorization]
                    if (auth == "Bearer new_token") {
                        respond("ok")
                    } else {
                        respond("", HttpStatusCode.Unauthorized, headersOf(HttpHeaders.WWWAuthenticate, "Bearer"))
                    }
                }
            }
            val client = NetworkClient(environment, tokenProvider, AuthConfig.EMPTY, json, engine)

            val jobs = (1..3).map {
                launch {
                    try {
                        client.client.get("/secure$it")
                    } catch (_: Exception) {
                    }
                }
            }
            jobs.forEach { it.join() }

            val refreshes = refreshCount.load()
            assertTrue(refreshes <= 1, "Expected at most 1 refresh call, got $refreshes (Mutex should serialize them)")
        }

    // ── 6. 429 with Retry-After is handled without logout ────────────────────

    @Test
    fun `429 on token refresh is transient and does not logout`() =
        runTest {
            val tokenProvider = FakeTokenProvider()
            val engine = MockEngine { request ->
                val path = request.url.pathSegments.last()
                if (path == "refresh") {
                    respond("", HttpStatusCode.TooManyRequests)
                } else {
                    respond("", HttpStatusCode.Unauthorized, headersOf(HttpHeaders.WWWAuthenticate, "Bearer"))
                }
            }
            val client = NetworkClient(environment, tokenProvider, AuthConfig.EMPTY, json, engine)

            try {
                client.client.get("/secure")
            } catch (_: Exception) {
            }

            // 429 is a transient error — must NOT clear tokens or notify unauthenticated
            assertTrue(!tokenProvider.clearCalled, "clearTokens must NOT be called on 429 (transient error)")
            assertTrue(!tokenProvider.notifyCalled, "notifyUnauthenticated must NOT be called on 429")
        }

    @Test
    fun `refresh 404 ends the session instead of being reported as transient`() =
        runTest {
            val tokenProvider = FakeTokenProvider()
            val engine = MockEngine { request ->
                if (request.url.encodedPath.endsWith(environment.refreshTokenPath)) {
                    respond("", HttpStatusCode.NotFound)
                } else {
                    respond("", HttpStatusCode.Unauthorized, headersOf(HttpHeaders.WWWAuthenticate, "Bearer"))
                }
            }
            val client = NetworkClient(environment, tokenProvider, AuthConfig.EMPTY, json, engine)

            try {
                client.client.get("/secure")
            } catch (_: Exception) {
            }

            assertTrue(tokenProvider.clearCalled, "a 404 from the refresh endpoint cannot be fixed by retrying")
            assertTrue(tokenProvider.notifyCalled)
        }
}

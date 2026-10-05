package com.kmp.base.core.network

import io.ktor.client.call.body
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import com.kmp.base.core.network.model.RefreshTokenResponse

class NetworkClientTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val environment = Environment.DEMO

    private class FakeTokenProvider : TokenProvider {
        var accessToken: String? = "initial_token"
        var refreshToken: String? = "initial_refresh"
        var clearCalled = false
        var notifyCalled = false

        override suspend fun getAccessToken(): String? = accessToken

        override suspend fun getRefreshToken(): String? = refreshToken

        override suspend fun updateAccessToken(token: String) {
            accessToken = token
        }

        override suspend fun updateRefreshToken(newToken: String) {
            refreshToken = newToken
        }

        override suspend fun clearTokens() {
            println("DEBUG: clearTokens called")
            clearCalled = true
        }

        override suspend fun notifyUnauthenticated() {
            println("DEBUG: notifyUnauthenticated called")
            notifyCalled = true
        }
    }

    @Test
    fun `connectivity check throws NoConnectivityException when offline`() =
        runTest {
            var isConnected = true
            val mockEngine = MockEngine { respond("") }
            val client = NetworkClient(
                environment,
                FakeTokenProvider(),
                AuthConfig.EMPTY,
                json,
                mockEngine,
                connectivityChecker = { isConnected }
            )

            // Online works
            client.client.get("/")

            // Offline fails immediately
            isConnected = false
            assertFailsWith<NoConnectivityException> {
                client.client.get("/")
            }
        }

    @Test
    fun `retry policy only applies to idempotent methods`() =
        runTest {
            var attemptCount = 0
            val mockEngine = MockEngine {
                attemptCount++
                respond("", HttpStatusCode.InternalServerError)
            }

            val client = NetworkClient(environment, FakeTokenProvider(), AuthConfig.EMPTY, json, mockEngine)

            // GET should retry (default 3 retries + 1 initial = 4 total)
            try {
                client.client.get("/")
            } catch (e: Exception) {
            }
            assertEquals(4, attemptCount)

            // POST should NOT retry (only 1 attempt)
            attemptCount = 0
            try {
                client.client.post("/") { setBody("{}") }
            } catch (e: Exception) {
            }
            assertEquals(1, attemptCount)
        }

    @Test
    fun `token refresh handles 401 correctly`() =
        runTest {
            val tokenProvider = FakeTokenProvider()
            var refreshCalled = false

            val mockEngine = MockEngine { request ->
                println("DEBUG: Request to ${request.url.encodedPath} with Auth: ${request.headers[HttpHeaders.Authorization]}")
                if (request.url.pathSegments.last() == "refresh") {
                    println("DEBUG: Refresh called")
                    refreshCalled = true
                    respond(
                        json.encodeToString(RefreshTokenResponse.serializer(), RefreshTokenResponse("new_token")),
                        HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                    )
                } else {
                    val authHeader = request.headers[HttpHeaders.Authorization]
                    if (authHeader == "Bearer initial_token") {
                        println("DEBUG: Returning 401 for initial_token")
                        respond(
                            "",
                            HttpStatusCode.Unauthorized,
                            headersOf(HttpHeaders.WWWAuthenticate, "Bearer realm=\"Ktor\"")
                        )
                    } else if (authHeader == "Bearer new_token") {
                        println("DEBUG: Returning 200 for new_token")
                        respond("success")
                    } else {
                        println("DEBUG: Returning 401 for no token")
                        respond(
                            "",
                            HttpStatusCode.Unauthorized,
                            headersOf(HttpHeaders.WWWAuthenticate, "Bearer realm=\"Ktor\"")
                        )
                    }
                }
            }

            val client = NetworkClient(environment, tokenProvider, AuthConfig.EMPTY, json, mockEngine)

            val response = client.client.get("/data")
            assertEquals("success", response.body<String>())
            assertTrue(refreshCalled)
            assertEquals("new_token", tokenProvider.accessToken)
        }

    @Test
    fun `failed token refresh triggers logout`() =
        runTest {
            val tokenProvider = FakeTokenProvider()

            val mockEngine = MockEngine { request ->
                respond(
                    "",
                    HttpStatusCode.Unauthorized,
                    headersOf(HttpHeaders.WWWAuthenticate, "Bearer")
                )
            }

            val client = NetworkClient(environment, tokenProvider, AuthConfig.EMPTY, json, mockEngine)

            try {
                client.client.get("/data")
            } catch (e: Exception) {
            }

            assertTrue(tokenProvider.clearCalled)
            assertTrue(tokenProvider.notifyCalled)
        }

    @Test
    fun `transient refresh error preserves session and does not log out user`() =
        runTest {
            val tokenProvider = FakeTokenProvider()

            val mockEngine = MockEngine { request ->
                // Both the API call and the refresh call hit this mock.
                // The refresh endpoint path ends with the configured refreshTokenPath.
                val path = request.url.encodedPath
                if (path.contains("refresh")) {
                    // Simulate a transient 503 from the refresh endpoint
                    respond("", HttpStatusCode.ServiceUnavailable)
                } else {
                    // Initial API call returns 401, triggering the refresh flow
                    respond(
                        "",
                        HttpStatusCode.Unauthorized,
                        headersOf(HttpHeaders.WWWAuthenticate, "Bearer realm=\"Ktor\"")
                    )
                }
            }

            val client = NetworkClient(environment, tokenProvider, AuthConfig.EMPTY, json, mockEngine)

            try {
                client.client.get("/data")
            } catch (e: Exception) {
                // Request fails — that's expected. We only care that the session was preserved.
            }

            // Critical invariant: transient server errors must NOT log the user out.
            assertFalse(tokenProvider.clearCalled, "clearTokens must not be called for transient errors")
            assertFalse(tokenProvider.notifyCalled, "notifyUnauthenticated must not be called for transient errors")
        }

    private fun assertTrue(
        condition: Boolean,
        message: String = ""
    ) {
        if (!condition) throw AssertionError(message)
    }

    private fun assertFalse(
        condition: Boolean,
        message: String = ""
    ) {
        if (condition) throw AssertionError(message)
    }

    @Test
    fun `after logout and a new login requests carry the new user's token`() =
        runTest {
            val sentTokens = mutableListOf<String?>()
            val mockEngine = MockEngine { request ->
                sentTokens += request.headers[HttpHeaders.Authorization]
                respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
            val tokens = FakeTokenProvider().apply { accessToken = "token-user-A" }
            val client = NetworkClient(environment, tokens, AuthConfig.EMPTY, json, mockEngine)

            client.client.get("/me")

            // User A logs out, user B logs in on the same device.
            tokens.accessToken = null
            client.clearCachedAuthTokens()
            tokens.accessToken = "token-user-B"
            client.client.get("/me")

            assertEquals(listOf<String?>("Bearer token-user-A", "Bearer token-user-B"), sentTokens)
        }

    @Test
    fun `NetworkClient signs every retry with a fresh nonce`() =
        runTest {
            val nonces = mutableListOf<String?>()
            val mockEngine = MockEngine { request ->
                nonces += request.headers["X-Nonce"]
                val status = if (nonces.size == 1) HttpStatusCode.InternalServerError else HttpStatusCode.OK
                respond("{}", status)
            }
            val signedEnv = environment.copy(xApiKey = "test-key")
            val client = NetworkClient(
                signedEnv,
                FakeTokenProvider(),
                AuthConfig.EMPTY,
                json,
                mockEngine,
                deviceIdProvider = { "test-device" }
            )

            client.client.get("/profile")

            assertEquals(2, nonces.size)
            assertEquals(2, nonces.filterNotNull().toSet().size, "retry was not re-signed: $nonces")
        }
}

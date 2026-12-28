package com.kmp.base.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class IdempotencyTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val environment = Environment.DEMO

    @Test
    internal fun `POST request automatically includes X-Idempotency-Key header`() =
        runTest {
            var capturedKey: String? = null

            val engine = MockEngine { request ->
                capturedKey = request.headers["X-Idempotency-Key"]
                respond("{}", HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
            }

            val client = NetworkClient(environment, FakeTokenProvider(), AuthConfig.EMPTY, json, engine)
            try {
                client.client.post("/data") { setBody("{}") }
            } catch (_: Exception) {
            }

            assertNotNull(capturedKey, "POST must include X-Idempotency-Key header")
            assertTrue(capturedKey!!.isNotBlank(), "X-Idempotency-Key must be a non-blank UUID")
        }

    private class FakeTokenProvider : TokenProvider {
        override suspend fun getAccessToken() = "token"

        override suspend fun getRefreshToken() = "refresh"

        override suspend fun updateAccessToken(token: String) = Unit

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }
}

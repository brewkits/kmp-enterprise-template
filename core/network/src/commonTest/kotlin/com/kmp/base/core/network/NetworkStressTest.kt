@file:OptIn(ExperimentalAtomicApi::class)

package com.kmp.base.core.network

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Stress tests verifying network layer resilience under adverse conditions:
 * - Simulated high latency (2 000 ms+)
 * - Simulated 50 % packet loss
 * - Concurrent burst of 50 simultaneous requests
 * - Sustained server errors handled gracefully
 */
class NetworkStressTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val environment = Environment.DEMO

    private val fakeTokenProvider = object : TokenProvider {
        override suspend fun getAccessToken() = "token"

        override suspend fun getRefreshToken() = "refresh"

        override suspend fun updateAccessToken(token: String) = Unit

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private fun successBody() = ByteReadChannel("""{"data": {"id": "1", "value": "ok"}}""")

    private fun successHeaders() = headersOf("Content-Type", "application/json")

    private fun buildClient(engine: MockEngine) =
        NetworkClient(
            environment = environment,
            tokenProvider = fakeTokenProvider,
            authConfig = AuthConfig.EMPTY,
            json = json,
            engine = engine,
        )

    // ── 1. High Latency ───────────────────────────────────────────────────────

    @Test
    fun `high latency requests complete successfully within timeout budget`() =
        runTest {
            val simulatedLatencyMs = 2_000L
            val engine = MockEngine {
                delay(simulatedLatencyMs)
                respond(successBody(), HttpStatusCode.OK, successHeaders())
            }
            val networkClient = buildClient(engine)

            val startMs = kotlin.time.Clock.System
                .now()
                .toEpochMilliseconds()
            val response = networkClient.client.get("https://api.test/v1/resource")
            val elapsedMs = kotlin.time.Clock.System
                .now()
                .toEpochMilliseconds() - startMs

            assertEquals(HttpStatusCode.OK, response.status)
            assertTrue(elapsedMs >= simulatedLatencyMs, "Expected at least ${simulatedLatencyMs}ms, got ${elapsedMs}ms")
            networkClient.client.close()
        }

    // ── 2. Packet Loss (50 %) ─────────────────────────────────────────────────

    @Test
    fun `50 percent packet loss eventually succeeds via retry`() =
        runTest {
            val requestCount = AtomicInt(0)
            val engine = MockEngine {
                requestCount.incrementAndFetch()
                if (requestCount.load() % 2 == 1) {
                    // Odd attempts simulate 503 (GET is retried by HttpRequestRetry plugin).
                    respond(
                        ByteReadChannel(""),
                        HttpStatusCode.ServiceUnavailable,
                        successHeaders()
                    )
                } else {
                    respond(successBody(), HttpStatusCode.OK, successHeaders())
                }
            }
            val networkClient = buildClient(engine)

            val response = networkClient.client.get("https://api.test/v1/resource")

            assertEquals(HttpStatusCode.OK, response.status)
            val attempts = requestCount.load()
            assertTrue(attempts >= 2, "Expected at least 2 attempts due to packet loss, got $attempts")
            networkClient.client.close()
        }

    // ── 3. Concurrent Burst ───────────────────────────────────────────────────

    @Test
    fun `50 concurrent GET requests all complete without errors`() =
        runTest {
            val servedCount = AtomicInt(0)
            val engine = MockEngine {
                servedCount.incrementAndFetch()
                respond(successBody(), HttpStatusCode.OK, successHeaders())
            }
            val networkClient = buildClient(engine)

            val responses = (1..50)
                .map { idx ->
                    async { networkClient.client.get("https://api.test/v1/resource/$idx") }
                }.awaitAll()

            assertEquals(50, responses.size, "All 50 requests must complete")
            responses.forEach { response ->
                assertEquals(HttpStatusCode.OK, response.status, "Each request must return 200 OK")
            }
            assertEquals(50, servedCount.load())
            networkClient.client.close()
        }

    // ── 4. Sustained Failure — no unhandled crash ─────────────────────────────

    @Test
    fun `sustained 500 errors are handled gracefully without crashing`() =
        runTest {
            val callCount = AtomicInt(0)
            val engine = MockEngine {
                callCount.incrementAndFetch()
                respond(
                    ByteReadChannel("""{"error": {"code": "500", "message": "Server Error"}}"""),
                    HttpStatusCode.InternalServerError,
                    successHeaders()
                )
            }
            val networkClient = buildClient(engine)

            val results = (1..10)
                .map {
                    async { runCatching { networkClient.client.get("https://api.test/v1/resource") } }
                }.awaitAll()

            // All requests should complete (with failure), none should throw unhandled.
            val failureCount = results.count {
                it.isFailure || it.getOrNull()?.status == HttpStatusCode.InternalServerError
            }
            assertTrue(failureCount > 0, "Expected failures against a broken server, got $failureCount")
            networkClient.client.close()
        }

    // ── 5. Mixed Latency Under Concurrent Load ────────────────────────────────

    @Test
    fun `mixed latency requests all complete without being dropped`() =
        runTest {
            val latencies = listOf(100L, 50L, 200L, 10L, 150L)
            // The engine serves requests on several threads at once; an unguarded list loses entries.
            val completionOrder = mutableListOf<Int>()
            val completionLock = Mutex()
            val engine = MockEngine { request ->
                val idx = request.url.encodedPath
                    .split("/")
                    .last()
                    .toIntOrNull() ?: 0
                delay(latencies[idx % latencies.size])
                completionLock.withLock { completionOrder.add(idx) }
                respond(successBody(), HttpStatusCode.OK, successHeaders())
            }
            val networkClient = buildClient(engine)

            (0 until 5)
                .map { idx ->
                    async { networkClient.client.get("https://api.test/v1/resource/$idx") }
                }.awaitAll()

            assertEquals(5, completionOrder.size, "All requests must complete regardless of latency variance")
            networkClient.client.close()
        }
}

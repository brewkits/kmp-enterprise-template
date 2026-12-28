@file:OptIn(ExperimentalAtomicApi::class)

package com.kmp.base.core.network

import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.resilience.CircuitBreaker

@Serializable
data class TestResponse(
    val id: Int,
    val name: String
)

class TestRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    circuitBreaker: CircuitBreaker? = null
) : BaseRemoteDataSource(networkClient, errorNormalizer, circuitBreaker = circuitBreaker) {
    suspend fun fetchDeduped(key: String = "GET /test") = deduplicatedGet<TestResponse>(key) { getRaw("/test") }
}

class BaseRemoteDataSourceTest {
    private val jsonSerializer = Json { ignoreUnknownKeys = true }

    private val mockErrorNormalizer = object : ErrorNormalizer {
        override fun normalize(
            httpStatusCode: Int?,
            apiError: ApiError?,
            throwable: Throwable?
        ): ApiError = apiError ?: ApiError(code = httpStatusCode?.toString(), messageKey = "normalized_error")
    }

    private val mockTokenProvider = object : TokenProvider {
        override suspend fun getAccessToken(): String? = null

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken(): String? = null

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private fun createDataSource(
        status: HttpStatusCode,
        content: String
    ): TestRemoteDataSource {
        val mockEngine = MockEngine { request ->
            respond(
                content = content,
                status = status,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
            )
        }

        val networkClient = NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = mockTokenProvider,
            authConfig = AuthConfig.EMPTY,
            json = jsonSerializer,
            engine = mockEngine
        )

        return TestRemoteDataSource(networkClient, mockErrorNormalizer)
    }

    @Test
    fun `getRaw returns success when server responds with 200`() =
        runTest {
            val dataSource = createDataSource(HttpStatusCode.OK, """{"id": 1, "name": "Test"}""")

            val result = dataSource.getRaw<TestResponse>("/test")

            assertTrue(result is NetworkResult.Success)
            assertEquals(1, (result as NetworkResult.Success).data?.id)
            assertEquals("Test", result.data?.name)
        }

    @Test
    fun `getRaw returns error when server responds with 500`() =
        runTest {
            val dataSource = createDataSource(HttpStatusCode.InternalServerError, "Internal Server Error")

            val result = dataSource.getRaw<TestResponse>("/test")

            assertTrue(result is NetworkResult.Error)
            assertEquals(500, (result as NetworkResult.Error).code)
        }

    @Test
    fun `safeApiCall handles wrapped ApiResponse correctly`() =
        runTest {
            val dataSource = createDataSource(
                HttpStatusCode.OK,
                """{"data": {"id": 1, "name": "Test"}, "error": null}""",
            )

            val result = dataSource.get<TestResponse>("/test")

            assertTrue(result is NetworkResult.Success)
            assertEquals(1, (result as NetworkResult.Success).data?.id)
        }

    @Test
    fun `safeApiCall handles wrapped ApiError correctly`() =
        runTest {
            val dataSource = createDataSource(
                HttpStatusCode.OK,
                """{"data": null, "error": {"code": "ERR_1", "messageKey": "fail"}}""",
            )

            val result = dataSource.get<TestResponse>("/test")

            assertTrue(result is NetworkResult.Error)
            assertEquals("ERR_1", (result as NetworkResult.Error).apiError?.code)
        }

    // ── Circuit Breaker integration ───────────────────────────────────────────

    @Test
    fun `open circuit breaker returns error without hitting the network`() =
        runTest {
            val networkCallCount = AtomicInt(0)
            val mockEngine = MockEngine {
                networkCallCount.incrementAndFetch()
                respond(
                    """{"id": 1, "name": "ok"}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
            val networkClient = NetworkClient(
                environment = Environment.DEMO,
                tokenProvider = mockTokenProvider,
                authConfig = AuthConfig.EMPTY,
                json = jsonSerializer,
                engine = mockEngine
            )
            val cb = CircuitBreaker("test-open", failureThreshold = 1, resetTimeoutMs = 60_000)
            // Trip the breaker manually
            repeat(1) { runCatching { cb.execute<Unit> { error("boom") } } }

            val dataSource = TestRemoteDataSource(networkClient, mockErrorNormalizer, cb)
            val result = dataSource.getRaw<TestResponse>("/test")

            assertTrue(result is NetworkResult.Error, "Open circuit should return error")
            assertEquals(0, networkCallCount.load(), "No network call should be made when circuit is OPEN")
        }

    @Test
    fun `closed circuit breaker passes requests through normally`() =
        runTest {
            val networkCallCount = AtomicInt(0)
            val mockEngine = MockEngine {
                networkCallCount.incrementAndFetch()
                respond(
                    """{"id": 42, "name": "pass"}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
            val networkClient = NetworkClient(
                environment = Environment.DEMO,
                tokenProvider = mockTokenProvider,
                authConfig = AuthConfig.EMPTY,
                json = jsonSerializer,
                engine = mockEngine
            )
            val cb = CircuitBreaker("test-closed", failureThreshold = 5, resetTimeoutMs = 60_000)
            val dataSource = TestRemoteDataSource(networkClient, mockErrorNormalizer, cb)

            val result = dataSource.getRaw<TestResponse>("/test")

            assertTrue(result is NetworkResult.Success, "Closed circuit should pass requests through")
            assertEquals(1, networkCallCount.load())
        }

    // ── Request deduplication — race condition regression ─────────────────────

    @Test
    fun `deduplicatedGet - 10 concurrent callers produce exactly 1 HTTP call`() =
        runTest {
            val callCount = AtomicInt(0)
            val gate = Mutex(locked = true) // holds all mock responses until unlocked
            val mockEngine = MockEngine { _ ->
                callCount.incrementAndFetch()
                gate.withLock { } // suspend until gate is opened
                respond(
                    content = """{"id": 99, "name": "deduped"}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
            val networkClient = NetworkClient(
                environment = Environment.DEMO,
                tokenProvider = mockTokenProvider,
                authConfig = AuthConfig.EMPTY,
                json = jsonSerializer,
                engine = mockEngine
            )
            val dataSource = TestRemoteDataSource(networkClient, mockErrorNormalizer)

            // Launch 10 concurrent callers — all should share the same in-flight Deferred
            val jobs = (1..10).map { async { dataSource.fetchDeduped("GET /test") } }

            // Opening the gate before every caller had joined let the first request finish (and
            // leave the in-flight map) while later callers were still on their way, so they made
            // a second call: a race only a loaded CI runner lost. Run the callers up to their
            // await, and wait for the single request to reach the engine, before releasing it.
            testScheduler.runCurrent()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                kotlinx.coroutines.withTimeout(5_000) {
                    while (callCount.load() < 1) kotlinx.coroutines.delay(5)
                }
            }
            gate.unlock()

            val results = jobs.awaitAll()

            assertEquals(1, callCount.load(), "Exactly 1 HTTP request must be made for 10 concurrent callers")
            results.forEach { result ->
                assertTrue(result is NetworkResult.Success, "Every caller must receive a Success result")
                assertEquals(99, (result as NetworkResult.Success).data?.id)
            }
        }

    @Test
    fun `deduplicatedGet - sequential calls after completion make separate HTTP calls`() =
        runTest {
            val callCount = AtomicInt(0)
            val mockEngine = MockEngine { _ ->
                callCount.incrementAndFetch()
                respond(
                    """{"id": ${callCount.load()}, "name": "call-${callCount.load()}"}""",
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
            val networkClient = NetworkClient(
                environment = Environment.DEMO,
                tokenProvider = mockTokenProvider,
                authConfig = AuthConfig.EMPTY,
                json = jsonSerializer,
                engine = mockEngine
            )
            val dataSource = TestRemoteDataSource(networkClient, mockErrorNormalizer)

            val first = dataSource.fetchDeduped("GET /test")
            val second = dataSource.fetchDeduped("GET /test") // first already done — starts fresh

            assertEquals(2, callCount.load(), "Sequential calls after completion must each hit the network")
            assertTrue(first is NetworkResult.Success)
            assertTrue(second is NetworkResult.Success)
        }

    @Test
    fun `null circuit breaker bypasses breaker logic entirely`() =
        runTest {
            val dataSource = createDataSource(HttpStatusCode.OK, """{"id": 1, "name": "Test"}""")

            val result = dataSource.getRaw<TestResponse>("/test")

            assertTrue(result is NetworkResult.Success, "No circuit breaker should behave normally")
        }
}

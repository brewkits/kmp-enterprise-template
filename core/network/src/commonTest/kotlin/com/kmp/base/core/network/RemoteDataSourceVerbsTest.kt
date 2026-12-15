package com.kmp.base.core.network

import com.kmp.base.core.error.model.ApiError
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.resilience.CircuitBreakerRegistry
import com.kmp.base.core.network.transformer.GraphQLTransformer
import com.kmp.base.core.network.transformer.ResponseTransformer
import com.kmp.base.core.network.transformer.StandardRestTransformer
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RemoteDataSourceVerbsTest {
    @Serializable
    data class Item(
        val id: Int
    )

    private class Source(
        client: NetworkClient,
        transformer: ResponseTransformer,
        breaker: CircuitBreaker?
    ) : BaseRemoteDataSource(client, Normalizer, transformer, breaker)

    private object Normalizer : ErrorNormalizer {
        override fun normalize(
            httpStatusCode: Int?,
            apiError: ApiError?,
            throwable: Throwable?
        ): ApiError = apiError ?: ApiError(code = httpStatusCode?.toString(), messageKey = "normalized")
    }

    private object NoTokens : TokenProvider {
        override suspend fun getAccessToken(): String? = null

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken(): String? = null

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val requests = mutableListOf<String>()

    private fun source(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
        transformer: ResponseTransformer = StandardRestTransformer(),
        breaker: CircuitBreaker? = null
    ): Source {
        val engine = MockEngine { request ->
            requests += "${request.method.value} ${request.url.encodedPath}?${request.url.encodedQuery}"
            respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
        val json = Json { ignoreUnknownKeys = true }
        return Source(NetworkClient(Environment.DEMO, NoTokens, AuthConfig.EMPTY, json, engine), transformer, breaker)
    }

    private val wrapped = """{"data": {"id": 7}}"""

    @Test
    fun `every verb sends its method and parameters and unwraps the envelope`() =
        runTest {
            val source = source(wrapped)
            val params = mapOf("q" to "x")

            val results = listOf(
                source.get<Item>("/a", params),
                source.post<Item>("/a", Item(1), params),
                source.put<Item>("/a", Item(1), params),
                source.patch<Item>("/a", Item(1), params)
            )

            assertTrue(results.all { it is NetworkResult.Success && it.data == Item(7) }, results.toString())
            assertEquals(listOf("GET /a?q=x", "POST /a?q=x", "PUT /a?q=x", "PATCH /a?q=x"), requests)
        }

    @Test
    fun `raw verbs decode the body without an envelope`() =
        runTest {
            val source = source("""{"id": 3}""")

            val results = listOf(
                source.getRaw<Item>("/r"),
                source.postRaw<Item>("/r", Item(1)),
                source.putRaw<Item>("/r", Item(1)),
                source.patchRaw<Item>("/r", Item(1))
            )

            assertTrue(results.all { it is NetworkResult.Success && it.data == Item(3) }, results.toString())
            assertEquals(listOf("GET /r?", "POST /r?", "PUT /r?", "PATCH /r?"), requests)
        }

    @Test
    fun `a file over the limit is rejected before anything is sent`() =
        runTest {
            val tooBig = ByteArray(BaseRemoteDataSource.MAX_UPLOAD_BYTES + 1)

            val result = source(wrapped).postMultipart<Item>("/upload", "a.bin", tooBig)

            assertIs<NetworkResult.Error>(result)
            assertIs<FileTooLargeException>(result.exception)
            assertTrue(requests.isEmpty())
        }

    @Test
    fun `a small file is uploaded`() =
        runTest {
            val result = source(wrapped).postMultipart<Item>("/upload", "a.bin", ByteArray(4))

            assertIs<NetworkResult.Success<Item>>(result)
            assertEquals(listOf("POST /upload?"), requests)
        }

    @Test
    fun `an open circuit rejects the call without touching the network`() =
        runTest {
            val breaker = CircuitBreaker(name = "host", failureThreshold = 1)
            val source = source("oops", HttpStatusCode.InternalServerError, breaker = breaker)
            source.get<Item>("/a")
            val sent = requests.size
            assertEquals(CircuitBreaker.State.OPEN, breaker.currentState())

            val result = source.get<Item>("/a")

            assertIs<NetworkResult.Error>(result)
            assertEquals(503, result.code)
            assertEquals(sent, requests.size)
        }

    @Test
    fun `graphql data is decoded into the requested type`() =
        runTest {
            val result = source(wrapped, transformer = GraphQLTransformer()).post<Item>("/graphql")

            assertIs<NetworkResult.Success<Item>>(result)
            assertEquals(Item(7), result.data)
        }

    @Test
    fun `graphql errors become a failure carrying the server code`() =
        runTest {
            val body = """{"errors": [{"message": "nope", "path": ["a", "b"], "extensions": {"code": "DENIED"}}]}"""

            val result = source(body, transformer = GraphQLTransformer()).post<Item>("/graphql")

            assertIs<NetworkResult.Error>(result)
            assertEquals("DENIED", result.apiError?.code)
            assertEquals("a.b", result.apiError?.actionData)
        }

    @Test
    fun `graphql without data succeeds with nothing`() =
        runTest {
            val result = source("{}", transformer = GraphQLTransformer()).post<Item>("/graphql")

            assertIs<NetworkResult.Success<Item>>(result)
            assertNull(result.data)
        }

    @Test
    fun `the breaker registry keeps one breaker per host`() =
        runTest {
            val registry = CircuitBreakerRegistry(defaultFailureThreshold = 1)
            val first = registry.getOrCreate("api")

            assertSame(first, registry.getOrCreate("api"))
            registry.getOrCreate("cdn")
            assertEquals(setOf("api", "cdn"), registry.registeredHosts())

            runCatching { first.execute { error("boom") } }
            assertEquals(CircuitBreaker.State.OPEN, first.currentState())
            registry.reset("api")
            assertEquals(CircuitBreaker.State.CLOSED, first.currentState())
        }
}

package com.kmp.base.core.network.transformer

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.reflect.typeInfo
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import com.kmp.base.core.network.DataPayloadMissingException
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.model.ApiResponse

@Serializable
data class TestData(
    val name: String
)

class StandardRestTransformerTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val transformer = StandardRestTransformer(json)

    @Test
    fun `transform success returns data from wrapper`() =
        runTest {
            val mockEngine = MockEngine { request ->
                respond(
                    content = """{"data": {"name": "Test"}, "error": null}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }

            val client = HttpClient(mockEngine) {
                install(ContentNegotiation) {
                    json(json)
                }
            }

            val response = client.get("/")
            val result = transformer.transform<TestData>(response, typeInfo<ApiResponse<TestData>>())

            assertTrue(result is NetworkResult.Success)
            assertEquals("Test", result.data!!.name)
        }

    @Test
    fun `transform null data with no error returns DataPayloadMissingException`() =
        runTest {
            val mockEngine = MockEngine {
                respond(
                    content = """{"data": null, "error": null}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }

            val client = HttpClient(mockEngine) {
                install(ContentNegotiation) { json(json) }
            }

            val response = client.get("/")
            val result = transformer.transform<TestData>(response, typeInfo<ApiResponse<TestData>>())

            assertTrue(result is NetworkResult.Error)
            assertTrue(result.exception is DataPayloadMissingException)
        }

    @Test
    fun `transform error returns error from wrapper`() =
        runTest {
            val mockEngine = MockEngine { request ->
                respond(
                    content = """{"data": null, "error": {"code": "ERR_1", "messageKey": "Failure"}}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }

            val client = HttpClient(mockEngine) {
                install(ContentNegotiation) {
                    json(json)
                }
            }

            val response = client.get("/")
            val result = transformer.transform<TestData>(response, typeInfo<ApiResponse<TestData>>())

            assertTrue(result is NetworkResult.Error)
            assertEquals("ERR_1", result.apiError?.code)
            assertEquals("Failure", result.apiError?.messageKey)
        }

    @Test
    fun `a server error is a failure even when the body decodes as an empty envelope`() =
        runTest {
            val mockEngine = MockEngine {
                respond(
                    content = """{"message": "boom"}""",
                    status = HttpStatusCode.InternalServerError,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())
                )
            }
            val client = HttpClient(mockEngine) {
                install(ContentNegotiation) { json(json) }
            }

            val result = transformer.transform<Unit>(client.get("/"), typeInfo<ApiResponse<Unit>>())

            assertTrue(result is NetworkResult.Error)
            assertEquals(500, result.code)
        }
}

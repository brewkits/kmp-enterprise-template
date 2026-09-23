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
import com.kmp.base.core.network.NetworkResult

@Serializable
data class TestUser(
    val id: Int,
    val name: String
)

class DirectTransformerTest {
    private val json = Json { ignoreUnknownKeys = true }
    private val transformer = DirectTransformer()

    @Test
    fun `transform success returns success result`() =
        runTest {
            val mockEngine = MockEngine { request ->
                respond(
                    content = """{"id": 1, "name": "John"}""",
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
            val result = transformer.transform<TestUser>(response, typeInfo<TestUser>())

            assertTrue(result is NetworkResult.Success)
            assertEquals(1, result.data!!.id)
            assertEquals("John", result.data!!.name)
        }

    @Test
    fun `transform error returns error result`() =
        runTest {
            val mockEngine = MockEngine { request ->
                respond(
                    content = "Invalid JSON",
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
            val result = transformer.transform<TestUser>(response, typeInfo<TestUser>())

            assertTrue(result is NetworkResult.Error)
            assertEquals(200, result.code)
        }
}

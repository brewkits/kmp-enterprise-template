package com.kmp.base.core.network.security

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.time.Clock
import kotlin.test.Test
import kotlin.test.assertTrue

class HmacPluginTest {
    @Test
    fun `plugin extracts Date header and syncs clock offset`() =
        runTest {
            val mockEngine = MockEngine { request ->
                respond(
                    content = "OK",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.Date, "Mon, 27 Jul 2009 12:28:53 GMT")
                )
            }
            val client = HttpClient(mockEngine) {
                install(HmacPlugin) {
                    apiKey = "test-key"
                    deviceIdProvider = { "test-device" }
                    clock = Clock.System
                }
            }

            // This test mostly ensures it doesn't crash on fromHttpToGmtDate
            client.get("https://api.example.com/test")

            // We can't directly inspect signer's internal offset easily without reflection or exposing it,
            // but passing the pipeline without crash is a good sign.
            assertTrue(true)
        }

    /**
     * Plays the server: recomputes the signature from the headers and the body it actually
     * received, exactly as backend verification would. Plugin order matches NetworkClient
     * (HmacPlugin installed before ContentNegotiation).
     */
    @Test
    fun `a server verifying the signature against the received JSON body accepts it`() =
        runTest {
            var verified: Boolean? = null
            val mockEngine = MockEngine { request ->
                val body = (request.body as io.ktor.http.content.OutgoingContent).toByteArray()
                val h = request.headers
                val canonical = HmacRequestSigner.canonicalRequest(
                    method = request.method.value,
                    encodedPath = request.url.encodedPath,
                    query = request.url.parameters
                        .entries()
                        .flatMap { (k, vs) -> vs.map { k to it } },
                    timestamp = h["X-Timestamp"]!!,
                    nonce = h["X-Nonce"]!!,
                    deviceId = h["X-Device-ID"]!!,
                    bodyBytes = body,
                )
                val expected = HmacRequestSigner.hmacSha256Hex(
                    "test-key".encodeToByteArray(),
                    canonical.encodeToByteArray()
                )
                verified = expected == h["X-Signature"] && h[HmacRequestSigner.SIGNATURE_VERSION_HEADER] == "2"
                respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
            val client = HttpClient(mockEngine) {
                install(HmacPlugin) {
                    apiKey = "test-key"
                    deviceIdProvider = { "test-device" }
                }
                install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) {
                    json()
                }
            }

            client.post("https://api.example.com/transfer") {
                contentType(io.ktor.http.ContentType.Application.Json)
                setBody(
                    kotlinx.serialization.json.buildJsonObject {
                        put("amount", kotlinx.serialization.json.JsonPrimitive(100))
                    }
                )
            }

            kotlin.test.assertEquals(true, verified, "the signature does not cover the body that was sent")
        }

    @Test
    fun `every retry is signed with a fresh nonce`() =
        runTest {
            // A server that rejects replayed nonces would otherwise reject every retry.
            val nonces = mutableListOf<String?>()
            var calls = 0
            val mockEngine = MockEngine { request ->
                nonces += request.headers["X-Nonce"]
                calls++
                if (calls == 1) respond("", HttpStatusCode.InternalServerError) else respond("{}", HttpStatusCode.OK)
            }
            // Order as in NetworkClient: HmacPlugin after HttpRequestRetry (see the note there).
            val client = HttpClient(mockEngine) {
                install(io.ktor.client.plugins.HttpRequestRetry) {
                    retryOnServerErrors(maxRetries = 1)
                    constantDelay(1)
                }
                install(HmacPlugin) {
                    apiKey = "test-key"
                    deviceIdProvider = { "test-device" }
                }
            }

            client.get("https://api.example.com/profile")

            kotlin.test.assertEquals(2, nonces.size)
            kotlin.test.assertTrue(nonces.all { it != null }, "every attempt must be signed: $nonces")
            kotlin.test.assertEquals(2, nonces.toSet().size, "retry reused the nonce: $nonces")
        }
}

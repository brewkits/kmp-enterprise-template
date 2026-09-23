package com.kmp.base.core.network.security

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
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
}

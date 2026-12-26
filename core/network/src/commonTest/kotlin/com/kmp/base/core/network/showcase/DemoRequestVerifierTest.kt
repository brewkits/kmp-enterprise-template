package com.kmp.base.core.network.showcase

import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.security.HmacPlugin
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class DemoRequestVerifierTest {
    private val key = "test-key"
    private val ping = "https://demo.test" + MockNetworkEngine.PING_PATH

    private fun client(
        engine: MockEngine,
        signWith: String? = key,
        clock: Clock = Clock.System,
    ) = HttpClient(engine) {
        if (signWith != null) {
            install(HmacPlugin) {
                apiKey = signWith
                deviceIdProvider = { "device-1" }
                this.clock = clock
            }
        }
    }

    private fun engine(chaos: ChaosController? = null): MockEngine {
        val latency = 0L
        return MockNetworkEngine.get(simulatedLatencyMs = latency, chaos = chaos, signingKey = key)
    }

    @Test
    fun aGenuineSignedRequestIsServed() =
        runTest {
            val response = client(engine()).get(ping)
            assertEquals(HttpStatusCode.OK, response.status)
        }

    @Test
    fun aRequestAlteredAfterSigningIsRefused() =
        runTest {
            val chaos = ChaosController().apply { tamperNextRequest() }
            val http = client(engine(chaos))

            val altered = http.post(ping) { setBody("""{"amount":1}""") }
            assertEquals(HttpStatusCode.Forbidden, altered.status)
            assertTrue("signature_mismatch" in altered.bodyAsText())
            // One request only: the next one is genuine again.
            assertEquals(HttpStatusCode.OK, http.get(ping).status)
        }

    @Test
    fun theWrongKeyAnUnsignedCallAndAStaleTimestampAreRefused() =
        runTest {
            val server = engine()
            assertTrue("signature_mismatch" in client(server, signWith = "other-key").get(ping).bodyAsText())
            assertTrue("unsigned" in client(server, signWith = null).get(ping).bodyAsText())

            val tenMinutesAgo = object : Clock {
                override fun now(): Instant = Clock.System.now() - 10.minutes
            }
            assertTrue("timestamp_out_of_window" in client(server, clock = tenMinutesAgo).get(ping).bodyAsText())
        }

    @Test
    fun aReplayedRequestIsRefused() =
        runTest {
            val server = engine()
            // Capture one genuine set of signature headers, then send them again.
            var captured: Map<String, String> = emptyMap()
            val recorder = MockEngine { request ->
                captured = listOf("X-Signature-Version", "X-Timestamp", "X-Signature", "X-Device-ID", "X-Nonce")
                    .associateWith { request.headers[it].orEmpty() }
                respond("")
            }
            client(recorder).get(ping)

            val raw = client(server, signWith = null)
            val first = raw.get(ping) { captured.forEach { (k, v) -> header(k, v) } }
            val replay = raw.get(ping) { captured.forEach { (k, v) -> header(k, v) } }
            assertEquals(HttpStatusCode.OK, first.status)
            assertEquals(HttpStatusCode.Forbidden, replay.status)
            assertTrue("nonce_replayed" in replay.bodyAsText())
        }
}

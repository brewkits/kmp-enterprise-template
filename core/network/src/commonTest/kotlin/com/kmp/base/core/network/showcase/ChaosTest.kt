package com.kmp.base.core.network.showcase

import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NoConnectivityException
import com.kmp.base.core.network.TokenProvider
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The chaos panel's claims, checked against the production client: each fault is only an
 * answer from the demo server, and the reaction is NetworkClient's own.
 */
class ChaosTest {
    private class Tokens : TokenProvider {
        var access: String? = "valid_access_token"
        var refreshes = 0

        override suspend fun getAccessToken() = access

        override suspend fun updateAccessToken(newToken: String) {
            refreshes++
            access = newToken
        }

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val chaos = ChaosController()
    private val inspector = NetworkInspector()
    private val tokens = Tokens()
    private val client = NetworkClient(
        environment = Environment.DEMO,
        tokenProvider = tokens,
        authConfig = AuthConfig.commonRestPattern(),
        json = Json { ignoreUnknownKeys = true },
        engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos),
        connectivityChecker = { !chaos.state.value.offline },
        networkInspector = inspector,
    ).client

    @Test
    fun `an expired token is refreshed once and the request replayed`() =
        runTest {
            chaos.expireNextToken()

            val status = client.get(MockNetworkEngine.PING_PATH).status

            assertEquals(HttpStatusCode.OK, status)
            assertEquals(1, tokens.refreshes)
            assertFalse(chaos.state.value.expireNextToken, "the fault is one-shot")
            val pings = inspector.events.value
                .filter { it.path == MockNetworkEngine.PING_PATH }
                .reversed()
            assertEquals(listOf(401, 200), pings.map { it.status })
            assertTrue(inspector.events.value.any { it.path.endsWith("/v1/auth/token/refresh") }, "refresh is visible")
        }

    @Test
    fun `a revoked session hit by ten parallel calls is refreshed once and every call replayed`() =
        runTest {
            chaos.setExtraLatency(200)
            chaos.expireSession()

            val statuses = coroutineScope {
                (1..10).map { async { client.get(MockNetworkEngine.PING_PATH).status } }.awaitAll()
            }

            assertEquals(List(10) { HttpStatusCode.OK }, statuses)
            assertEquals(1, tokens.refreshes, "ten 401s share one refresh")
            val pings = inspector.events.value.filter { it.path == MockNetworkEngine.PING_PATH }
            assertEquals(10, pings.count { it.status == 401 })
            assertEquals(10, pings.count { it.status == 200 })
            assertEquals(1, inspector.events.value.count { it.path.endsWith("/v1/auth/token/refresh") })
            assertFalse(chaos.state.value.sessionExpired)
        }

    @Test
    fun `an outage is retried three times for a GET and never for a POST`() =
        runTest {
            chaos.setServerErrors(true)

            assertEquals(HttpStatusCode.ServiceUnavailable, client.get(MockNetworkEngine.PING_PATH).status)
            assertEquals(HttpStatusCode.ServiceUnavailable, client.post("/v1/devices").status)

            val gets = inspector.events.value
                .filter { it.method == "GET" }
                .reversed()
            assertEquals(listOf(0, 1, 2, 3), gets.map { it.retry })
            assertEquals(1, inspector.events.value.count { it.method == "POST" })
        }

    @Test
    fun `offline fails fast before anything reaches the network`() =
        runTest {
            chaos.setOffline(true)

            assertFailsWith<NoConnectivityException> { client.post("/v1/devices") }

            // Recorded as a refused attempt: no status, because the engine was never called.
            val event = inspector.events.value.single()
            assertNull(event.status)
            assertEquals("NoConnectivityException", event.error)
        }

    @Test
    fun `the inspector keeps facts about headers and never their values or the query`() =
        runTest {
            client.post("/v1/devices?secret=1")

            val event = inspector.events.value.single()
            assertEquals("/v1/devices", event.path)
            assertTrue(event.authenticated)
            assertTrue(event.idempotencyKey)
            assertEquals(8, event.traceId.length)
            assertFalse(event.toString().contains("valid_access_token"))
        }

    @Test
    fun `the inspector keeps only the newest requests`() {
        val small = NetworkInspector(capacity = 2)
        repeat(3) { i -> small.record { seq -> sample(seq, "/$i") } }

        assertEquals(listOf("/2", "/1"), small.events.value.map { it.path })
    }

    @Test
    fun `latency is clamped and reset restores a calm server`() {
        chaos.setExtraLatency(ChaosController.MAX_LATENCY_MS * 2)
        assertEquals(ChaosController.MAX_LATENCY_MS, chaos.state.value.extraLatencyMs)

        chaos.setOffline(true)
        chaos.reset()
        assertTrue(chaos.state.value.isCalm)
    }

    @Test
    fun `staging and production get no chaos and no inspector`() {
        listOf(Environment.STAGING, Environment.PRODUCTION).forEach { env ->
            val tools = ShowcaseTools.forEnvironment(env)
            assertNull(tools.chaos, env.flavor.name)
            assertNull(tools.inspector, env.flavor.name)
            assertFalse(tools.isEnabled)
        }
        assertNull(ShowcaseTools.forEnvironment(Environment.DEV).chaos, "DEV has no demo server to inject into")
        assertTrue(ShowcaseTools.forEnvironment(Environment.DEV).isEnabled)
        assertTrue(ShowcaseTools.forEnvironment(Environment.DEMO).chaos != null)
    }

    private fun sample(
        seq: Long,
        path: String,
    ) = NetworkEvent(seq, "GET", path, 200, 1, 0, "", authenticated = false, signed = false, idempotencyKey = false)
}

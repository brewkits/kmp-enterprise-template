package com.kmp.base.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Clients for other companies' hosts: they never see the user's token, and stay few. */
class CustomClientTest {
    private object SignedIn : TokenProvider {
        override suspend fun getAccessToken() = "secret-token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "secret-refresh"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val engine = MockEngine { respond("{}") }
    private val network = NetworkClient(
        environment = Environment.DEMO,
        tokenProvider = SignedIn,
        authConfig = AuthConfig.commonRestPattern(),
        json = Json,
        engine = engine,
    )

    @Test
    fun `another host is never sent the user's token`() =
        runTest {
            network.getCustomClient("https://cdn.example.org/").get("picture.png")

            val request = engine.requestHistory.single()
            assertEquals("https://cdn.example.org/picture.png", request.url.toString())
            assertNull(request.headers[HttpHeaders.Authorization])
        }

    @Test
    fun `the client used longest ago is the one given up`() =
        runTest {
            val clients = (0..9).map { network.getCustomClient("https://h$it.example.org/") }
            assertSame(clients[0], network.getCustomClient("https://h0.example.org/"))

            network.getCustomClient("https://h10.example.org/")

            assertSame(clients[0], network.getCustomClient("https://h0.example.org/"))
            assertFalse(clients[1].isActive)
            assertNotSame(clients[1], network.getCustomClient("https://h1.example.org/"))
        }

    @Test
    fun `clearing closes them all`() =
        runTest {
            val client = network.getCustomClient("https://h.example.org/")
            assertTrue(client.isActive)
            network.clearCustomClientCache()
            assertFalse(client.isActive)
        }
}

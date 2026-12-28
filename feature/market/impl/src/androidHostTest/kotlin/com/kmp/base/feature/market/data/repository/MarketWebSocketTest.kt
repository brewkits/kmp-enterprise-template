package com.kmp.base.feature.market.data.repository

import com.kmp.base.core.network.Environment
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.websocket.WebSockets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The live price stream over a real socket, against a local server. */
class MarketWebSocketTest {
    private val server = MockWebServer()
    private val open = java.util.concurrent.CopyOnWriteArrayList<WebSocket>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = HttpClient(OkHttp) {
        install(WebSockets)
        install(HttpTimeout)
    }

    private val repository by lazy {
        val url = server.url("/market/ws").toString().replace("http://", "ws://")
        MarketRepositoryImpl(client, Environment.PRODUCTION, wsUrl = url, scope = scope)
    }

    @After
    fun tearDown() {
        scope.cancel()
        client.close()
        open.forEach { it.close(1000, null) }
        server.shutdown()
    }

    private fun answerWith(vararg messages: String) {
        val listener = object : WebSocketListener() {
            override fun onOpen(
                webSocket: WebSocket,
                response: okhttp3.Response
            ) {
                open += webSocket
                messages.forEach { webSocket.send(it) }
            }
        }
        server.enqueue(MockResponse().withWebSocketUpgrade(listener))
    }

    private fun update(price: Double) =
        """{"data":[{"id":"1","symbol":"HLXR","name":"Helix Robotics","price":$price,"change":-1.5,""" +
            """"changePercent":-0.5,"volume":900,"isTrendingUp":false}]}"""

    @Test
    fun aPriceReachesTheScreenAsItWasSent() =
        runBlocking {
            answerWith(update(412.25))
            val items = withTimeout(10_000) { repository.getMarketStream().first() }

            val expected = MarketItem("1", "HLXR", "Helix Robotics", 412.25, -1.5, -0.5, 900, isTrendingUp = false)
            assertEquals(listOf(expected), items)
            assertEquals(WebSocketConnectionState.Connected, repository.connectionState.value)
        }

    @Test
    fun aMessageThatCannotBeReadIsSkippedNotFatal() =
        runBlocking {
            answerWith("not json", """{"data":[{"id":"1"}]}""", """{"type":"ping"}""", update(10.0))
            val items = withTimeout(10_000) { repository.getMarketStream().first() }

            assertEquals(10.0, items.single().currentPrice, 0.0)
        }

    @Test
    fun aRefusedConnectionIsReportedAndTriedAgain() =
        runBlocking {
            server.enqueue(MockResponse().setResponseCode(503))
            answerWith(update(20.0))
            val items = withTimeout(20_000) { repository.getMarketStream().first() }

            assertEquals(20.0, items.single().currentPrice, 0.0)
            assertEquals(2, server.requestCount)
        }

    @Test
    fun theScreenIsToldWhileItReconnects() =
        runBlocking {
            repeat(3) { server.enqueue(MockResponse().setResponseCode(503)) }
            val reconnecting = withTimeout(20_000) {
                scope.launch { repository.getMarketStream().collect {} }
                repository.connectionState.first { it is WebSocketConnectionState.Reconnecting }
            }
            assertTrue((reconnecting as WebSocketConnectionState.Reconnecting).delayMs > 0)
        }
}

package com.kmp.base.feature.market.data.repository

import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import com.kmp.base.feature.market.api.repository.MarketRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.long
import kotlinx.serialization.json.boolean
import kotlin.random.Random

private const val TAG = "MarketRepositoryImpl"

private val BACKOFF_DELAYS_MS = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 32_000L)

class MarketRepositoryImpl(
    private val httpClient: HttpClient,
    private val environment: Environment,
    private val wsUrl: String = environment.baseUrl
        .replace("https://", "wss://")
        .replace("http://", "ws://")
        .trimEnd('/') + "/market/ws",
) : MarketRepository {
    private val _connectionState = MutableStateFlow<WebSocketConnectionState>(WebSocketConnectionState.Disconnected)
    override val connectionState: StateFlow<WebSocketConnectionState> = _connectionState.asStateFlow()

    override fun getMarketStream(): Flow<List<MarketItem>> =
        if (environment.flavor == AppFlavor.DEMO || environment.flavor == AppFlavor.DEV) {
            simulatedFlow()
        } else {
            webSocketFlow()
        }

    // ── Real WebSocket path ──────────────────────────────────────────────────

    private fun webSocketFlow(): Flow<List<MarketItem>> =
        flow {
            var attempt = 0
            while (currentCoroutineContext().isActive) {
                _connectionState.value = WebSocketConnectionState.Connecting
                try {
                    httpClient.webSocket(
                        urlString = wsUrl,
                        // The shared client's 15s request timeout would otherwise tear down a
                        // healthy long-lived stream; liveness is handled by the ws ping interval.
                        request = {
                            timeout {
                                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                                socketTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                            }
                        }
                    ) {
                        attempt = 0
                        _connectionState.value = WebSocketConnectionState.Connected
                        AppLogger.d(TAG, "WebSocket connected: $wsUrl")

                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                parseMarketUpdate(frame.readText())?.let { emit(it) }
                            }
                        }
                    }
                    // Session closed gracefully — server-side disconnect. Wait before reconnecting,
                    // or a server that accepts and immediately closes is hammered in a tight loop.
                    _connectionState.value = WebSocketConnectionState.Disconnected
                    delay(BACKOFF_DELAYS_MS.first())
                } catch (e: CancellationException) {
                    _connectionState.value = WebSocketConnectionState.Disconnected
                    throw e
                } catch (
                    @Suppress("TooGenericExceptionCaught") e: Exception
                ) {
                    val delayMs = BACKOFF_DELAYS_MS.getOrElse(attempt) { BACKOFF_DELAYS_MS.last() }
                    AppLogger.w(TAG, "WebSocket error (attempt $attempt), retrying in ${delayMs}ms: ${e.message}")
                    _connectionState.value = WebSocketConnectionState.Reconnecting(
                        attemptNumber = attempt + 1,
                        delayMs = delayMs
                    )
                    delay(delayMs)
                    attempt++
                }
            }
        }

    private fun parseMarketUpdate(text: String): List<MarketItem>? =
        runCatching {
            val root = Json.parseToJsonElement(text).jsonObject
            val data = root["data"]?.jsonArray ?: return@runCatching null
            data.map { el ->
                val obj = el.jsonObject
                MarketItem(
                    id = obj["id"]!!.jsonPrimitive.content,
                    symbol = obj["symbol"]!!.jsonPrimitive.content,
                    name = obj["name"]!!.jsonPrimitive.content,
                    currentPrice = obj["price"]!!.jsonPrimitive.double,
                    change = obj["change"]!!.jsonPrimitive.double,
                    changePercent = obj["changePercent"]!!.jsonPrimitive.double,
                    volume = obj["volume"]!!.jsonPrimitive.long,
                    isTrendingUp = obj["isTrendingUp"]?.jsonPrimitive?.boolean ?: true,
                )
            }
        }.onFailure { AppLogger.w(TAG, "Failed to parse WS message: ${it.message}") }
            .getOrNull()

    // ── Simulated local flow (DEMO / DEV) ────────────────────────────────────

    private val baseStocks = listOf(
        Pair("AAPL", "Apple Inc."),
        Pair("MSFT", "Microsoft Corp."),
        Pair("GOOGL", "Alphabet Inc."),
        Pair("AMZN", "Amazon.com Inc."),
        Pair("NVDA", "NVIDIA Corp."),
        Pair("META", "Meta Platforms"),
        Pair("TSLA", "Tesla Inc."),
        Pair("BRK.B", "Berkshire Hathaway"),
        Pair("V", "Visa Inc."),
        Pair("JPM", "JPMorgan Chase"),
        Pair("BTC", "Bitcoin"),
        Pair("ETH", "Ethereum"),
        Pair("SOL", "Solana"),
        Pair("ADA", "Cardano"),
        Pair("XRP", "Ripple"),
    )

    private val initialItems = (0 until 100).map { index ->
        val base = baseStocks[index % baseStocks.size]
        val symbol = if (index < baseStocks.size) base.first else "${base.first}-$index"
        val name = if (index < baseStocks.size) base.second else "${base.second} Series $index"
        val price = 50.0 + Random.nextDouble(500.0)
        MarketItem(
            id = "id_$index",
            symbol = symbol,
            name = name,
            currentPrice = price,
            change = 0.0,
            changePercent = 0.0,
            volume = 1000L + Random.nextLong(10000L),
        )
    }

    private fun simulatedFlow(): Flow<List<MarketItem>> =
        flow {
            _connectionState.value = WebSocketConnectionState.Connected
            var currentItems = initialItems.toList()
            emit(currentItems)

            while (currentCoroutineContext().isActive) {
                delay(300)

                val count = Random.nextInt(10, 20)
                val updated = currentItems.toMutableList()
                repeat(count) {
                    val idx = Random.nextInt(0, currentItems.size)
                    val item = updated[idx]
                    val maxChange = item.currentPrice * 0.02
                    val changeAmt = Random.nextDouble(-maxChange, maxChange)
                    val newPrice = (item.currentPrice + changeAmt).coerceAtLeast(0.01)
                    updated[idx] = item.copy(
                        currentPrice = newPrice,
                        change = newPrice - item.currentPrice,
                        changePercent = ((newPrice - item.currentPrice) / item.currentPrice) * 100,
                        isTrendingUp = changeAmt >= 0,
                        volume = item.volume + Random.nextLong(10, 100),
                    )
                }
                currentItems = updated
                emit(currentItems)
            }
        }
}

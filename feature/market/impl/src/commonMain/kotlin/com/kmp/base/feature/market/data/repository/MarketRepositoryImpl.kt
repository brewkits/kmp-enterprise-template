package com.kmp.base.feature.market.data.repository

import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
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
private const val STOP_TIMEOUT_MS = 5_000L

// Generated "series" listings are priced around the real symbol they are named after.
private const val SERIES_MIN_FACTOR = 0.8
private const val SERIES_MAX_FACTOR = 1.2

private val BACKOFF_DELAYS_MS = longArrayOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 32_000L)

/** A session shorter than this counts as a failed attempt for backoff purposes. */
private val STABLE_SESSION = kotlin.time.Duration.parse("10s")

/**
 * ±20% random spread, so every client dropped by one server restart does not reconnect in
 * the same millisecond.
 */
private const val JITTER_MIN = 0.8
private const val JITTER_MAX = 1.2

private fun withJitter(delayMs: Long): Long = (delayMs * Random.nextDouble(JITTER_MIN, JITTER_MAX)).toLong()

class MarketRepositoryImpl(
    private val httpClient: HttpClient,
    private val environment: Environment,
    private val wsUrl: String = environment.baseUrl
        .replace("https://", "wss://")
        .replace("http://", "ws://")
        .trimEnd('/') + "/market/ws",
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : MarketRepository {
    private val _connectionState = MutableStateFlow<WebSocketConnectionState>(WebSocketConnectionState.Disconnected)
    override val connectionState: StateFlow<WebSocketConnectionState> = _connectionState.asStateFlow()

    // One upstream however many screens collect: two sockets (or two simulations) would disagree.
    private val sharedUpdates: Flow<List<MarketItem>> by lazy {
        val upstream =
            if (environment.flavor == AppFlavor.DEMO || environment.flavor == AppFlavor.DEV) {
                simulatedFlow()
            } else {
                webSocketFlow()
            }
        upstream.shareIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), replay = 1)
    }

    override fun getMarketStream(): Flow<List<MarketItem>> = sharedUpdates

    private fun webSocketFlow(): Flow<List<MarketItem>> =
        flow {
            var attempt = 0
            var connectedAt: kotlin.time.TimeMark? = null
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
                        connectedAt = kotlin.time.TimeSource.Monotonic
                            .markNow()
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
                    // Reset the backoff only after a session that actually held. A server that
                    // accepts and closes at once used to be retried every second forever,
                    // because connecting alone reset the attempt counter.
                    val held = connectedAt?.elapsedNow()?.let { it >= STABLE_SESSION } ?: false
                    attempt = if (held) 0 else attempt + 1
                    connectedAt = null
                    delay(withJitter(BACKOFF_DELAYS_MS.getOrElse(attempt) { BACKOFF_DELAYS_MS.last() }))
                } catch (e: CancellationException) {
                    _connectionState.value = WebSocketConnectionState.Disconnected
                    throw e
                } catch (
                    @Suppress("TooGenericExceptionCaught") e: Exception
                ) {
                    // A session that held for a while and then dropped (the usual failure) starts
                    // the backoff over, exactly as a graceful close does.
                    if (connectedAt?.elapsedNow()?.let { it >= STABLE_SESSION } == true) attempt = 0
                    connectedAt = null
                    val delayMs = withJitter(BACKOFF_DELAYS_MS.getOrElse(attempt) { BACKOFF_DELAYS_MS.last() })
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
        Triple("AAPL", "Apple Inc.", 185.2),
        Triple("MSFT", "Microsoft Corp.", 421.0),
        Triple("GOOGL", "Alphabet Inc.", 168.0),
        Triple("AMZN", "Amazon.com Inc.", 182.0),
        Triple("NVDA", "NVIDIA Corp.", 890.5),
        Triple("META", "Meta Platforms", 492.0),
        Triple("TSLA", "Tesla Inc.", 244.0),
        Triple("BRK.B", "Berkshire Hathaway", 412.0),
        Triple("V", "Visa Inc.", 276.0),
        Triple("JPM", "JPMorgan Chase", 198.0),
        Triple("BTC", "Bitcoin", 64200.0),
        Triple("ETH", "Ethereum", 3450.0),
        Triple("SOL", "Solana", 148.0),
        Triple("ADA", "Cardano", 0.45),
        Triple("XRP", "Ripple", 0.52),
    )

    private val initialItems = (0 until 100).map { index ->
        val base = baseStocks[index % baseStocks.size]
        val symbol = if (index < baseStocks.size) base.first else "${base.first}-$index"
        val name = if (index < baseStocks.size) base.second else "${base.second} Series $index"
        val spread = if (index < baseStocks.size) 1.0 else Random.nextDouble(SERIES_MIN_FACTOR, SERIES_MAX_FACTOR)
        val price = base.third * spread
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

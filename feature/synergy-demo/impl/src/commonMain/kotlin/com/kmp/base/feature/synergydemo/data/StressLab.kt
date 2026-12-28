package com.kmp.base.feature.synergydemo.data

import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.core.network.BaseRemoteDataSource
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.core.ui.sdui.SduiComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.TimeSource

@Serializable
internal data class Ping(
    val status: String,
)

@Serializable
data class Quote(
    val id: Int,
    val symbol: String,
    val priceMinor: Long,
)

/**
 * What a refresh storm did, counted from the network inspector's own log, not from what the
 * lab expected to happen.
 */
data class StormResult(
    val calls: Int,
    val unauthorized: Int,
    val refreshes: Int,
    val succeeded: Int,
    val durationMs: Long,
)

data class ParseResult(
    val items: Int,
    val bytes: Int,
    val durationMs: Long,
)

/**
 * Three stress tests run against the real stack: a token-refresh storm, a server-driven UI
 * fetch and a large JSON parse off the main thread.
 */
class StressLab(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    private val tools: ShowcaseTools,
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : BaseRemoteDataSource(networkClient, errorNormalizer) {
    /** Needs the demo server's fault injection and the inspector (demo builds). */
    val canStorm: Boolean get() = tools.chaos != null && tools.inspector != null

    /**
     * Revokes the session on the demo server, then fires [calls] requests at once. Every one
     * gets a 401; the client's auth plugin must refresh the token once and replay them all.
     */
    suspend fun refreshStorm(calls: Int = STORM_CALLS): StormResult {
        val chaos = requireNotNull(tools.chaos) { "refresh storms need a demo build" }
        val inspector = requireNotNull(tools.inspector)
        val since = inspector.events.value
            .firstOrNull()
            ?.sequence ?: 0L
        val mark = TimeSource.Monotonic.markNow()
        chaos.expireSession()
        val results = coroutineScope {
            (1..calls).map { async { get<Ping>(MockNetworkEngine.PING_PATH) } }.awaitAll()
        }
        val events = inspector.events.value.filter { it.sequence > since }
        val pings = events.filter { it.path == MockNetworkEngine.PING_PATH }
        return StormResult(
            calls = calls,
            unauthorized = pings.count { it.status == UNAUTHORIZED },
            refreshes = events.count { it.path.endsWith(REFRESH_PATH) },
            succeeded = results.count { it is NetworkResult.Success },
            durationMs = mark.elapsedNow().inWholeMilliseconds,
        )
    }

    suspend fun serverDrivenHome(): SduiComponent? {
        val result = get<SduiComponent>(MockNetworkEngine.SDUI_HOME_PATH)
        return (result as? NetworkResult.Success)?.data
    }

    /** Builds a [count]-item JSON array and decodes it on [parseDispatcher], timing the decode. */
    suspend fun parseQuotes(count: Int = PARSE_ITEMS): ParseResult =
        withContext(parseDispatcher) {
            val payload = buildString {
                append('[')
                for (i in 0 until count) {
                    if (i > 0) append(',')
                    append("""{"id":$i,"symbol":"Q$i","priceMinor":${i * PRICE_STEP}}""")
                }
                append(']')
            }
            val mark = TimeSource.Monotonic.markNow()
            val quotes = json.decodeFromString(ListSerializer(Quote.serializer()), payload)
            ParseResult(items = quotes.size, bytes = payload.length, durationMs = mark.elapsedNow().inWholeMilliseconds)
        }

    private companion object {
        const val STORM_CALLS = 10
        const val PARSE_ITEMS = 10_000
        const val PRICE_STEP = 37L
        const val UNAUTHORIZED = 401
        const val REFRESH_PATH = "/v1/auth/token/refresh"
        val json = Json { ignoreUnknownKeys = true }
    }
}

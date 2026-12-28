package com.kmp.base.core.network

import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Clock

/**
 * The demo backend's wallet: balances, a paged transaction history and transfers, with state
 * that lives as long as the engine. A transfer really lowers the balance and shows up in the
 * next page of history, so the app's whole round trip (and every chaos fault on the way) is
 * exercised, not a canned answer.
 *
 * Contract (amounts are integer minor units; never floating point):
 * - `GET  /v1/wallet` → accounts with their balances.
 * - `GET  /v1/portfolio` → a fixed sample of holdings.
 * - `GET  /v1/wallet/payees` → people a transfer can go to.
 * - `GET  /v1/wallet/transactions?cursor=&limit=` → newest first; `nextCursor` null on the last page.
 * - `POST /v1/wallet/transfers` with `X-Idempotency-Key` → 201 and the new transaction. The same
 *   key again returns the first answer and charges nothing; 422 `insufficient_funds` when the
 *   account cannot cover it, `idempotency_key_reused` when the key came with another transfer.
 *
 * Every name here is invented for the Tessly demo.
 */
internal class DemoWalletServer(
    nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private val clock = nowMillis

    /** Replaced as a whole, with compare-and-set: requests can arrive on several threads. */
    private val state = MutableStateFlow(
        Ledger(balances = mapOf("USD" to 1_284_250L, "EUR" to 342_010L), history = seedHistory(nowMillis())),
    )

    private data class Ledger(
        val balances: Map<String, Long>,
        val history: List<WalletTransactionDto>,
        val answered: Map<String, Answered> = emptyMap(),
    )

    private data class Answered(
        val request: TransferRequestDto,
        val transaction: WalletTransactionDto,
    )

    fun MockRequestHandleScope.route(
        request: HttpRequestData,
        path: String,
        method: String,
    ): HttpResponseData? =
        when {
            path.endsWith("/v1/wallet") && method == "GET" -> ok(WalletDto(accounts()))
            path.endsWith("/v1/portfolio") && method == "GET" -> ok(SAMPLE_PORTFOLIO)
            path.endsWith("/v1/wallet/payees") && method == "GET" -> ok(PAYEES)
            path.endsWith("/v1/wallet/transactions") && method == "GET" -> ok(page(request))
            path.endsWith("/v1/wallet/transfers") && method == "POST" -> transfer(request)
            else -> null
        }

    private fun accounts(): List<WalletAccountDto> {
        val balances = state.value.balances
        return balances.map { (currency, minor) -> WalletAccountDto(currency, minor) }
    }

    private fun page(request: HttpRequestData): TransactionPageDto {
        val cursor = request.url.parameters["cursor"]?.toIntOrNull() ?: 0
        val limit = (request.url.parameters["limit"]?.toIntOrNull() ?: DEFAULT_PAGE).coerceIn(1, MAX_PAGE)
        val history = state.value.history
        val items = history.drop(cursor).take(limit)
        val next = cursor + items.size
        return TransactionPageDto(items, nextCursor = if (next < history.size) next.toString() else null)
    }

    private fun MockRequestHandleScope.transfer(request: HttpRequestData): HttpResponseData {
        val key = request.headers["X-Idempotency-Key"]
        val body = runCatching { json.decodeFromString<TransferRequestDto>(request.bodyText()) }.getOrNull()
        val payee = PAYEES.firstOrNull { it.id == body?.payeeId }
        return when {
            key == null -> {
                error(HttpStatusCode.BadRequest, "idempotency_key_required", "X-Idempotency-Key is required")
            }

            body == null || payee == null || body.amountMinor <= 0 -> {
                error(HttpStatusCode.BadRequest, "invalid_transfer", "Unknown payee or non-positive amount")
            }

            state.value.answered[key]?.let { it.request != body } == true -> {
                error(HttpStatusCode.UnprocessableEntity, "idempotency_key_reused", "Used for another transfer")
            }

            else -> {
                commit(key, body, payee)?.let { ok(it, HttpStatusCode.Created) }
                    ?: error(HttpStatusCode.UnprocessableEntity, "insufficient_funds", "The account cannot cover this")
            }
        }
    }

    /** The transaction for [key]: the earlier one if already answered, null if funds are short. */
    private fun commit(
        key: String,
        body: TransferRequestDto,
        payee: PayeeDto,
    ): WalletTransactionDto? {
        var outcome: WalletTransactionDto? = null
        // update() retries the lambda if another request changed the ledger meanwhile.
        state.update { ledger ->
            val (next, transaction) = ledger.settle(key, body, payee)
            outcome = transaction
            next
        }
        return outcome
    }

    private fun Ledger.settle(
        key: String,
        body: TransferRequestDto,
        payee: PayeeDto,
    ): Pair<Ledger, WalletTransactionDto?> {
        val earlier = answered[key]
        val balance = balances[body.currency] ?: 0L
        return when {
            earlier != null -> {
                this to earlier.transaction
            }

            balance < body.amountMinor -> {
                this to null
            }

            else -> {
                val transaction = WalletTransactionDto(
                    id = "tx-${history.size + 1}",
                    title = payee.name,
                    category = "TRANSFER",
                    amountMinor = -body.amountMinor,
                    currency = body.currency,
                    timestampMillis = clock(),
                    note = body.note?.take(MAX_NOTE),
                )
                Ledger(
                    balances = balances + (body.currency to balance - body.amountMinor),
                    history = listOf(transaction) + history,
                    answered = answered + (key to Answered(body, transaction)),
                ) to transaction
            }
        }
    }

    private inline fun <reified T> MockRequestHandleScope.ok(
        data: T,
        status: HttpStatusCode = HttpStatusCode.OK,
    ): HttpResponseData =
        respond(
            content = ByteReadChannel(json.encodeToString(Envelope(data))),
            status = status,
            headers = headersOf("Content-Type", ContentType.Application.Json.toString()),
        )

    private fun MockRequestHandleScope.error(
        status: HttpStatusCode,
        code: String,
        message: String,
    ): HttpResponseData =
        respond(
            content = ByteReadChannel("""{"error": {"code": "$code", "message": "$message"}}"""),
            status = status,
            headers = headersOf("Content-Type", ContentType.Application.Json.toString()),
        )

    private companion object {
        const val DEFAULT_PAGE = 20
        const val MAX_PAGE = 50
        const val MAX_NOTE = 140
        const val HOUR_MS = 3_600_000L

        val json = Json { encodeDefaults = true }

        val PAYEES = listOf(
            PayeeDto("p-ava", "Ava Lindqvist", "@ava"),
            PayeeDto("p-kofi", "Kofi Mensah", "@kofi"),
            PayeeDto("p-mei", "Mei Takahara", "@mei"),
            PayeeDto("p-rafa", "Rafael Oyelaran", "@rafa"),
        )

        /** Newest first, one every nine hours, repeated to fill a few pages. */
        val SEED = listOf(
            Seed("Orchard Foods Market", "GROCERIES", -6_430L),
            Seed("Arbor Mobility ride", "TRANSPORT", -1_820L),
            Seed("Salary · Kelpwave Materials", "INCOME", 420_000L),
            Seed("Solenne Grid energy bill", "BILLS", -9_215L),
            Seed("Ava Lindqvist", "TRANSFER", 2_500L),
            Seed("Luminous Café", "DINING", -1_150L, "EUR"),
            Seed("Vesta Air · Lisbon", "TRAVEL", -18_900L, "EUR"),
            Seed("Tessly Plus", "SUBSCRIPTION", -999L),
            Seed("Meridian Health pharmacy", "HEALTH", -2_340L),
            Seed("Kofi Mensah", "TRANSFER", -4_000L),
            Seed("Orchard Foods Market", "GROCERIES", -5_210L),
            Seed("Interest", "INCOME", 312L, "EUR"),
        )
        const val SEED_ROUNDS = 4
        const val SEED_SPACING_HOURS = 9

        fun seedHistory(now: Long): List<WalletTransactionDto> =
            (0 until SEED.size * SEED_ROUNDS).map { index ->
                val seed = SEED[index % SEED.size]
                WalletTransactionDto(
                    id = "tx-${index + 1}",
                    title = seed.title,
                    category = seed.category,
                    amountMinor = seed.amountMinor,
                    currency = seed.currency,
                    timestampMillis = now - (index + 1) * SEED_SPACING_HOURS * HOUR_MS,
                )
            }
    }

    private data class Seed(
        val title: String,
        val category: String,
        val amountMinor: Long,
        val currency: String = "USD",
    )
}

@Serializable
internal data class Envelope<T>(
    val data: T,
)

@Serializable
internal data class WalletDto(
    val accounts: List<WalletAccountDto>,
)

@Serializable
internal data class WalletAccountDto(
    val currency: String,
    val balanceMinor: Long,
)

@Serializable
internal data class PayeeDto(
    val id: String,
    val name: String,
    val handle: String,
)

@Serializable
internal data class WalletTransactionDto(
    val id: String,
    val title: String,
    val category: String,
    val amountMinor: Long,
    val currency: String,
    val timestampMillis: Long,
    val note: String? = null,
)

@Serializable
internal data class TransactionPageDto(
    val items: List<WalletTransactionDto>,
    val nextCursor: String?,
)

@Serializable
internal data class TransferRequestDto(
    val payeeId: String,
    val amountMinor: Long,
    val currency: String,
    val note: String? = null,
)

@Serializable
private data class DemoPortfolioDto(
    val currency: String,
    val cashMinor: Long,
    val dailyChangeMinor: Long,
    val dailyChangePercent: Double,
    val holdings: List<DemoHoldingDto>,
)

@Serializable
private data class DemoHoldingDto(
    val symbol: String,
    val name: String,
    val quantity: Double,
    val averagePriceMinor: Long,
    val priceMinor: Long,
)

// Tickers and reference prices of the simulated market (DemoAssets).
private val SAMPLE_PORTFOLIO = DemoPortfolioDto(
    currency = "USD",
    cashMinor = 1_250_050L,
    dailyChangeMinor = 124_050L,
    dailyChangePercent = 2.45,
    holdings = listOf(
        DemoHoldingDto("HLXR", "Helix Robotics", quantity = 10.0, averagePriceMinor = 15_000L, priceMinor = 18_420L),
        DemoHoldingDto("BTC", "Bitcoin", quantity = 0.5, averagePriceMinor = 4_500_000L, priceMinor = 6_420_000L),
        DemoHoldingDto("QBIT", "Quanta Bit Labs", quantity = 5.0, averagePriceMinor = 40_000L, priceMinor = 42_100L),
        DemoHoldingDto("ETH", "Ether", quantity = 2.0, averagePriceMinor = 250_000L, priceMinor = 345_000L),
    ),
)

/** The body as text; empty when it is streamed. */
internal fun HttpRequestData.bodyText(): String =
    when (val content = body) {
        is TextContent -> content.text
        is OutgoingContent.ByteArrayContent -> content.bytes().decodeToString()
        else -> ""
    }

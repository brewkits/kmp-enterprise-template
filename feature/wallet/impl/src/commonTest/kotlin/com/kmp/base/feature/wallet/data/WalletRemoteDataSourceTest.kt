package com.kmp.base.feature.wallet.data

import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.core.network.showcase.NetworkInspector
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import com.kmp.base.core.network.resilience.CircuitBreaker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.assertNull

/** The wallet against the demo server through the production client, chaos included. */
class WalletRemoteDataSourceTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val chaos = ChaosController()
    private val serverConfig = com.kmp.base.core.network.showcase
        .DemoServerConfig()
    private val inspector = NetworkInspector()
    private val breaker = CircuitBreaker("test")
    private val wallet = WalletRemoteDataSource(
        NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = Tokens,
            authConfig = AuthConfig.commonRestPattern(),
            json = Json { ignoreUnknownKeys = true },
            engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos, serverConfig = serverConfig),
            connectivityChecker = { !chaos.state.value.offline },
            networkInspector = inspector,
        ),
        ConfigurableErrorNormalizer(),
        breaker,
    )

    private suspend fun usd(): Money = accounts().first { it.currency == Currency.USD }.balance

    private suspend fun accounts(): List<Account> {
        val result = wallet.accounts()
        return assertIs<NetworkResult.Success<List<Account>>>(result).data!!
    }

    private suspend fun send(
        cents: Long,
        key: String,
        payee: String = "p-ava",
    ) = wallet.transfer(payee, Money(cents, Currency.USD), note = null, idempotencyKey = key)

    @Test
    fun aTransferIsChargedAndLeadsTheHistory() =
        runTest {
            val before = usd()
            val sent = assertIs<TransferResult.Sent>(send(2_500, key = "k1"))

            assertEquals(before - Money(2_500, Currency.USD), usd())
            assertEquals(Money(-2_500, Currency.USD), sent.transaction.amount)
            assertEquals("Ava Lindqvist", sent.transaction.title)
            val newest = wallet.transactions(null, 1)
            val first = assertIs<NetworkResult.Success<TransactionPage>>(newest).data!!.items.single()
            assertEquals(sent.transaction.id, first.id)
        }

    @Test
    fun theBackendsKillSwitchRefusesATransferAndChargesNothing() =
        runTest {
            val before = usd()
            serverConfig.set("transfers_enabled", "false")

            assertEquals(TransferResult.Paused, send(10_00, key = "paused-1"))
            assertEquals(before, usd())

            serverConfig.set("transfers_enabled", null)
            assertIs<TransferResult.Sent>(send(10_00, key = "paused-1"))
            assertEquals(before - Money(10_00, Currency.USD), usd())
        }

    @Test
    fun theSameKeyIsAnsweredAgainAndChargedOnce() =
        runTest {
            val before = usd()
            val first = assertIs<TransferResult.Sent>(send(1_000, key = "same"))
            val again = assertIs<TransferResult.Sent>(send(1_000, key = "same"))

            assertEquals(first.transaction.id, again.transaction.id)
            assertEquals(before - Money(1_000, Currency.USD), usd())
        }

    @Test
    fun aKeyReusedForAnotherTransferIsRefusedNotAnsweredWithTheFirst() =
        runTest {
            assertIs<TransferResult.Sent>(send(1_000, key = "same"))
            assertEquals(TransferResult.Rejected(422, "idempotency_key_reused"), send(2_000, key = "same"))
            assertEquals(TransferResult.Rejected(400, "invalid_transfer"), send(1_000, key = "x", payee = "nobody"))
        }

    @Test
    fun aTransferTheAccountCannotCoverIsRefusedAndChargesNothing() =
        runTest {
            val before = usd()
            assertEquals(TransferResult.InsufficientFunds, send(before.minor + 1, key = "big"))
            assertEquals(before, usd())
        }

    @Test
    fun whileTheServerIsFailingATransferIsStoppedHereAndIsKnownNotToHaveBeenSent() =
        runTest {
            repeat(5) { breaker.execute(isFailure = { true }) { } }
            val attempts = inspector.events.value.size

            val stopped = assertIs<TransferResult.Failed>(send(500, key = "open"))
            assertTrue(stopped.neverLeft && stopped.notProcessed)
            assertEquals(attempts, inspector.events.value.size)

            breaker.reset()
            assertIs<TransferResult.Sent>(send(500, key = "open"))
        }

    @Test
    fun offlineNothingLeavesTheDevice() =
        runTest {
            val before = usd()
            chaos.setOffline(true)
            assertEquals(TransferResult.Offline, send(500, key = "off"))
            chaos.setOffline(false)

            assertEquals(before, usd())
            assertEquals(0, inspector.events.value.count { it.method == "POST" && it.status != null })
        }

    @Test
    fun anOutageIsNotRetriedAndARetryWithTheSameKeyChargesOnce() =
        runTest {
            val before = usd()
            chaos.setServerErrors(true)
            assertEquals(TransferResult.Failed(503), send(700, key = "outage"))
            // A POST is never retried by the client: exactly one attempt reached the server.
            assertEquals(1, inspector.events.value.count { it.method == "POST" })
            chaos.setServerErrors(false)

            assertIs<TransferResult.Sent>(send(700, key = "outage"))
            assertIs<TransferResult.Sent>(send(700, key = "outage"))
            assertEquals(before - Money(700, Currency.USD), usd())
        }

    @Test
    fun historyIsPagedUntilTheCursorRunsOut() =
        runTest {
            val seen = mutableListOf<Transaction>()
            var cursor: String? = null
            var pages = 0
            do {
                val page = assertIs<NetworkResult.Success<TransactionPage>>(wallet.transactions(cursor, 20)).data!!
                seen += page.items
                cursor = page.nextCursor
                pages++
            } while (cursor != null)

            assertEquals(3, pages)
            assertEquals(48, seen.size)
            assertEquals(seen.size, seen.map { it.id }.toSet().size)
            assertNull(cursor)
        }
}

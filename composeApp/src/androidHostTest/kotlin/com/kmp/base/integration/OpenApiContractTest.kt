package com.kmp.base.integration

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.util.AccountRemoval
import com.kmp.base.core.common.util.Secret
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.NetworkResult
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.core.network.showcase.DemoServerConfig
import com.kmp.base.core.network.transformer.StandardRestTransformer
import com.kmp.base.data.DeviceRemoteDataSource
import com.kmp.base.data.RemoteAccountRemover
import com.kmp.base.diagnostics.CrashReport
import com.kmp.base.feature.ServerRemoteConfigProvider
import com.kmp.base.feature.login.data.model.LoginRequest
import com.kmp.base.feature.login.data.remote.LoginRemoteDataSource
import com.kmp.base.feature.portfolio.data.repository.RemotePortfolioRepository
import com.kmp.base.feature.user.data.remote.UserRemoteDataSource
import com.kmp.base.feature.wallet.data.Account
import com.kmp.base.feature.wallet.data.TransferResult
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The app's real clients against the demo server, with doc/backend/openapi.yaml in between. */
class OpenApiContractTest {
    private class Tokens : TokenProvider {
        var access: String? = null
        var refresh: String? = null
        var signedOut = false

        override suspend fun getAccessToken() = access

        override suspend fun getRefreshToken() = refresh

        override suspend fun updateAccessToken(newToken: String) {
            access = newToken
        }

        override suspend fun updateRefreshToken(newToken: String) {
            refresh = newToken
        }

        override suspend fun clearTokens() {
            access = null
            refresh = null
        }

        override suspend fun notifyUnauthenticated() {
            signedOut = true
        }
    }

    private val contract = OpenApiContract()
    private val chaos = ChaosController()
    private val config = DemoServerConfig()
    private val server = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos, serverConfig = config)
    private val errors = ConfigurableErrorNormalizer()

    /** One device: its own tokens, the same server. */
    private inner class Device(
        engine: MockEngine = server,
    ) {
        val tokens = Tokens()
        val client = NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = tokens,
            authConfig = AuthConfig(
                publicPaths = setOf(
                    "/v1/auth/login",
                    "/v1/auth/token/refresh",
                    DemoServerConfig.CONFIG_PATH,
                    "/v1/diagnostics/crashes",
                ),
            ),
            json = Json { ignoreUnknownKeys = true },
            engine = contract.checking(engine),
        )
        val wallet = WalletRemoteDataSource(client, errors)
        val phone = DeviceRemoteDataSource(client, errors, StandardRestTransformer(), "ios")

        suspend fun signIn(password: String = "Password1") {
            val request = LoginRequest("a@example.com", Secret(password.toCharArray()))
            val answer = LoginRemoteDataSource(client, errors).login(request)
            (answer as? NetworkResult.Success)?.data?.let {
                tokens.access = it.accessToken
                tokens.refresh = it.refreshToken
            }
        }

        suspend fun send(
            minor: Long,
            key: String,
        ) = wallet.transfer("p-ava", Money(minor, Currency.USD), "Lunch", key)
    }

    @Test
    fun `every documented call works between the app and the demo server`() =
        runTest {
            val device = Device()
            device.signIn(MockNetworkEngine.REJECTED_PASSWORD)
            device.signIn()
            chaos.expireNextToken()
            device.wallet.accounts()
            device.wallet.payees()
            device.wallet.transactions(cursor = null, limit = 20)
            device.wallet.transactions(cursor = "20", limit = 50)
            device.send(2_500, "k-1")
            RemotePortfolioRepository(device.client, errors).getPortfolio().first { it is DataResult.Success }
            UserRemoteDataSource(device.client, errors, AppFlavor.STAGING).getProfile(2)
            config.set("transfers_enabled", "true")
            ServerRemoteConfigProvider(device.client, errors, StandardRestTransformer(), "ios").refresh()
            device.phone.registerPushToken("token")
            device.phone.verify(checkNotNull(device.phone.challenge()), "token", "key")
            device.phone.sendCrashReport(
                CrashReport("1", "kotlin", "ios", "1.0.0", "42", "18.2", 1_767_225_600_000, "Boom", "at main"),
            )
            device.client.revokeSession(checkNotNull(device.tokens.refresh))
            device.signIn()
            RemoteAccountRemover(device.client, mockk<SessionManager>(relaxed = true)) { true }.deleteAccount()

            contract.assertKept()
            val called = contract.exercised.map { it.substringBeforeLast(' ') }.toSet()
            assertEquals(contract.operations, called, "documented calls the app or the demo server does not make")
        }

    @Test
    fun `a key names one transfer, however often it is sent`() =
        runTest {
            val device = Device()
            device.signIn()
            val first = assertIs<TransferResult.Sent>(device.send(2_500, "k-1"))
            val again = assertIs<TransferResult.Sent>(device.send(2_500, "k-1"))
            val other = assertIs<TransferResult.Rejected>(device.send(9_900, "k-1"))

            assertEquals(first.transaction, again.transaction)
            assertEquals("idempotency_key_reused", other.code)
            val accounts = assertIs<NetworkResult.Success<List<Account>>>(
                device.wallet.accounts(),
            )
            assertEquals(Money(1_281_750, Currency.USD), accounts.data?.first()?.balance)
            contract.assertKept()
        }

    @Test
    fun `refused transfers are documented answers`() =
        runTest {
            val device = Device()
            device.signIn()
            assertIs<TransferResult.InsufficientFunds>(device.send(99_999_999, "k-1"))
            config.set("transfers_enabled", "false")
            assertIs<TransferResult.Paused>(device.send(100, "k-2"))

            assertTrue("POST /v1/wallet/transfers 422" in contract.exercised)
            assertTrue("POST /v1/wallet/transfers 423" in contract.exercised)
            contract.assertKept()
        }

    @Test
    fun `a revoked session opens nothing and cannot be renewed`() =
        runTest {
            val device = Device()
            device.signIn()
            val stolen = Device()
            stolen.tokens.access = device.tokens.access
            stolen.tokens.refresh = device.tokens.refresh

            assertTrue(device.client.revokeSession(checkNotNull(device.tokens.refresh)))

            assertIs<NetworkResult.Error>(stolen.wallet.accounts())
            assertTrue(stolen.tokens.signedOut)
            assertTrue("POST /v1/auth/token/refresh 401" in contract.exercised)
            device.signIn()
            assertIs<NetworkResult.Success<*>>(device.wallet.accounts())
            contract.assertKept()
        }

    @Test
    fun `deleting the account ends its sessions on every device`() =
        runTest {
            val phone = Device()
            val tablet = Device()
            phone.signIn()
            tablet.signIn()

            val removal = RemoteAccountRemover(phone.client, mockk(relaxed = true)) { true }.deleteAccount()

            assertEquals(AccountRemoval.DELETED, removal)
            assertIs<NetworkResult.Error>(tablet.wallet.accounts())
            assertTrue(tablet.tokens.signedOut)
            contract.assertKept()
        }

    // The guard itself: a server that drifts from the contract must be reported.
    @Test
    fun `a broken answer, status or path is caught`() =
        runTest {
            val json = headersOf("Content-Type", "application/json")
            val body = """{"data": {"accounts": [{"currency": "USD", "balanceMinor": 12.5}]}}"""
            val decimals = MockEngine { respond(body, HttpStatusCode.OK, json) }
            Device(decimals).apply { tokens.access = "t" }.wallet.accounts()
            assertFailsWith<ContractViolation> { contract.assertKept() }
            contract.violations.clear()

            Device(MockEngine { respond("", HttpStatusCode.Gone) }).apply { tokens.access = "t" }.wallet.payees()
            assertFailsWith<ContractViolation> { contract.assertKept() }
            contract.violations.clear()

            Device().client.revokeSession("")
            assertFailsWith<ContractViolation> { contract.assertKept() }
        }
}

package com.kmp.base.feature.showcase.presentation

import com.kmp.base.core.common.notification.PushNotificationDispatcher
import com.kmp.base.core.common.notification.PushNotificationHandler
import com.kmp.base.core.common.notification.PushPayload
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import com.kmp.base.core.common.mvi.GlobalMviObserver
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.feature.showcase.api.SecurityFact
import com.kmp.base.feature.showcase.api.SecurityStatus
import com.kmp.base.feature.showcase.data.ProbeOutcome
import com.kmp.base.feature.showcase.data.ShowcaseProbe
import com.kmp.base.feature.showcase.data.XRay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ShowcaseViewModelTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val tools = ShowcaseTools.forEnvironment(Environment.DEMO)
    private val chaos = tools.chaos!!
    private val probe = ShowcaseProbe(
        NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = Tokens,
            authConfig = AuthConfig.commonRestPattern(),
            json = Json { ignoreUnknownKeys = true },
            engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos),
            connectivityChecker = { !chaos.state.value.offline },
            networkInspector = tools.inspector,
        ),
        ConfigurableErrorNormalizer(),
    )
    private val fact = SecurityFact("Local database", "SQLCipher 4", "PRAGMA cipher_version", SecurityStatus.ACTIVE)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    private val opened = mutableListOf<ViewModel>()

    // Their work runs on real threads. Left running, it would reach Dispatchers.Main after the
    // reset and fail whichever test happens to come next.
    @AfterTest
    fun tearDown() {
        runTest {
            opened.forEach {
                it.viewModelScope.coroutineContext.job
                    .cancelAndJoin()
            }
        }
        GlobalMviObserver.timeline = null
        Dispatchers.resetMain()
    }

    private fun viewModel(): ShowcaseViewModel {
        val vm = ShowcaseViewModel(tools, probe, XRay.install(tools)) { listOf(fact) }
        opened += vm
        return vm
    }

    @Test
    fun aTestPushGoesThroughTheRealDispatcherAndIsDroppedWhenSignedOut() =
        runTest {
            val shown = mutableListOf<PushPayload>()
            var signedIn = true
            val dispatcher = PushNotificationDispatcher(
                listOf(
                    object : PushNotificationHandler {
                        override fun handle(payload: PushPayload): Boolean {
                            if (signedIn) shown += payload
                            return signedIn
                        }
                    },
                ),
            )
            val vm = ShowcaseViewModel(tools, probe, XRay.install(tools), pushes = dispatcher) { listOf(fact) }

            vm.sendTestPush()
            assertEquals(true, vm.state.first { it.lastPushDelivered != null }.lastPushDelivered)
            assertEquals("kmpbase://wallet", shown.single().deepLink)

            signedIn = false
            vm.sendTestPush()
            assertEquals(false, vm.state.first { it.lastPushDelivered == false }.lastPushDelivered)
            assertEquals(1, shown.size)
        }

    @Test
    fun remoteConfigSwitchesEditTheServersValuesAndResetClearsThem() =
        runTest {
            val vm = ShowcaseViewModel(tools, probe, XRay.install(tools), currentBuild = 7L) { listOf(fact) }
            opened += vm
            val config = tools.serverConfig!!

            vm.setTransfersPaused(true)
            vm.setUpdateRequired(true)
            vm.setOfflineTransfers(true)
            val state = vm.state.first { it.transfersPaused && it.updateRequired && it.offlineTransfers }
            val served = mapOf(
                "transfers_enabled" to "false",
                "min_app_version_code" to "8",
                "offline_transfers" to "true",
            )
            assertEquals(served, config.values.value)
            assertEquals(config.values.value, state.serverConfig)

            vm.resetAll()
            assertTrue(
                vm.state
                    .first { !it.transfersPaused && !it.updateRequired }
                    .serverConfig
                    .isEmpty()
            )
            assertTrue(config.values.value.isEmpty())
        }

    @Test
    fun aProbeIsRecordedAndShowsUpInTheNetworkLog() =
        runTest {
            val vm = viewModel()
            vm.runProbe()
            val state = vm.state.first { it.lastProbe != null && it.events.isNotEmpty() }

            assertEquals(ProbeOutcome.SUCCESS, state.lastProbe?.outcome)
            assertEquals(CircuitBreaker.State.CLOSED, state.breaker)
            vm.clearLog()
            assertTrue(
                vm.state
                    .first { it.events.isEmpty() }
                    .events
                    .isEmpty()
            )
        }

    @Test
    fun faultSwitchesReachTheChaosControllerAndResetClearsThem() =
        runTest {
            val vm = viewModel()
            vm.setOffline(true)
            vm.setServerErrors(true)
            vm.setExtraLatency(1_500)
            vm.expireNextToken()
            val faulty = vm.state.first { it.chaos.offline && it.chaos.serverErrors && it.chaos.extraLatencyMs > 0 }
            assertEquals(1_500, faulty.chaos.extraLatencyMs)

            vm.resetAll()
            val calm = vm.state.first { it.chaos.isCalm && it.lastProbe == null }
            assertEquals(CircuitBreaker.State.CLOSED, calm.breaker)
        }

    @Test
    fun labelsAndSecurityFactsFlowIntoTheState() =
        runTest {
            val vm = viewModel()
            vm.setLabels(true)
            vm.readSecurityFacts()

            val state = vm.state.first { it.labels && it.securityFacts != null }
            assertEquals(listOf(fact), state.securityFacts)
            assertEquals(false, state.readingFacts)
            vm.clearTimeline()
            assertTrue(vm.timeline.value.isEmpty())
        }

    @Test
    fun aBrokenFactSourceEndsTheReadInsteadOfSpinning() =
        runTest {
            val vm = ShowcaseViewModel(tools, probe, XRay.install(tools)) { error("keystore unavailable") }
            opened += vm
            vm.readSecurityFacts()

            val state = vm.state.first { !it.readingFacts }
            assertNull(state.securityFacts)
        }
}

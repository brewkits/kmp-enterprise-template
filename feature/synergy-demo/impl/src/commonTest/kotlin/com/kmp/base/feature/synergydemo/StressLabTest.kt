package com.kmp.base.feature.synergydemo

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.feature.synergydemo.data.StressLab
import com.kmp.base.feature.synergydemo.presentation.SynergyDemoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class StressLabTest {
    private class Tokens : TokenProvider {
        var refreshes = 0

        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) {
            refreshes++
        }

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val tokens = Tokens()

    private fun lab(environment: Environment): StressLab {
        val tools = ShowcaseTools.forEnvironment(environment)
        val client = NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = tokens,
            authConfig = AuthConfig.commonRestPattern(),
            json = Json { ignoreUnknownKeys = true },
            // Latency so the ten calls overlap, as they do in the app.
            engine = MockNetworkEngine.get(simulatedLatencyMs = 150L, chaos = tools.chaos),
            connectivityChecker = { true },
            networkInspector = tools.inspector,
        )
        return StressLab(client, ConfigurableErrorNormalizer(), tools)
    }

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
        Dispatchers.resetMain()
    }

    @Test
    fun aRefreshStormIsContainedToOneRefresh() =
        runTest {
            val result = lab(Environment.DEMO).refreshStorm()

            assertEquals(10, result.calls)
            assertEquals(10, result.unauthorized)
            assertEquals(1, result.refreshes)
            assertEquals(10, result.succeeded)
            assertEquals(1, tokens.refreshes)
        }

    @Test
    fun theServerDrivenTreeComesFromTheServer() =
        runTest {
            val tree = lab(Environment.DEMO).serverDrivenHome()!!

            assertEquals("column", tree.type)
            val button = tree.children!!.single { it.type == "button" }
            assertEquals("kmpbase://miniapp/splitbill", button.props!!["actionUrl"]!!.jsonPrimitive.content)
        }

    @Test
    fun aLargeParseDecodesEveryItem() =
        runTest {
            val result = lab(Environment.DEMO).parseQuotes(count = 2_000)

            assertEquals(2_000, result.items)
            assertTrue(result.bytes > 2_000 * 20)
        }

    @Test
    fun stormsNeedADemoBuild() =
        runTest {
            assertFalse(lab(Environment.STAGING).canStorm)
            val vm = SynergyDemoViewModel(lab(Environment.STAGING))
            opened += vm
            assertFalse(vm.state.value.stormAvailable)
            vm.runRefreshStorm()
            assertEquals(null, vm.state.value.storm)
        }

    @Test
    fun theViewModelReportsEachLab() =
        runTest {
            val vm = SynergyDemoViewModel(lab(Environment.DEMO))
            opened += vm
            vm.runRefreshStorm()
            vm.loadServerDrivenUi()
            vm.runParse()

            val state = vm.state.first { it.storm != null && it.sdui != null && it.parse != null }
            assertEquals(1, state.storm?.refreshes)
            assertEquals(10_000, state.parse?.items)
        }
}

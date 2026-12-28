package com.kmp.base.feature.showcase.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.kmp.base.core.common.mvi.GlobalMviObserver
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.core.ui.testing.ScreenAccessibilityTest
import com.kmp.base.feature.showcase.api.SecurityFact
import com.kmp.base.feature.showcase.api.SecurityStatus
import com.kmp.base.feature.showcase.data.ShowcaseProbe
import com.kmp.base.feature.showcase.data.XRay
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The panel that shows the app's defences working: each control does what its label says. */
class ShowcaseOverlayTest(
    fontScale: Float,
) : ScreenAccessibilityTest(fontScale) {
    private val tools = ShowcaseTools.forEnvironment(Environment.DEMO)
    private val chaos = tools.chaos!!
    private val probe = ShowcaseProbe(
        NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = mockk(relaxed = true) { coEvery { getAccessToken() } returns "valid_access_token" },
            authConfig = AuthConfig.commonRestPattern(),
            json = Json { ignoreUnknownKeys = true },
            engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos),
            connectivityChecker = { !chaos.state.value.offline },
            networkInspector = tools.inspector,
        ),
        ConfigurableErrorNormalizer(),
    )
    private val fact = SecurityFact("Local database", "SQLCipher 4", "PRAGMA cipher_version", SecurityStatus.ACTIVE)
    private val viewModel = ShowcaseViewModel(tools, probe, XRay.install(tools)) { listOf(fact) }

    @After
    fun tearDown() {
        GlobalMviObserver.timeline = null
    }

    private fun openPanel() {
        compose.setContent { Box(Modifier.fillMaxSize()) { ShowcaseOverlayContent(viewModel) } }
        compose.onNodeWithTag("showcase_bubble").performClick()
        waitFor("Under the hood")
    }

    /** The switches show the state, so the next tap has to wait for it to be drawn. */
    private fun waitForState(condition: (ShowcaseState) -> Boolean) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.waitForIdle() // lets Robolectric's main looper deliver the state
            condition(viewModel.state.value)
        }
        compose.waitForIdle()
    }

    private fun toggle(tag: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performClick()
    }

    @Test
    fun faultsAndRemoteConfigFollowTheirSwitches() {
        openPanel()
        toggle("chaos_offline")
        waitForState { it.chaos.offline }
        toggle("chaos_offline")
        waitForState { !it.chaos.offline }

        toggle("config_pause_transfers")
        waitForState { it.transfersPaused }
        toggle("config_offline_transfers")
        waitForState { it.offlineTransfers }

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Reset all faults", substring = true))
        compose.onNodeWithText("Reset all faults", substring = true).performClick()
        waitForState { !it.transfersPaused && !it.offlineTransfers }
    }

    @Test
    fun aTestRequestShowsItsResultAndAppearsInTheNetworkLog() {
        openPanel()
        toggle("showcase_probe")
        waitForState { it.lastProbe != null && !it.probing }

        compose.onNodeWithText("Network").performClick()
        waitFor("/v1/showcase/ping")
        assertTrue(
            viewModel.state.value.events
                .isNotEmpty()
        )
    }

    @Test
    fun theCloseButtonClosesThePanel() {
        openPanel()
        compose.onNodeWithTag("showcase_close").performClick()
        compose.waitForIdle()
        compose.onAllNodesWithTag("showcase_close").assertCountEquals(0)
    }

    @Test
    fun theSecurityTabShowsWhatWasRead() {
        openPanel()
        compose.onNodeWithText("Security").performClick()
        waitFor("SQLCipher 4")
        compose.onNodeWithText("MVI").performClick()
        compose.waitForIdle()
        assertEquals(listOf(fact), viewModel.state.value.securityFacts)
    }
}

package com.kmp.base.feature.showcase.data

import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.resilience.CircuitBreaker
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.core.network.showcase.NetworkInspector
import com.kmp.base.feature.showcase.presentation.probeSummary
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShowcaseProbeTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val chaos = ChaosController()
    private val inspector = NetworkInspector()
    private val probe = ShowcaseProbe(
        NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = Tokens,
            authConfig = AuthConfig.commonRestPattern(),
            json = Json { ignoreUnknownKeys = true },
            engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos),
            connectivityChecker = { !chaos.state.value.offline },
            networkInspector = inspector,
        ),
        ConfigurableErrorNormalizer(),
    )

    @Test
    fun `a calm server answers the probe`() =
        runTest {
            assertEquals(ProbeOutcome.SUCCESS, probe.ping().outcome)
            assertEquals(CircuitBreaker.State.CLOSED, probe.breakerState())
        }

    @Test
    fun `offline is reported as such`() =
        runTest {
            chaos.setOffline(true)

            assertEquals(ProbeOutcome.OFFLINE, probe.ping().outcome)
        }

    @Test
    fun `the breaker opens after three failed calls and then spares the server`() =
        runTest {
            chaos.setServerErrors(true)
            repeat(ShowcaseProbe.BREAKER_THRESHOLD) {
                assertEquals(ProbeOutcome.SERVER_ERROR, probe.ping().outcome)
            }
            assertEquals(CircuitBreaker.State.OPEN, probe.breakerState())
            val sentBefore = inspector.events.value.size

            assertEquals(ProbeOutcome.CIRCUIT_OPEN, probe.ping().outcome)
            assertEquals(sentBefore, inspector.events.value.size, "an open circuit sends nothing")

            probe.resetBreaker()
            chaos.reset()
            assertEquals(ProbeOutcome.SUCCESS, probe.ping().outcome)
        }

    @Test
    fun `every outcome has a summary`() {
        assertTrue(probeSummary(null).isNotBlank())
        ProbeOutcome.entries.forEach { outcome ->
            assertTrue(probeSummary(ProbeResult(outcome, 12, 503)).contains("12 ms"), outcome.name)
        }
    }
}

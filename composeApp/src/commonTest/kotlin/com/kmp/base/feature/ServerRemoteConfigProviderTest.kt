package com.kmp.base.feature

import com.kmp.base.MapStorage
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.feature.Feature
import com.kmp.base.core.feature.RemoteFeatureToggleService
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.network.showcase.ChaosController
import com.kmp.base.core.network.showcase.DemoServerConfig
import com.kmp.base.core.network.transformer.StandardRestTransformer
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ServerRemoteConfigProviderTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val server = DemoServerConfig()
    private val chaos = ChaosController()
    private val provider = provider(storage = null)

    private fun provider(storage: com.kmp.base.core.storage.SecureStorage?) =
        ServerRemoteConfigProvider(
            NetworkClient(
                environment = Environment.DEMO,
                tokenProvider = Tokens,
                authConfig = AuthConfig.commonRestPattern(),
                json = Json { ignoreUnknownKeys = true },
                engine = MockNetworkEngine.get(simulatedLatencyMs = 0L, chaos = chaos, serverConfig = server),
                connectivityChecker = { !chaos.state.value.offline },
            ),
            ConfigurableErrorNormalizer(),
            StandardRestTransformer(),
            platform = "ios",
            storage = storage,
        )

    private val toggles = RemoteFeatureToggleService(remote = provider)

    @Test
    fun aFlagChangedOnTheServerAppliesAfterTheNextFetch() =
        runTest {
            assertTrue(toggles.isEnabled(Feature.TRANSFERS_ENABLED))
            server.set("transfers_enabled", "false")
            server.set("min_app_version_code", "42")
            // Not before the app fetches.
            assertTrue(toggles.isEnabled(Feature.TRANSFERS_ENABLED))

            val before = toggles.revision.value
            assertTrue(toggles.refresh())
            assertFalse(toggles.isEnabled(Feature.TRANSFERS_ENABLED))
            assertEquals(42L, toggles.getLong(Feature.MIN_APP_VERSION))
            assertEquals(before + 1, toggles.revision.value)

            // Removed on the server: back to the built-in default.
            server.set("transfers_enabled", null)
            toggles.refresh()
            assertTrue(toggles.isEnabled(Feature.TRANSFERS_ENABLED))
        }

    @Test
    fun aFailedFetchKeepsTheLastGoodValues() =
        runTest {
            server.set("transfers_enabled", "false")
            toggles.refresh()

            chaos.setOffline(true)
            assertFalse(toggles.refresh())
            assertFalse(toggles.isEnabled(Feature.TRANSFERS_ENABLED))
        }

    @Test
    fun theLastGoodValuesSurviveARestartWhileOffline() =
        runTest {
            val storage = MapStorage()
            server.set("min_app_version_code", "42")
            RemoteFeatureToggleService(remote = provider(storage)).refresh()

            chaos.setOffline(true)
            val restarted = RemoteFeatureToggleService(remote = provider(storage))
            assertTrue(restarted.refresh())
            assertEquals(42L, restarted.getLong(Feature.MIN_APP_VERSION))
            // Restored once; after that a failed fetch is reported as one.
            assertFalse(restarted.refresh())
        }
}

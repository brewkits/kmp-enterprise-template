package com.kmp.base.feature.wallet.presentation

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.wallet.data.InMemoryWalletCache
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import org.junit.Rule
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Screen-reader labels on every clickable element of the wallet screens (see [accessibilityViolations]). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WalletAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
    }

    private val remote = WalletRemoteDataSource(
        NetworkClient(
            environment = Environment.DEMO,
            tokenProvider = Tokens,
            authConfig = AuthConfig.commonRestPattern(),
            json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true },
            engine = MockNetworkEngine.get(simulatedLatencyMs = 0L),
            connectivityChecker = { true },
        ),
        ConfigurableErrorNormalizer(),
    )

    private val portfolio = object : PortfolioRepository {
        private val info = PortfolioInfo(Money(5_544_750), Money(0), Money(0), 0.0, persistentListOf())

        override fun getPortfolio() = flowOf(DataResult.Success(info))
    }

    private fun waitFor(text: String) =
        compose.waitUntil(timeoutMillis = 10_000) {
            val matcher = hasText(text, substring = true) or hasContentDescription(text, substring = true)
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }

    @Test
    fun theWalletPassesAccessibilityChecks() {
        val viewModel = WalletViewModel(remote, portfolio, InMemoryWalletCache())
        compose.setContent { WalletScreen(viewModel) }
        waitFor("Recent activity")
        compose.waitForIdle()

        assertEquals(emptyList<String>(), compose.accessibilityViolations())
    }

    @Test
    fun theSendSheetPassesAccessibilityChecks() {
        val viewModel = WalletViewModel(remote, portfolio, InMemoryWalletCache())
        compose.setContent { WalletScreen(viewModel) }
        waitFor("Recent activity")
        viewModel.openSend()
        waitFor("Ava Lindqvist")
        compose.waitForIdle()

        assertEquals(emptyList<String>(), compose.accessibilityViolations())
    }

    @Test
    fun theHistoryPassesAccessibilityChecks() {
        // It used to fail: the back button had no content description.
        val viewModel = ActivityViewModel(remote)
        compose.setContent { ActivityScreen(viewModel) }
        waitFor("Orchard Foods Market")
        compose.waitForIdle()

        assertEquals(emptyList<String>(), compose.accessibilityViolations())
    }

    // The check must bite: an unlabeled icon button is exactly what it exists to catch.
    @Test
    fun theCheckCatchesAnUnlabeledButton() {
        compose.setContent { Box(Modifier.size(48.dp).clickable { }) }

        assertEquals(1, compose.accessibilityViolations().size)
    }

    @Test
    fun aLabelledButtonOfTheRightSizePasses() {
        compose.setContent {
            Box(Modifier.size(48.dp).semantics { contentDescription = "Close" }.clickable { })
        }

        assertEquals(emptyList<String>(), compose.accessibilityViolations())
    }
}

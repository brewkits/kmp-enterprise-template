package com.kmp.base.feature.wallet.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.mvi.UiAction
import com.kmp.base.core.error.normalizer.ConfigurableErrorNormalizer
import com.kmp.base.core.network.AuthConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.TokenProvider
import com.kmp.base.core.ui.mvi.LocalUiActionHandler
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.wallet.api.WalletActivityRoute
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The wallet screens against the demo server, as a user would drive them. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WalletScreensTest {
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
        private val none = Money.zero(Currency.USD)
        private val info = PortfolioInfo(Money(5_544_750, Currency.USD), none, none, 0.0, persistentListOf())

        override fun getPortfolio() = flowOf(DataResult.Success(info))
    }

    private fun waitForText(text: String) =
        compose.waitUntil(timeoutMillis = 10_000) {
            // Transaction rows merge into one content description for screen readers.
            val matcher = hasText(text, substring = true) or hasContentDescription(text, substring = true)
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }

    @Test
    fun showsBalancesInvestmentsAndRecentActivity() {
        val viewModel = WalletViewModel(
            remote,
            portfolio,
            com.kmp.base.feature.wallet.data
                .InMemoryWalletCache()
        )
        compose.setContent { WalletScreen(viewModel) }

        waitForText("$12,842.50")
        waitForText("Orchard Foods Market")
        compose.onNodeWithText("€3,420.10").assertExists()
        compose.onNodeWithText("$55,447.50").assertExists()
    }

    @Test
    fun sendingMoneyShowsAReceiptAndTheNewBalance() {
        val viewModel = WalletViewModel(
            remote,
            portfolio,
            com.kmp.base.feature.wallet.data
                .InMemoryWalletCache()
        )
        compose.setContent { WalletScreen(viewModel) }
        waitForText("$12,842.50")

        compose.onNodeWithTag("wallet_send").performClick()
        waitForText("Ava Lindqvist")
        compose.onNodeWithText("Ava Lindqvist").performClick()
        compose.onNodeWithTag("send_amount").performTextInput("25")
        compose.onNodeWithTag("send_submit").performClick()
        // The review step: what will be sent, then Confirm.
        waitForText("To Ava Lindqvist")
        compose.onNodeWithTag("send_confirm").performClick()

        waitForText("Sent $25.00 to Ava Lindqvist")
        waitForText("$12,817.50")
    }

    @Test
    fun aBadAmountIsExplainedInTheSheet() {
        val viewModel = WalletViewModel(
            remote,
            portfolio,
            com.kmp.base.feature.wallet.data
                .InMemoryWalletCache()
        )
        compose.setContent { WalletScreen(viewModel) }
        waitForText("$12,842.50")

        compose.onNodeWithTag("wallet_send").performClick()
        waitForText("Kofi Mensah")
        compose.onNodeWithText("Kofi Mensah").performClick()
        compose.onNodeWithTag("send_amount").performTextInput("1.234")
        compose.onNodeWithTag("send_submit").performClick()

        waitForText("valid USD amount")
    }

    @Test
    fun seeAllAsksTheHostToOpenTheHistory() {
        val actions = mutableListOf<UiAction>()
        val viewModel = WalletViewModel(
            remote,
            portfolio,
            com.kmp.base.feature.wallet.data
                .InMemoryWalletCache()
        )
        compose.setContent {
            CompositionLocalProvider(LocalUiActionHandler provides { actions += it }) {
                WalletScreen(viewModel)
            }
        }
        waitForText("See all")

        compose.onNodeWithText("See all").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { actions.isNotEmpty() }

        assertEquals(UiAction.Navigate(WalletActivityRoute), actions.single())
    }

    @Test
    fun theHistoryShowsDaysAndTransactions() {
        val viewModel = ActivityViewModel(remote)
        compose.setContent { ActivityScreen(viewModel) }

        // Opens on the newest transaction, and only the first page is fetched.
        waitForText("Orchard Foods Market, -$64.30")
        compose.waitForIdle()
        assertEquals(ActivityViewModel.PAGE_SIZE, viewModel.state.value.page.items.size)
    }

    @Test
    fun scrollingToTheEndLoadsEveryPage() {
        val viewModel = ActivityViewModel(remote)
        compose.setContent { ActivityScreen(viewModel) }
        waitForText("Orchard Foods Market, -$64.30")

        compose.waitUntil(timeoutMillis = 20_000) {
            compose.onNode(hasScrollAction()).performScrollToIndex(lastIndex())
            viewModel.state.value.page.isLastPage
        }
        compose.onNode(hasScrollAction()).performScrollToIndex(lastIndex())
        waitForText("That’s everything.")
        assertEquals(48, viewModel.state.value.page.items.size)
    }

    private fun lastIndex(): Int {
        val list = compose.onNode(hasScrollAction()).fetchSemanticsNode()
        return list.config[androidx.compose.ui.semantics.SemanticsProperties.CollectionInfo].rowCount - 1
    }
}

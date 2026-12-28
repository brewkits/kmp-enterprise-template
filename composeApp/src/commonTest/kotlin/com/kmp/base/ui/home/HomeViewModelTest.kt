package com.kmp.base.ui.home

import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.ui.model.HomeTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
internal class HomeViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var viewModel: HomeViewModel

    private class FakeSessionManager(
        private val userIdValue: String? = null
    ) : SessionManager {
        override val isLoggedIn = userIdValue != null
        override val userId get() = userIdValue

        override fun onLoginSuccess(userId: String?) {
            // No-op for testing
        }

        override suspend fun logout() {
            // No-op for testing
        }
    }

    @BeforeTest
    internal fun setup() {
        Dispatchers.setMain(testDispatcher)
        viewModel = HomeViewModel(FakeSessionManager("user-test"))
    }

    @AfterTest
    internal fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    internal fun `default tab is WALLET`() {
        assertEquals(HomeTab.WALLET, viewModel.state.value.selectedTab)
    }

    @Test
    internal fun `selectTab updates state`() =
        runTest {
            viewModel.selectTab(HomeTab.PORTFOLIO)
            assertEquals(HomeTab.PORTFOLIO, viewModel.state.value.selectedTab)

            viewModel.selectTab(HomeTab.SETTINGS)
            assertEquals(HomeTab.SETTINGS, viewModel.state.value.selectedTab)
        }

    @Test
    internal fun `tab names from deep links select the tab`() =
        runTest {
            viewModel.selectTabByName("market")
            assertEquals(HomeTab.MARKET, viewModel.state.value.selectedTab)
            viewModel.selectTabByName("wallet")
            assertEquals(HomeTab.WALLET, viewModel.state.value.selectedTab)
        }

    @Test
    internal fun `initFromSession loads userId from session`() =
        runTest {
            assertNull(viewModel.state.value.userId)
            viewModel.initFromSession()
            assertEquals("user-test", viewModel.state.value.userId)
        }

    @Test
    internal fun `initFromSession is idempotent - does not overwrite existing userId`() =
        runTest {
            viewModel.initFromSession()
            val firstUserId = viewModel.state.value.userId
            viewModel.initFromSession()
            assertEquals(firstUserId, viewModel.state.value.userId)
        }
}

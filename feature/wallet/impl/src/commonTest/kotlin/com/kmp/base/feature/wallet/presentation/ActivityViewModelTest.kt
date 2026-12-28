package com.kmp.base.feature.wallet.presentation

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
import com.kmp.base.feature.wallet.data.WalletRemoteDataSource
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
class ActivityViewModelTest {
    private object Tokens : TokenProvider {
        override suspend fun getAccessToken() = "valid_access_token"

        override suspend fun updateAccessToken(newToken: String) = Unit

        override suspend fun getRefreshToken() = "valid_refresh_token"

        override suspend fun updateRefreshToken(newToken: String) = Unit

        override suspend fun clearTokens() = Unit

        override suspend fun notifyUnauthenticated() = Unit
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
    fun pagesThroughTheWholeHistoryAndStops() =
        runTest {
            val vm = ActivityViewModel(
                WalletRemoteDataSource(
                    NetworkClient(
                        environment = Environment.DEMO,
                        tokenProvider = Tokens,
                        authConfig = AuthConfig.commonRestPattern(),
                        json = Json { ignoreUnknownKeys = true },
                        engine = MockNetworkEngine.get(simulatedLatencyMs = 0L),
                        connectivityChecker = { true },
                    ),
                    ConfigurableErrorNormalizer(),
                ),
            )
            opened += vm
            vm.state.first { it.page.items.size == 20 && !it.page.isLoading }
            vm.loadMore()
            vm.state.first { it.page.items.size == 40 && !it.page.isLoading }
            vm.loadMore()
            val last = vm.state.first { it.page.items.size == 48 && !it.page.isLoading }

            assertTrue(last.page.isLastPage)
            assertNull(last.cursor)
            vm.loadMore()
            assertEquals(48, vm.state.value.page.items.size)
            assertTrue(groupByDay(last.page.items).size > 1)
        }
}

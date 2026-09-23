package com.kmp.base.feature.market.presentation

import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import com.kmp.base.feature.market.api.repository.MarketRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MarketViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeMarketRepository : MarketRepository {
        private val _connectionState = MutableStateFlow<WebSocketConnectionState>(
            WebSocketConnectionState.Disconnected
        )
        override val connectionState: StateFlow<WebSocketConnectionState> =
            _connectionState.asStateFlow()

        // Replay=1 is critical to avoid missing emissions before VM starts collecting
        private val _flow = MutableSharedFlow<List<MarketItem>>(replay = 1)

        override fun getMarketStream(): Flow<List<MarketItem>> = _flow

        fun emit(items: List<MarketItem>) {
            _flow.tryEmit(items)
        }

        fun setConnectionState(state: WebSocketConnectionState) {
            _connectionState.value = state
        }
    }

    private lateinit var repository: FakeMarketRepository
    private lateinit var viewModel: MarketViewModel

    @BeforeTest
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeMarketRepository()
        viewModel = MarketViewModel(
            marketRepository = repository,
            backgroundDispatcher = testDispatcher,
            sampleIntervalMs = 0L,
        )
    }

    @AfterTest
    fun tearDown() {
        viewModel.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is loading with disconnected connection state`() =
        runTest(testDispatcher) {
            assertTrue(viewModel.state.value.isLoading)
            assertTrue(
                viewModel.state.value.items
                    .isEmpty()
            )
            assertEquals(WebSocketConnectionState.Disconnected, viewModel.state.value.connectionState)
        }

    @Test
    fun `first emission clears loading state`() =
        runTest(testDispatcher) {
            val items = listOf(MarketItem("1", "BTC", "Bitcoin", 50000.0, 0.0, 0.0, 100L))
            repository.emit(items)

            val state = viewModel.state.value
            assertEquals(false, state.isLoading)
            assertEquals(1, state.items.size)
            assertEquals("BTC", state.items[0].symbol)
        }

    @Test
    fun `multiple updates update state sequentially`() =
        runTest(testDispatcher) {
            repository.emit(listOf(MarketItem("1", "BTC", "Bitcoin", 50000.0, 0.0, 0.0, 100L)))
            repository.emit(listOf(MarketItem("1", "BTC", "Bitcoin", 51000.0, 0.0, 0.0, 100L)))
            repository.emit(listOf(MarketItem("1", "BTC", "Bitcoin", 52000.0, 0.0, 0.0, 100L)))

            assertEquals(
                52000.0,
                viewModel.state.value.items[0]
                    .currentPrice
            )
        }

    @Test
    fun `connection state transitions are reflected in MVI state`() =
        runTest(testDispatcher) {
            repository.setConnectionState(WebSocketConnectionState.Connecting)
            assertEquals(WebSocketConnectionState.Connecting, viewModel.state.value.connectionState)

            repository.setConnectionState(WebSocketConnectionState.Connected)
            assertEquals(WebSocketConnectionState.Connected, viewModel.state.value.connectionState)

            val error = RuntimeException("timeout")
            repository.setConnectionState(WebSocketConnectionState.Error(error))
            val errorState = viewModel.state.value.connectionState
            assertTrue(errorState is WebSocketConnectionState.Error)

            repository.setConnectionState(WebSocketConnectionState.Reconnecting(attemptNumber = 1, delayMs = 2000L))
            val reconnectState = viewModel.state.value.connectionState
            assertTrue(reconnectState is WebSocketConnectionState.Reconnecting)
            assertEquals(1, (reconnectState as WebSocketConnectionState.Reconnecting).attemptNumber)
        }
}

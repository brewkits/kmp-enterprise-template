package com.kmp.base.feature.market.presentation

import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.model.WebSocketConnectionState
import com.kmp.base.feature.market.api.repository.MarketRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.sample

@Immutable
data class MarketState(
    val items: ImmutableList<MarketItem> = persistentListOf(),
    val isLoading: Boolean = true,
    val connectionState: WebSocketConnectionState = WebSocketConnectionState.Disconnected,
) : com.kmp.base.core.common.mvi.PartialSavableState<MarketState> {
    override fun toSavableState(): MarketState {
        // PERF: Exclude the large list of items from SavedState persistence (50KB cap)
        return copy(items = persistentListOf())
    }
}

sealed class MarketSideEffect

@OptIn(FlowPreview::class)
class MarketViewModel(
    private val marketRepository: MarketRepository,
    backgroundDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default,
    private val sampleIntervalMs: Long = 500L,
) : BaseMviViewModel<MarketState, MarketSideEffect>(
        initialState = MarketState(),
        backgroundDispatcher = backgroundDispatcher,
    ) {
    init {
        // Mirror WebSocket connection state into MVI state
        launchEffect {
            marketRepository.connectionState.collect { wsState ->
                execute { reduce { copy(connectionState = wsState) } }
            }
        }

        // PERF: Batch high-frequency updates to prevent MVI Intent Flooding.
        // In production, we sample at 500ms. In tests, we can disable this by passing 0.
        launchEffect {
            marketRepository
                .getMarketStream()
                .let { flow ->
                    if (sampleIntervalMs > 0) flow.sample(sampleIntervalMs) else flow
                }.collect { newItems ->
                    execute {
                        reduce {
                            if (isLoading) {
                                copy(items = newItems.toImmutableList(), isLoading = false)
                            } else {
                                copy(items = newItems.toImmutableList())
                            }
                        }
                    }
                }
        }
    }
}

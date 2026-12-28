package com.kmp.base.feature.portfolio.presentation

import kotlinx.coroutines.flow.onStart
import androidx.compose.runtime.Immutable
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.mvi.BaseMviViewModel
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.repository.MarketRepository
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.user.api.User
import com.kmp.base.feature.user.api.UserRepository
import com.kmp.base.feature.portfolio.data.repository.valuedAt
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.sample

@Immutable
data class PortfolioState(
    val portfolio: PortfolioInfo? = null,
    val username: String = "Guest",
    val isLoading: Boolean = true,
    val error: com.kmp.base.core.error.model.ApiError? = null
) : com.kmp.base.core.common.mvi.PartialSavableState<PortfolioState> {
    override fun toSavableState(): PortfolioState {
        // PERF: Exclude the large portfolio list data from SavedState persistence (50KB cap)
        return copy(portfolio = null)
    }
}

sealed class PortfolioSideEffect

@OptIn(kotlinx.coroutines.FlowPreview::class, com.kmp.base.core.common.mvi.UnsafeMviApi::class)
class PortfolioViewModel(
    private val portfolioRepository: PortfolioRepository,
    private val marketRepository: MarketRepository,
    private val userRepository: UserRepository,
    backgroundDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default,
    private val sampleIntervalMs: Long = 500L
) : BaseMviViewModel<PortfolioState, PortfolioSideEffect>(
        initialState = PortfolioState(),
        backgroundDispatcher = backgroundDispatcher
    ) {
    init {
        loadData()
    }

    private fun loadData() {
        // A throwing source (DB, decryption) ends the combined stream: show an error instead
        // of leaving the screen in its loading state.
        launchEffect(
            onFailure = {
                reduce {
                    copy(
                        isLoading = false,
                        error = com.kmp.base.core.error.model
                            .ApiError(messageKey = "error_generic")
                    )
                }
            }
        ) {
            val portfolioFlow = portfolioRepository.getPortfolio()
            val userFlow = userRepository.getUserFlow().distinctUntilChanged()
            val marketFlow = marketRepository
                .getMarketStream()
                .let { if (sampleIntervalMs > 0) it.sample(sampleIntervalMs) else it }
                // combine waits for every source; without a first value the screen would spin
                // for as long as the live feed is silent or unreachable.
                .onStart { emit(emptyList()) }

            combine(
                portfolioFlow,
                userFlow,
                marketFlow
            ) { portfolioResult: DataResult<PortfolioInfo>, user: User?, marketItems: List<MarketItem> ->
                Triple(portfolioResult, user, marketItems)
            }.collect { (portfolioResult, user, marketItems) ->
                when (portfolioResult) {
                    is DataResult.Loading -> {
                        reduceState { copy(isLoading = true, error = null) }
                    }

                    is DataResult.Success -> {
                        // Idempotent when the repository already applied the same prices.
                        val valued = portfolioResult.data.valuedAt(marketItems)
                        reduceState {
                            copy(
                                isLoading = false,
                                error = null,
                                username = user?.name ?: "Guest",
                                portfolio = valued,
                            )
                        }
                    }

                    is DataResult.Error -> {
                        reduceState { copy(isLoading = false, error = portfolioResult.apiError) }
                    }
                }
            }
        }
    }
}

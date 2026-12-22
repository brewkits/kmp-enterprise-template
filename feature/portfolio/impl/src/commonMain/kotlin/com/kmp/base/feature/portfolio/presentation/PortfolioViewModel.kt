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
import com.kmp.base.core.common.money.Money
import kotlinx.collections.immutable.toImmutableList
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
                        val basePortfolio = portfolioResult.data
                        // One lookup table per tick instead of a linear search per asset.
                        val pricesBySymbol = marketItems.associateBy { it.symbol }
                        val updatedAssets = basePortfolio.assets.map { asset ->
                            // Merge live market price (Double) → Money at boundary
                            val livePrice = pricesBySymbol[asset.symbol]
                                ?.currentPrice
                                ?.let { Money.fromDollars(it) }
                                ?: asset.currentPrice

                            asset.copy(
                                currentPrice = livePrice,
                                totalValue = livePrice.timesDouble(asset.quantity),
                                profitLoss = (livePrice - asset.averagePrice).timesDouble(asset.quantity),
                                profitLossPercent = if (asset.averagePrice.cents != 0L) {
                                    ((livePrice.cents - asset.averagePrice.cents).toDouble() / asset.averagePrice.cents) * 100
                                } else {
                                    0.0
                                }
                            )
                        }

                        val newTotalValue = updatedAssets.fold(Money.ZERO) { acc, a -> acc + a.totalValue }

                        reduceState {
                            copy(
                                isLoading = false,
                                username = user?.name ?: "Guest",
                                portfolio = basePortfolio.copy(
                                    assets = updatedAssets.toImmutableList(),
                                    totalBalance = newTotalValue + basePortfolio.availableCash
                                )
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

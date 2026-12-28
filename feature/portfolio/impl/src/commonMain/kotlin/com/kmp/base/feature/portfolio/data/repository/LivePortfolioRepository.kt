package com.kmp.base.feature.portfolio.data.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Currency
import com.kmp.base.core.common.money.Money
import com.kmp.base.feature.market.api.model.MarketItem
import com.kmp.base.feature.market.api.repository.MarketRepository
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.sample

/**
 * The portfolio valued at live market prices, for every screen that shows it. The Wallet's
 * "Investments" card and the Portfolio tab both read this, so they always show the same figure;
 * before, the card used reference prices and the tab live ones, and the two disagreed.
 */
@OptIn(FlowPreview::class)
class LivePortfolioRepository(
    private val holdings: PortfolioRepository,
    private val market: MarketRepository,
    private val sampleIntervalMs: Long = 500L,
) : PortfolioRepository {
    override fun getPortfolio(): Flow<DataResult<PortfolioInfo>> {
        val prices = market
            .getMarketStream()
            .let { if (sampleIntervalMs > 0) it.sample(sampleIntervalMs) else it }
            // combine waits for every source: without a first value nothing would show while
            // the live feed is silent or unreachable.
            .onStart { emit(emptyList()) }
        return combine(holdings.getPortfolio(), prices) { result, items ->
            if (result is DataResult.Success) DataResult.Success(result.data.valuedAt(items)) else result
        }
    }
}

/** Re-prices every holding from [items] (when the feed has it) and recomputes the totals. */
internal fun PortfolioInfo.valuedAt(items: List<MarketItem>): PortfolioInfo {
    val pricesBySymbol = items.associateBy { it.symbol }
    val updated = assets.map { asset ->
        val quoted = pricesBySymbol[asset.symbol]?.currentPrice
        // The feed quotes in dollars; a holding in another currency keeps the backend's price.
        val inDollars = asset.currentPrice.currency == Currency.USD
        val livePrice = quoted?.takeIf { inDollars }?.let { Money.ofMajor(it, Currency.USD) } ?: asset.currentPrice
        asset.copy(
            currentPrice = livePrice,
            totalValue = livePrice.timesDouble(asset.quantity),
            profitLoss = (livePrice - asset.averagePrice).timesDouble(asset.quantity),
            profitLossPercent = if (!asset.averagePrice.isZero) {
                ((livePrice - asset.averagePrice).minor.toDouble() / asset.averagePrice.minor) * PERCENT
            } else {
                0.0
            },
        )
    }
    val total = updated.fold(availableCash) { acc, a -> acc + a.totalValue }
    return copy(assets = updated.toImmutableList(), totalBalance = total)
}

private const val PERCENT = 100

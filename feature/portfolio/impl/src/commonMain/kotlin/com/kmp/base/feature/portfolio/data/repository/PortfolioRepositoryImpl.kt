package com.kmp.base.feature.portfolio.data.repository

import com.kmp.base.feature.market.api.model.DemoAssets
import com.kmp.base.core.common.model.DataResult
import com.kmp.base.core.common.money.Money
import com.kmp.base.core.common.repository.BaseRepository
import com.kmp.base.feature.portfolio.api.model.PortfolioAsset
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class PortfolioRepositoryImpl :
    BaseRepository(),
    PortfolioRepository {
    override fun getPortfolio(): Flow<DataResult<PortfolioInfo>> =
        flow {
            emit(DataResult.Loading)

            // Simulate network delay
            delay(1000)

            // 💰 All prices stored as Money (Long cents) — no floating-point arithmetic
            val assets = listOf(
                holding("HLXR", quantity = 10.0, averageCost = 150.00),
                holding("BTC", quantity = 0.5, averageCost = 45000.00),
                holding("QBIT", quantity = 5.0, averageCost = 400.00),
                holding("ETH", quantity = 2.0, averageCost = 2500.00),
            )

            val totalValue = assets.fold(Money.ZERO) { acc, a -> acc + a.totalValue }
            val cash = Money.fromDollars(12500.50)

            val info = PortfolioInfo(
                totalBalance = totalValue + cash,
                availableCash = cash,
                dailyChange = Money.fromDollars(1240.50),
                dailyChangePercent = 2.45,
                assets = assets.toImmutableList()
            )

            emit(DataResult.Success(info))
        }
}

/** A sample holding priced from the shared demo catalogue (fictional companies only). */
private fun holding(
    symbol: String,
    quantity: Double,
    averageCost: Double
): PortfolioAsset {
    val asset = DemoAssets.bySymbol(symbol)
    return PortfolioAsset(
        asset.symbol,
        asset.name,
        quantity,
        Money.fromDollars(averageCost),
        Money.fromDollars(asset.referencePrice),
    )
}

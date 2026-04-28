package com.kmp.base.feature.portfolio.data.repository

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

class PortfolioRepositoryImpl : BaseRepository(), PortfolioRepository {
    override fun getPortfolio(): Flow<DataResult<PortfolioInfo>> =
        flow {
            emit(DataResult.Loading)

            // Simulate network delay
            delay(1000)

            // 💰 All prices stored as Money (Long cents) — no floating-point arithmetic
            val assets = listOf(
                PortfolioAsset("AAPL", "Apple Inc.",    10.0, Money.fromDollars(150.00), Money.fromDollars(185.20)),
                PortfolioAsset("BTC",  "Bitcoin",        0.5, Money.fromDollars(45000.00), Money.fromDollars(64200.00)),
                PortfolioAsset("NVDA", "NVIDIA Corp.",   5.0, Money.fromDollars(400.00), Money.fromDollars(890.50)),
                PortfolioAsset("ETH",  "Ethereum",       2.0, Money.fromDollars(2500.00), Money.fromDollars(3450.00))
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


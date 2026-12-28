package com.kmp.base.feature.portfolio.api.model

import kotlinx.serialization.Serializable
import kotlinx.collections.immutable.ImmutableList
import com.kmp.base.core.common.money.Money

/** A portfolio and its positions, all in one currency: [Money] refuses to add up a mix. */
@Serializable
data class PortfolioInfo(
    val totalBalance: Money,
    val availableCash: Money,
    val dailyChange: Money,
    val dailyChangePercent: Double, // percentage — Double is fine for display
    val assets: ImmutableList<PortfolioAsset>
)

/**
 * Represents one position in the user's portfolio.
 *
 * FINTECH RULE: All monetary values are stored as [Money] (integer minor units).
 * This prevents floating-point precision errors (e.g., 10.0 * 185.20 = 1852.0000000000002).
 *
 * [quantity] uses [Double] because share/crypto quantities have their own precision
 * requirements (e.g., 0.00012345 BTC) that don't map cleanly to cents. It is used only
 * for display/percentage calculations — never for direct monetary arithmetic.
 */
@Serializable
data class PortfolioAsset(
    val symbol: String,
    val name: String,
    val quantity: Double, // share count — Double OK (display/ratio only)
    val averagePrice: Money,
    val currentPrice: Money,
    val totalValue: Money = currentPrice.timesDouble(quantity),
    val profitLoss: Money = (currentPrice - averagePrice).timesDouble(quantity),
    val profitLossPercent: Double = if (!averagePrice.isZero) {
        ((currentPrice - averagePrice).minor.toDouble() / averagePrice.minor) * 100
    } else {
        0.0
    }
)

package com.kmp.base.feature.market.api.model

import androidx.compose.runtime.Immutable

@Immutable
data class MarketItem(
    val id: String,
    val symbol: String,
    val name: String,
    val currentPrice: Double,
    val change: Double,
    val changePercent: Double,
    val volume: Long,
    val isTrendingUp: Boolean = change >= 0
)

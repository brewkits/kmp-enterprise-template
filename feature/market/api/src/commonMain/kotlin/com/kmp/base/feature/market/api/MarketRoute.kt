package com.kmp.base.feature.market.api

import kotlinx.serialization.Serializable

/**
 * Navigation routes owned by the Market feature.
 */
sealed interface MarketRoute {
    @Serializable
    data object Main : MarketRoute
}

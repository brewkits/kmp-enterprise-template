package com.kmp.base.feature.market.impl

import androidx.compose.runtime.Composable
import com.kmp.base.feature.market.api.MarketFeatureApi
import com.kmp.base.feature.market.presentation.MarketPage

class MarketFeatureImpl : MarketFeatureApi {
    @Composable
    override fun MarketScreen() {
        MarketPage()
    }
}

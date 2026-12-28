package com.kmp.base.feature.portfolio.impl

import androidx.compose.runtime.Composable
import com.kmp.base.feature.portfolio.api.PortfolioFeatureApi
import com.kmp.base.feature.portfolio.presentation.PortfolioPage

class PortfolioFeatureImpl : PortfolioFeatureApi {
    @Composable
    override fun PortfolioScreen() {
        PortfolioPage()
    }
}

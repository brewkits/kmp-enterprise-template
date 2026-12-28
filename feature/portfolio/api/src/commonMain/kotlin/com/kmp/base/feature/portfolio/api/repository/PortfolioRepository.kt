package com.kmp.base.feature.portfolio.api.repository

import com.kmp.base.core.common.model.DataResult
import com.kmp.base.feature.portfolio.api.model.PortfolioInfo
import kotlinx.coroutines.flow.Flow

interface PortfolioRepository {
    /**
     * Fetches the user's current portfolio summary and assets.
     */
    fun getPortfolio(): Flow<DataResult<PortfolioInfo>>
}

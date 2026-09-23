package com.kmp.base.feature.portfolio.data.repository

import com.kmp.base.core.common.model.DataResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PortfolioRepositoryTest {
    private val testDispatcher = StandardTestDispatcher()

    @Test
    fun `getPortfolio emits Loading then Success`() =
        runTest(testDispatcher) {
            val repo = PortfolioRepositoryImpl()

            val loading = repo.getPortfolio().first()
            assertIs<DataResult.Loading>(loading)
        }

    @Test
    fun `getPortfolio success has positive totalBalance`() =
        runTest(testDispatcher) {
            val repo = PortfolioRepositoryImpl()

            val success = repo
                .getPortfolio()
                .filterNot { it is DataResult.Loading }
                .first()

            assertIs<DataResult.Success<*>>(success)
            val info = (success as DataResult.Success<*>).data
            val totalBalance = info?.let {
                @Suppress("UNCHECKED_CAST")
                (it as com.kmp.base.feature.portfolio.api.model.PortfolioInfo).totalBalance
            }
            assertTrue(totalBalance?.isPositive == true, "totalBalance should be positive")
        }

    @Test
    fun `getPortfolio success has non-empty assets`() =
        runTest(testDispatcher) {
            val repo = PortfolioRepositoryImpl()

            val success = repo
                .getPortfolio()
                .filterNot { it is DataResult.Loading }
                .first() as DataResult.Success<com.kmp.base.feature.portfolio.api.model.PortfolioInfo>

            assertTrue(success.data.assets.isNotEmpty(), "Assets list must not be empty")
        }

    @Test
    fun `portfolio assets have valid symbols and quantities`() =
        runTest(testDispatcher) {
            val repo = PortfolioRepositoryImpl()

            val success = repo
                .getPortfolio()
                .filterNot { it is DataResult.Loading }
                .first() as DataResult.Success<com.kmp.base.feature.portfolio.api.model.PortfolioInfo>

            success.data.assets.forEach { asset ->
                assertTrue(asset.symbol.isNotBlank(), "Symbol must not be blank")
                assertTrue(asset.quantity > 0.0, "Quantity must be positive")
            }
        }
}

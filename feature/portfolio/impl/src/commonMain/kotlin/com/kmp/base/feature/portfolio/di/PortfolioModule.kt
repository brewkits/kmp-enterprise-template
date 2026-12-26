package com.kmp.base.feature.portfolio.di

import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.portfolio.data.repository.LivePortfolioRepository
import com.kmp.base.feature.portfolio.data.repository.PortfolioRepositoryImpl
import com.kmp.base.feature.portfolio.api.PortfolioFeatureApi
import com.kmp.base.feature.portfolio.impl.PortfolioFeatureImpl
import com.kmp.base.feature.portfolio.presentation.PortfolioViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val portfolioModule = module {
    // Valued at live prices once, here, so every screen showing the portfolio agrees.
    single<PortfolioRepository> { LivePortfolioRepository(holdings = PortfolioRepositoryImpl(), market = get()) }
    single<PortfolioFeatureApi> { PortfolioFeatureImpl() }

    viewModel {
        PortfolioViewModel(
            portfolioRepository = get(),
            marketRepository = get(),
            userRepository = get()
        )
    }
}

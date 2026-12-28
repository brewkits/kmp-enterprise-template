package com.kmp.base.feature.portfolio.di

import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.portfolio.data.repository.LivePortfolioRepository
import com.kmp.base.feature.portfolio.data.repository.RemotePortfolioRepository
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.resilience.CircuitBreakerRegistry
import com.kmp.base.feature.portfolio.api.PortfolioFeatureApi
import com.kmp.base.feature.portfolio.impl.PortfolioFeatureImpl
import com.kmp.base.feature.portfolio.presentation.PortfolioViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val portfolioModule = module {
    // Valued at live prices once, here, so every screen showing the portfolio agrees.
    single<PortfolioRepository> {
        val holdings = RemotePortfolioRepository(
            networkClient = get(),
            errorNormalizer = get(),
            circuitBreaker = get<CircuitBreakerRegistry>().getOrCreate(get<Environment>().host),
        )
        LivePortfolioRepository(holdings = holdings, market = get())
    }
    single<PortfolioFeatureApi> { PortfolioFeatureImpl() }

    viewModel {
        PortfolioViewModel(
            portfolioRepository = get(),
            marketRepository = get(),
            userRepository = get()
        )
    }
}

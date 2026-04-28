package com.kmp.base.feature.portfolio.di

import com.kmp.base.feature.portfolio.api.repository.PortfolioRepository
import com.kmp.base.feature.portfolio.data.repository.PortfolioRepositoryImpl
import com.kmp.base.feature.portfolio.api.PortfolioFeatureApi
import com.kmp.base.feature.portfolio.impl.PortfolioFeatureImpl
import com.kmp.base.feature.portfolio.presentation.PortfolioViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val portfolioModule = module {
    single<PortfolioRepository> { PortfolioRepositoryImpl() }
    single<PortfolioFeatureApi> { PortfolioFeatureImpl() }

    viewModel {
        PortfolioViewModel(
            portfolioRepository = get(),
            marketRepository = get(),
            userRepository = get()
        )
    }
}

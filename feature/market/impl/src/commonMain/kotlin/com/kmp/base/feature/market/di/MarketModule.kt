package com.kmp.base.feature.market.di

import com.kmp.base.core.network.NetworkClient
import com.kmp.base.feature.market.api.repository.MarketRepository
import com.kmp.base.feature.market.data.repository.MarketRepositoryImpl
import com.kmp.base.feature.market.api.MarketFeatureApi
import com.kmp.base.feature.market.impl.MarketFeatureImpl
import com.kmp.base.feature.market.presentation.MarketViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val marketModule = module {
    single<MarketRepository> {
        MarketRepositoryImpl(
            httpClient = get<NetworkClient>().client,
            environment = get<NetworkClient>().getEnvironment(),
            scope = get(
                org.koin.core.qualifier
                    .named("app_scope")
            ),
        )
    }
    single<MarketFeatureApi> { MarketFeatureImpl() }
    viewModel { MarketViewModel(get()) }
}

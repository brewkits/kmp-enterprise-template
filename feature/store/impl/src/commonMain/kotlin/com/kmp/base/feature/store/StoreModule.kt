package com.kmp.base.feature.store

import com.kmp.base.feature.store.api.StoreFeatureApi
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val storeModule = module {
    single<StoreFeatureApi> { StoreFeatureImpl() }
    viewModel { StoreViewModel(registry = get(), verifier = get(), manager = get()) }
}

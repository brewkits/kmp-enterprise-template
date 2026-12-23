package com.kmp.base.feature.showcase.di

import com.kmp.base.feature.showcase.api.ShowcaseFeatureApi
import com.kmp.base.feature.showcase.data.ShowcaseProbe
import com.kmp.base.feature.showcase.impl.ShowcaseFeatureImpl
import com.kmp.base.feature.showcase.presentation.ShowcaseViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val showcaseModule = module {
    // One probe for the app's lifetime, so its circuit breaker keeps its state while the
    // panel is closed and reopened.
    single { ShowcaseProbe(networkClient = get(), errorNormalizer = get()) }
    viewModel { ShowcaseViewModel(tools = get(), probe = get()) }
    single<ShowcaseFeatureApi> { ShowcaseFeatureImpl(tools = get()) }
}

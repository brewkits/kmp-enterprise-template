package com.kmp.base.feature.showcase.di

import com.kmp.base.feature.showcase.api.ShowcaseFeatureApi
import com.kmp.base.feature.showcase.data.ShowcaseProbe
import com.kmp.base.feature.showcase.data.XRay
import com.kmp.base.feature.showcase.impl.ShowcaseFeatureImpl
import com.kmp.base.feature.showcase.presentation.ShowcaseViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val showcaseModule = module {
    // One probe for the app's lifetime, so its circuit breaker keeps its state while the
    // panel is closed and reopened.
    single { ShowcaseProbe(networkClient = get(), errorNormalizer = get()) }
    // At startup, so the MVI timeline sees the first view models being created.
    single(createdAtStart = true) { XRay.install(tools = get()) }
    viewModel { ShowcaseViewModel(tools = get(), probe = get(), xray = get(), securityFacts = get()) }
    single<ShowcaseFeatureApi> { ShowcaseFeatureImpl(tools = get(), xray = get()) }
}

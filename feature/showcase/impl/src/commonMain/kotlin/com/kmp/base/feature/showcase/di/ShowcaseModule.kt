package com.kmp.base.feature.showcase.di

import com.kmp.base.feature.showcase.api.ShowcaseFeatureApi
import com.kmp.base.feature.showcase.data.ShowcaseProbe
import com.kmp.base.feature.showcase.data.TamperedMiniApp
import com.kmp.base.feature.showcase.data.XRay
import org.koin.core.qualifier.named
import com.kmp.base.feature.showcase.impl.ShowcaseFeatureImpl
import com.kmp.base.feature.showcase.presentation.ShowcaseViewModel
import org.koin.core.module.dsl.viewModel
import com.kmp.base.core.logger.BuildConfiguration
import org.koin.dsl.module

val showcaseModule = module {
    // One probe for the app's lifetime, so its circuit breaker keeps its state while the
    // panel is closed and reopened.
    single { ShowcaseProbe(networkClient = get(), errorNormalizer = get()) }
    // At startup, so the MVI timeline sees the first view models being created.
    single(createdAtStart = true) { XRay.install(tools = get()) }
    // Demo builds list a tampered mini-app in the store, so its refusal can be tried.
    single(named("tampered_miniapp"), createdAtStart = true) { TamperedMiniApp.registerFor(get(), get()) }
    viewModel {
        ShowcaseViewModel(
            tools = get(),
            probe = get(),
            xray = get(),
            securityFacts = get(),
            currentBuild = get<BuildConfiguration>().buildNumber.toLongOrNull() ?: 1L,
            pushes = getOrNull(),
        )
    }
    single<ShowcaseFeatureApi> { ShowcaseFeatureImpl(tools = get(), xray = get()) }
}

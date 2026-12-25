package com.kmp.base.feature.di

import com.kmp.base.feature.login.di.loginModule
import com.kmp.base.feature.user.di.userModule
import com.kmp.base.feature.settings.di.settingsModule
import com.kmp.base.feature.market.di.marketModule
import com.kmp.base.feature.portfolio.di.portfolioModule
import com.kmp.base.feature.authotp.di.otpModule
import com.kmp.base.feature.onboarding.di.onboardingModule
import com.kmp.base.feature.showcase.di.showcaseModule
import com.kmp.base.feature.synergydemo.di.synergyDemoModule
import com.kmp.base.core.miniapp.runtime.di.miniAppRuntimeModule
import com.kmp.base.mini_app.di.miniAppsImplementationModule
import com.kmp.base.feature.store.storeModule
import com.kmp.base.feature.wallet.di.walletModule
import com.kmp.base.miniapp.splitbill.splitBillModule

/**
 * Aggregated feature modules from all 'impl' projects.
 * This list is exposed to the main app via the di-aggregator module.
 */
val featureImplementationModules = listOf(
    userModule,
    loginModule,
    settingsModule,
    marketModule,
    portfolioModule,
    otpModule,
    onboardingModule,
    showcaseModule,
    synergyDemoModule,
    miniAppRuntimeModule,
    miniAppsImplementationModule,
    walletModule,
    splitBillModule,
    storeModule,
)

package com.kmp.base.feature.settings.di

import com.kmp.base.feature.settings.api.SettingsFeatureApi
import com.kmp.base.feature.settings.data.repository.SettingRepository
import com.kmp.base.feature.settings.data.repository.SettingRepositoryImpl
import com.kmp.base.feature.settings.impl.SettingsFeatureImpl
import com.kmp.base.feature.settings.presentation.SettingViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.module

/**
 * Koin DI module for Settings feature
 *
 * Provides:
 * - SettingRepository: App settings management (theme, language, preferences)
 */
val settingsModule = module {
    single<SettingRepository> {
        SettingRepositoryImpl(
            localStorage = get(),
            languageManager = get(),
            appScope = get(named("app_scope"))
        )
    }

    single<SettingsFeatureApi> { SettingsFeatureImpl() }

    viewModel {
        SettingViewModel(
            sessionManager = get(),
            settingRepository = get(),
            aesCrypto = get(),
            privacyConsent = get(),
            pendingWork = getOrNull(),
            accountRemover = get(),
        )
    }
}

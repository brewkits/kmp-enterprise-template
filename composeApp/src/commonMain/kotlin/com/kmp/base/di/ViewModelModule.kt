package com.kmp.base.di

import org.koin.core.module.dsl.viewModelOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import com.kmp.base.app.AppViewModel
import com.kmp.base.debug.DebugFeatureViewModel
import com.kmp.base.ui.home.HomeViewModel

val viewModelModule = module {
    single {
        com.kmp.base.app
            .DeepLinkInbox()
    }

    viewModelOf(::HomeViewModel)

    // ViewModel MUST NOT be a singleton (single).
    // It must be a ViewModel type to respect lifecycle onCleared()
    viewModel {
        AppViewModel(
            databaseManager = get(),
            biometricAuthManager = get(),
            settingRepository = get(),
            securityChecker = get(),
            deviceAttestor = get(),
            attestationGateway = get<com.kmp.base.data.DeviceRemoteDataSource>(),
            featureToggleService = get(),
            appLockManager = get(),
            performanceMonitor = get(),
            buildConfiguration = get(),
            inAppUpdateManager = getOrNull(),
            deepLinkInbox = get(),
            sessionManager = get(),
            configChanges = get<com.kmp.base.core.network.showcase.ShowcaseTools>().serverConfig?.values,
            pendingWork = getOrNull(),
        )
    }

    viewModelOf(::DebugFeatureViewModel)
}

package com.kmp.base.core.feature

import org.koin.dsl.module

val featureToggleModule = module {
    // Default remote config provider — overridden by androidModule / iosModule with a real backend.
    single<RemoteConfigProvider>(createdAtStart = false) { StaticRemoteConfigProvider() }

    // Inner service that reads from remote first, falls back to local defaults.
    single<RemoteFeatureToggleService> {
        RemoteFeatureToggleService(
            remote = get<RemoteConfigProvider>(),
            local = LocalFeatureToggleService(),
        )
    }

    // Outer service adds SecureStorage-backed debug overrides on top of the remote service.
    // The DebugFeatureDashboard uses this to read and write overrides.
    single<OverridableFeatureToggleService> {
        OverridableFeatureToggleService(
            delegate = get<RemoteFeatureToggleService>(),
            storage = get(),
            overridesEnabled = getOrNull<com.kmp.base.core.logger.BuildConfiguration>()?.isDebug == true,
        )
    }

    // Primary binding — all feature consumers inject FeatureToggleService, not the concrete type.
    single<FeatureToggleService> { get<OverridableFeatureToggleService>() }
}

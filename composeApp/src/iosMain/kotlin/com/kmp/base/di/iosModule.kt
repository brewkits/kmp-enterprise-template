package com.kmp.base.di

import org.koin.dsl.module
import com.kmp.base.core.storage.SecureStorage
import com.kmp.base.core.storage.createSecureStorage
import com.kmp.base.core.database.IosRoomDatabaseFactory
import com.kmp.base.core.database.RoomDatabaseFactory
import com.kmp.base.core.logger.BuildConfiguration
import com.kmp.base.core.logger.DefaultBuildConfiguration
import com.kmp.base.core.common.util.ConnectivityObserver
import com.kmp.base.core.common.util.IosConnectivityObserver
import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.auth.IosBiometricAuthManager
import com.kmp.base.core.common.security.DeviceAttestor
import com.kmp.base.core.common.security.SecurityChecker
import com.kmp.base.core.common.util.IosLanguageManager
import com.kmp.base.core.common.util.LanguageManager
import com.kmp.base.config.AppBuildConfig

/**
 * iOS-specific dependencies
 * Provides platform-specific implementations
 */
val iosModule = module {
    // Language Management
    single<LanguageManager> {
        IosLanguageManager()
    }

    // Build configuration
    single<BuildConfiguration> {
        DefaultBuildConfiguration(
            isDebug = AppBuildConfig.isDebug,
            versionName = "1.0.0",
            buildNumber = "1"
        )
    }

    // Core storage - iOS doesn't need context (uses Keychain directly)
    single<SecureStorage> {
        createSecureStorage(null)
    }

    // Database Factory
    single<RoomDatabaseFactory> {
        IosRoomDatabaseFactory()
    }

    single<com.kmp.base.core.common.security.DatabaseSecurityKeyProvider> {
        com.kmp.base.core.database
            .IosDatabaseSecurityKeyProvider()
    }

    // Connectivity
    single<ConnectivityObserver> {
        IosConnectivityObserver()
    }

    // Biometrics
    single<BiometricAuthManager> {
        IosBiometricAuthManager()
    }

    // Device security checks and attestation
    single { SecurityChecker() }
    single { DeviceAttestor() }

    // In-App Update & Review
    single<com.kmp.base.core.common.update.InAppUpdateManager> {
        com.kmp.base.core.common.update
            .IosInAppUpdateManager()
    }

    single<com.kmp.base.core.common.review.InAppReviewManager> {
        com.kmp.base.core.common.review
            .IosInAppReviewManager()
    }

    // Background Scheduler
    // single<dev.brewkits.kmpworkmanager.background.domain.BackgroundTaskScheduler> {
    //    dev.brewkits.kmpworkmanager.background.domain.KmpWorkManager.getScheduler()
    // }
}

package com.kmp.base.di

import platform.Foundation.NSBundle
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
import com.kmp.base.core.common.analytics.AnalyticsTracker
import com.kmp.base.core.common.analytics.LoggingAnalyticsTracker

/**
 * iOS-specific dependencies
 * Provides platform-specific implementations
 */
val iosModule = module {
    // Shows pushes the app must display itself (data-only pushes, the demo's test push).
    single<com.kmp.base.core.common.notification.PushNotificationHandler> {
        val koin = getKoin()
        com.kmp.base.push.LocalNotificationPushHandler(
            isSignedIn = { koin.get<com.kmp.base.core.common.util.SessionManager>().isLoggedIn },
        )
    }
    // Every iOS build reads the app's own backend (GET /v1/config), so the forced update and the
    // kill switches work without the Firebase iOS SDK.
    single<com.kmp.base.core.feature.RemoteConfigProvider> { serverRemoteConfig() }

    // Crash reports go to the app's own backend; see CrashReports.kt.
    single<com.kmp.base.diagnostics.CrashReportStore> {
        com.kmp.base.diagnostics
            .IosCrashReportStore()
    }
    single {
        val build = get<BuildConfiguration>()
        com.kmp.base.diagnostics.CrashRecorder(
            store = get(),
            platform = "ios",
            appVersion = build.versionName,
            buildNumber = build.buildNumber,
            osVersion = platform.UIKit.UIDevice.currentDevice.systemVersion,
        )
    }

    // Language Management
    single<LanguageManager> {
        IosLanguageManager()
    }

    // Build configuration
    single<BuildConfiguration> {
        DefaultBuildConfiguration(
            isDebug = AppBuildConfig.isDebug,
            versionName = bundleString("CFBundleShortVersionString") ?: "1.0",
            buildNumber = bundleString("CFBundleVersion") ?: "1"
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

    // Analytics events are only logged on iOS. Swift SDKs learn the crash-report choice through
    // observeCrashReportConsent (Firebase, when added: FirebaseSupport.swift).
    single<com.kmp.base.core.common.privacy.PrivacyConsent> {
        com.kmp.base.privacy
            .StoredPrivacyConsent(
                storage = get(),
                scope = get(
                    org.koin.core.qualifier
                        .named("app_scope")
                ),
                applyToSdks = {}
            )
    }
    single<AnalyticsTracker> {
        com.kmp.base.core.common.privacy
            .ConsentGatedAnalyticsTracker(LoggingAnalyticsTracker(), get())
    }

    // Device security checks and attestation
    single { SecurityChecker() }
    single { DeviceAttestor() }

    // In-App Update & Review
    single<com.kmp.base.core.common.update.InAppUpdateManager> {
        com.kmp.base.core.common.update
            .IosInAppUpdateManager(storeUrl = AppBuildConfig.storeUrl)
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

private fun bundleString(key: String): String? = NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String

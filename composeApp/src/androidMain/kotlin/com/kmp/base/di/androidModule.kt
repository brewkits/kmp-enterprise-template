package com.kmp.base.di

import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module
import com.kmp.base.core.storage.SecureStorage
import com.kmp.base.core.storage.createSecureStorage
import com.kmp.base.core.database.AndroidRoomDatabaseFactory
import com.kmp.base.core.database.RoomDatabaseFactory
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.logger.BuildConfiguration
import com.kmp.base.core.logger.DebugTree
import com.kmp.base.logger.FirebaseCrashlyticsTree
import com.kmp.base.core.logger.DefaultBuildConfiguration
import com.kmp.base.core.logger.PiiRedactingTree
import com.kmp.base.core.common.util.ConnectivityObserver
import com.kmp.base.core.common.util.AndroidConnectivityObserver
import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.analytics.FirebaseAnalyticsTracker
import com.kmp.base.core.common.analytics.AnalyticsTracker
import com.kmp.base.core.common.analytics.LoggingAnalyticsTracker
import com.kmp.base.core.common.notification.PushNotificationHandler
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment
import com.kmp.base.service.SystemTrayPushHandler
import com.kmp.base.core.common.auth.AndroidBiometricAuthManager
import com.kmp.base.core.common.util.AndroidLanguageManager
import com.kmp.base.core.common.util.LanguageManager
import com.kmp.base.core.common.metrics.StateSizeReporter
import com.kmp.base.core.common.security.DeviceAttestor
import com.kmp.base.core.common.security.SecurityChecker
import com.kmp.base.core.feature.RemoteConfigProvider
import com.kmp.base.feature.FirebaseRemoteConfigProvider
import com.kmp.base.metrics.CrashlyticsStateSizeReporter
import dev.brewkits.kmpworkmanager.background.domain.*

/**
 * Android-specific dependencies
 * Provides platform-specific implementations that require Android Context
 */
val androidModule = module {
    // Language Management
    single<LanguageManager> {
        AndroidLanguageManager()
    }

    // Build configuration
    single<BuildConfiguration> {
        DefaultBuildConfiguration(
            isDebug = com.kmp.base.config.AppBuildConfig.isDebug,
            versionName = com.kmp.base.config.AppBuildConfig.versionName,
            buildNumber = com.kmp.base.config.AppBuildConfig.versionCode
                .toString()
        )
    }

    // Logging trees — planted once at app start.
    single(createdAtStart = true) {
        val buildConfig = get<BuildConfiguration>()
        AppLogger.plant(DebugTree(buildConfig))
        AppLogger.plant(PiiRedactingTree(delegate = FirebaseCrashlyticsTree(), isDebug = buildConfig.isDebug))
    }

    // Core storage
    single<SecureStorage> {
        createSecureStorage(androidContext())
    }

    // Database Factory
    single<RoomDatabaseFactory> {
        AndroidRoomDatabaseFactory(androidContext())
    }

    single<com.kmp.base.core.common.security.DatabaseSecurityKeyProvider> {
        com.kmp.base.core.database
            .AndroidDatabaseSecurityKeyProvider(androidContext())
    }

    // Connectivity
    single<ConnectivityObserver> {
        AndroidConnectivityObserver(androidContext())
    }

    // Biometrics
    single<BiometricAuthManager> {
        AndroidBiometricAuthManager(androidContext())
    }

    // Privacy choices, applied to Firebase on every change and once at startup.
    single<com.kmp.base.core.common.privacy.PrivacyConsent> {
        val context = androidContext()
        com.kmp.base.privacy.StoredPrivacyConsent(
            storage = get(),
            scope = get(
                org.koin.core.qualifier
                    .named("app_scope")
            ),
            applyToSdks = { choices ->
                com.kmp.base.privacy
                    .applyFirebaseCollection(context, choices)
            },
        )
    }

    // Analytics: only the production backend reports to Firebase, and only with consent.
    single<AnalyticsTracker> {
        val tracker = if (get<Environment>().flavor == AppFlavor.PRODUCTION) {
            FirebaseAnalyticsTracker(androidContext())
        } else {
            LoggingAnalyticsTracker()
        }
        com.kmp.base.core.common.privacy
            .ConsentGatedAnalyticsTracker(tracker, get())
    }

    single<PushNotificationHandler> {
        val koin = getKoin()
        SystemTrayPushHandler(
            context = androidContext(),
            isSignedIn = { koin.get<com.kmp.base.core.common.util.SessionManager>().isLoggedIn }
        )
    }

    // Device security checks and attestation
    single { SecurityChecker() }
    single { DeviceAttestor() }

    // In-App Update & Review
    single<com.kmp.base.core.common.update.InAppUpdateManager> {
        com.kmp.base.core.common.update.AndroidInAppUpdateManager(
            context = androidContext(),
            activityProvider = {
                com.kmp.base.core.common.util.ActivityHolder.currentActivity.value as? android.app.Activity
            }
        )
    }

    single<com.kmp.base.core.common.review.InAppReviewManager> {
        com.kmp.base.core.common.review.AndroidInAppReviewManager(
            context = androidContext(),
            activityProvider = {
                com.kmp.base.core.common.util.ActivityHolder.currentActivity.value as? android.app.Activity
            }
        )
    }

    // Remote Config — Firebase implementation for Android
    // The demo reads its backend's own config endpoint; other builds use Firebase.
    single<RemoteConfigProvider> { demoRemoteConfigOr { FirebaseRemoteConfigProvider() } }

    // A/B exposure logging: Connect RemoteFeatureToggleService.exposureLogger with
    // an AnalyticsTracker when a Firebase Analytics adapter is available.
    // Pattern: single(named("exposureLogger")) { { feature, variant -> tracker.track(...) } }

    // State size reporting to Crashlytics
    single(createdAtStart = true) {
        StateSizeReporter.configure(CrashlyticsStateSizeReporter())
    }

    // Background Scheduler
    /* Temporarily disabled: unresolved reference on Android target
    single<BackgroundTaskScheduler> {
        dev.brewkits.kmpworkmanager.KmpWorkManager.getScheduler()
    }
     */
}

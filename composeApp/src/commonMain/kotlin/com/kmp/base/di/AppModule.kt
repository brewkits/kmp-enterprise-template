package com.kmp.base.di

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.qualifier.named
import org.koin.dsl.module
import com.kmp.base.config.AppBuildConfig
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.NetworkClient
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.MockNetworkEngine
import com.kmp.base.core.network.transformer.ResponseTransformer
import com.kmp.base.core.network.transformer.StandardRestTransformer
import com.kmp.base.core.error.normalizer.ErrorNormalizer
import com.kmp.base.data.error.AppErrorNormalizer
import com.kmp.base.core.common.exception.AppCoroutineExceptionHandler
import com.kmp.base.core.common.util.SessionManager
import com.kmp.base.core.common.util.SessionManagerImpl
import com.kmp.base.feature.user.api.UserRepository
import com.kmp.base.core.common.sync.SyncWorker
import com.kmp.base.core.common.sync.OutboxDataSource
import com.kmp.base.core.common.worker.WorkerDependencies
import com.kmp.base.core.network.resilience.CircuitBreakerRegistry
import com.kmp.base.core.common.update.ForceUpdateChecker
import com.kmp.base.core.common.update.NoOpForceUpdateChecker
import com.kmp.base.core.database.RoomOutboxDataSource

import com.kmp.base.core.database.AppDatabase
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.database.RoomDatabaseFactory
import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.storage.SecureStorage
import kotlinx.coroutines.runBlocking
import com.kmp.base.core.common.analytics.AnalyticsBridge
import com.kmp.base.core.common.analytics.AnalyticsTracker
import com.kmp.base.core.common.analytics.LoggingAnalyticsTracker
import com.kmp.base.core.common.analytics.TrackerBackedAnalyticsBridge
import com.kmp.base.core.common.util.ConnectivityObserver
import com.kmp.base.core.common.notification.PushNotificationDispatcher
import com.kmp.base.core.common.notification.PushNotificationHandler
import com.kmp.base.core.common.auth.AppLockManager

import com.kmp.base.navigation.GlobalNavigator
import com.kmp.base.navigation.GuardedNavigator
import com.kmp.base.core.navigation.Navigator
import com.kmp.base.core.navigation.NavigationBus

val appModule = module {
    // ── Modules ───────────────────────────────────────────────────────────────

    // ── Dispatchers ───────────────────────────────────────────────────────────
    single<CoroutineDispatcher> { Dispatchers.Default }

    // ── Session / App Lock ────────────────────────────────────────────────────
    single { AppLockManager() }

    // ── Navigation ────────────────────────────────────────────────────────────
    // GlobalNavigator is the shared bus. Must be a single instance so both
    // Navigator callers and NavigationBus collectors share the same Relay.
    single { GlobalNavigator(get()) }
    single<NavigationBus> { get<GlobalNavigator>() } // UI collects commands here
    single<Navigator> { GuardedNavigator(get(), get()) } // Auth-guarded entry point
    single {
        com.kmp.base.core.common.error
            .GlobalErrorManager()
    }
    single { PushNotificationDispatcher(handlers = getAll<PushNotificationHandler>()) }

    // ── Network Resilience ────────────────────────────────────────────────────
    // One CircuitBreaker PER HOST (not per DataSource). Prevents N×load on the
    // backend during outages when multiple DataSources share the same host.
    // See: CircuitBreakerRegistry — usage: get<CircuitBreakerRegistry>().getOrCreate("api.brewkits.dev")
    single { CircuitBreakerRegistry(defaultFailureThreshold = 5, defaultResetTimeoutMs = 60_000L) }

    // ── Force Update ─────────────────────────────────────────────────────────
    // Replace NoOpForceUpdateChecker with a FirebaseForceUpdateChecker once
    // Firebase Remote Config is integrated. See ForceUpdateChecker.kt for the
    // implementation template.
    single<ForceUpdateChecker> { NoOpForceUpdateChecker() }

    single<com.kmp.base.core.miniapp.api.PublicPreferencesProvider> {
        val settingRepository = get<com.kmp.base.feature.settings.data.repository.SettingRepository>()
        object : com.kmp.base.core.miniapp.api.PublicPreferencesProvider {
            override fun getPublicPreferences(): kotlinx.coroutines.flow.Flow<Map<String, String>> =
                kotlinx.coroutines.flow.combine(
                    settingRepository.appTheme,
                    settingRepository.appLanguage
                ) { theme, lang ->
                    mapOf(
                        "theme" to theme.name.lowercase(),
                        "language" to lang.code,
                        "currency" to "USD"
                    )
                }
        }
    }

    // ── Performance Profiling ────────────────────────────────────────────────
    single {
        com.kmp.base.core.telemetry
            .createFrameProfiler()
    }
    single<com.kmp.base.core.telemetry.LeakTracker> {
        com.kmp.base.core.telemetry
            .RealLeakTracker(get(named("app_scope")))
    }
    single {
        com.kmp.base.core.telemetry.PerformanceMonitor(
            profiler = get(),
            appScope = get(named("app_scope"))
        )
    }

    // Initialize Bridges
    single(createdAtStart = true) {
        com.kmp.base.core.telemetry.LeakCanaryBridge
            .init(get())
    }

    // ─────────────────────────────────────────────────────────────────────────

    single<Environment> {
        // SSL pins are injected from build-time config (env vars in CI, Info.plist on iOS).
        // Environment.PRODUCTION ships with sslPins empty — real pins only ever exist here.
        if (AppBuildConfig.isDebug) {
            Environment.DEMO
        } else {
            val pin1 = AppBuildConfig.sslPin1
            val pin2 = AppBuildConfig.sslPin2
            // Guard: deploying with placeholder pins would silently disable pinning for all
            // production users. Fail-fast at startup to catch misconfigured CI pipelines.
            require(!pin1.contains("PLACEHOLDER") && !pin2.contains("PLACEHOLDER")) {
                "SSL pins are not configured. Set SSL_PIN_1 and SSL_PIN_2 environment variables in CI."
            }
            Environment.PRODUCTION.copy(
                sslPins = mapOf(
                    "api.brewkits.dev" to listOf(pin1, pin2)
                )
            )
        }
    }
    // We'll move BiometricAuthManager to platform-specific modules to inject Context properly

    // ── Database ─────────────────────────────────────────────────────────────
    single {
        DatabaseManager(
            factory = get<RoomDatabaseFactory>(),
            keyProvider = get<EncryptionKeyProvider>(),
            appScope = get(named("app_scope")),
            isProd = get<Environment>().flavor == AppFlavor.PRODUCTION
        )
    }

    // DAOs are resolved lazily when first accessed.
    // Repositories should call databaseManager.getDatabase() to ensure readiness.
    single { get<AppDatabase>().userDao() }
    single { get<AppDatabase>().outboxDao() }

    // Helper to get the database instance (will block if accessed on Main Thread before ready)
    // ⚠️ Prefer using DatabaseManager.getDatabase() in suspend contexts.
    single<AppDatabase> {
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { get<DatabaseManager>().getDatabase() }
    }

    // Data Sources
    single<OutboxDataSource> { RoomOutboxDataSource(get()) }

    // Background Sync
    single { SyncWorker(handlers = getAll(), json = get()) }

    // Registry for platform Workers (not Koin-managed).
    // NOT createdAtStart: resolving this eagerly forces the blocking runBlocking(Dispatchers.IO)
    // AppDatabase single (above) onto whatever thread calls initKoin() — the main thread, via
    // Application.onCreate() — a real ANR risk. Resolved asynchronously off app_scope instead,
    // right after startKoin() returns — see Di.kt#initKoin.
    single(named("worker_dependencies_init")) {
        WorkerDependencies.init(syncWorker = get(), outboxDataSource = get())
    }

    // Startup: Schedule periodic sync
    /*
    single(createdAtStart = true) {
        val scheduler = get<dev.brewkits.kmpworkmanager.background.domain.BackgroundTaskScheduler>()
        val scope = get<CoroutineScope>(named("app_scope"))
        val sessionManager = get<SessionManager>()

        scope.launch {
            // Only schedule if a session exists, otherwise wait until login
            if (sessionManager.isLoggedIn) {
                scheduler.schedulePeriodicDataSync()
            }
        }
    }
     */

    single {
        val env = get<Environment>()
        // DEMO flavor uses an in-process mock engine — connectivity check not needed.
        val engine = if (env.flavor == AppFlavor.DEMO) MockNetworkEngine.get(simulatedLatencyMs = 300L) else null
        // Provide connectivity state via lambda so core:network doesn't depend on core:common.
        val connectivityChecker: (() -> Boolean)? =
            if (env.flavor == AppFlavor.DEMO) {
                null
            } else {
                ({ get<ConnectivityObserver>().isConnected.value })
            }
        NetworkClient(env, get(), get(), get(), engine, connectivityChecker)
    }

    single<com.kmp.base.core.network.AuthConfig> {
        com.kmp.base.core.network.AuthConfig
            .commonRestPattern()
    }

    single<ErrorNormalizer> { AppErrorNormalizer(get()) }

    single<ResponseTransformer> { StandardRestTransformer(get()) }

    single(named("io_dispatcher")) { Dispatchers.IO }
    single(named("default_dispatcher")) { Dispatchers.Default }
    single(named("main_dispatcher")) { Dispatchers.Main }

    single(named("app_scope")) {
        CoroutineScope(
            SupervisorJob() +
                get<CoroutineDispatcher>(named("io_dispatcher")) +
                AppCoroutineExceptionHandler.handler
        )
    }

    // Analytics — swap LoggingAnalyticsTracker with FirebaseAnalyticsTracker in production.
    single<AnalyticsTracker> {
        val env = get<Environment>()
        if (env.flavor == AppFlavor.PRODUCTION) {
            // NOTE: FirebaseAnalyticsTracker() requires google-services.json configuration.
            // Using LoggingAnalyticsTracker as fallback for this Research Alpha.
            LoggingAnalyticsTracker()
        } else {
            LoggingAnalyticsTracker()
        }
    }
    single<AnalyticsBridge> { TrackerBackedAnalyticsBridge(get()) }

    single<SessionManager> {
        SessionManagerImpl(
            // Process Death resilience: derive session state from token presence in encrypted storage.
            // If the token is gone → not logged in. If token exists → session is active.
            // GuardedNavigator uses this to gate protected routes after OS-kill/restart.
            readIsLoggedIn = {
                val storage = get<SecureStorage>()
                // We run this outside a suspend context, so use runBlocking only here.
                // SecureStorage operations are fast (KVault in-process reads).
                var hasToken = false
                kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                    hasToken = (storage.getString("access_token") != null)
                }
                hasToken
            },
            onClearData = {
                // Resolve UserRepository dynamically to avoid circular dependencies
                val userRepo = get<UserRepository>()
                userRepo.clearUserData()

                // Clear cached HTTP clients & reset concurrency guard flag
                val networkClient = get<com.kmp.base.core.network.NetworkClient>()
                networkClient.clearCustomClientCache()
                networkClient.resetLoggingOut()
            },
            onLoginSuccessCallback = {
                val networkClient = get<com.kmp.base.core.network.NetworkClient>()
                val appScope = get<kotlinx.coroutines.CoroutineScope>(
                    org.koin.core.qualifier
                        .named("app_scope")
                )
                appScope.launch {
                    networkClient.resetLoggingOut()
                }
            }
        )
    }
}

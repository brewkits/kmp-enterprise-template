package com.kmp.base.di

import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.TokenProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.qualifier.named
import org.koin.dsl.module
import com.kmp.base.config.AppBuildConfig
import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.common.util.AccountRemover
import com.kmp.base.core.ui.Res
import com.kmp.base.core.ui.account_delete_auth
import com.kmp.base.core.ui.account_delete_title
import com.kmp.base.data.RemoteAccountRemover
import com.kmp.base.data.confirm
import org.jetbrains.compose.resources.getString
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
import com.kmp.base.core.network.showcase.ShowcaseTools
import com.kmp.base.feature.showcase.api.SecurityFactsSource
import com.kmp.base.showcase.AppSecurityFacts
import com.kmp.base.core.database.RoomOutboxDataSource

import com.kmp.base.core.database.AppDatabase
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.database.RoomDatabaseFactory
import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.storage.SecureStorage
import kotlinx.coroutines.runBlocking
import com.kmp.base.core.common.analytics.AnalyticsBridge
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
    single {
        AppLockManager(
            timeSource = com.kmp.base.core.common.auth
                .sleepAwareTimeSource()
        )
    }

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
    // See: CircuitBreakerRegistry — usage: get<CircuitBreakerRegistry>().getOrCreate(get<Environment>().host)
    single { CircuitBreakerRegistry(defaultFailureThreshold = 5, defaultResetTimeoutMs = 60_000L) }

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
        // RealLeakTracker forces a full GC after every cleared view model: debug builds only.
        if (get<com.kmp.base.core.logger.BuildConfiguration>().isDebug) {
            com.kmp.base.core.telemetry
                .RealLeakTracker(get(named("app_scope")))
        } else {
            com.kmp.base.core.telemetry.NoOpLeakTracker
        }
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
        // Environment constants ship with sslPins empty — real pins only ever exist here.
        //
        // Selection is driven by AppBuildConfig.appEnv rather than the old
        // `if (isDebug) DEMO else PRODUCTION`. That rule made AppFlavor.DEV and STAGING
        // unreachable — every branch keyed on them was dead code — and meant a debug build
        // could only ever talk to the offline mock engine, never a real backend.
        fun pinnedFor(host: String): Map<String, List<String>> {
            val pin1 = AppBuildConfig.sslPin1
            val pin2 = AppBuildConfig.sslPin2
            // Guard: shipping placeholder pins would silently disable pinning for every user.
            // Fail fast at startup to catch a misconfigured CI pipeline.
            require(!pin1.contains("PLACEHOLDER") && !pin2.contains("PLACEHOLDER")) {
                "SSL pins are not configured for ${AppBuildConfig.appEnv}. " +
                    "Set SSL_PIN_1 and SSL_PIN_2 environment variables in CI."
            }
            return mapOf(host to listOf(pin1, pin2))
        }

        val selected = when (AppBuildConfig.appEnv) {
            "dev" -> Environment.DEV

            // Signed like production, with a public key the in-process demo server checks.
            "demo" -> Environment.DEMO.copy(xApiKey = Environment.DEMO_SIGNING_KEY)

            // Staging is pinned as well as production: it is the environment most often put
            // behind an intercepting proxy, so leaving it unpinned defeats the point.
            "staging" -> Environment.STAGING.copy(sslPins = pinnedFor("staging-api.brewkits.dev"))

            "prod" -> Environment.PRODUCTION.copy(sslPins = pinnedFor("api.brewkits.dev"))

            // Never fall through to production on an unrecognised value.
            else -> error("Unknown APP_ENV '${AppBuildConfig.appEnv}'")
        }
        val storeUrl = AppBuildConfig.storeUrl
        // A forced update that cannot open the store strands every user on the old version.
        require(storeUrl.isNotEmpty() || selected.flavor != AppFlavor.PRODUCTION) {
            "No store page configured for a production build. Set APP_STORE_ID (iOS)."
        }
        selected.copy(
            isAndroid = AppBuildConfig.isAndroid,
            playStoreUrl = if (AppBuildConfig.isAndroid) storeUrl else "",
            appStoreUrl = if (AppBuildConfig.isAndroid) "" else storeUrl,
        )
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
    // Prefer using DatabaseManager.getDatabase() in suspend contexts.
    single<AppDatabase> {
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { get<DatabaseManager>().getDatabase() }
    }

    // Data Sources
    single<OutboxDataSource> { RoomOutboxDataSource(get()) }

    single<AccountRemover> {
        val biometrics = get<BiometricAuthManager>()
        RemoteAccountRemover(networkClient = get(), sessionManager = get()) {
            biometrics.confirm(
                title = getString(Res.string.account_delete_title),
                subtitle = getString(Res.string.account_delete_auth),
            )
        }
    }

    // ── Device endpoints and push registration ───────────────────────────────
    single {
        com.kmp.base.data.DeviceRemoteDataSource(
            networkClient = get(),
            errorNormalizer = get(),
            responseTransformer = get(),
            platform = if (get<Environment>().isAndroid) "android" else "ios"
        )
    }
    single<com.kmp.base.core.common.sync.OutboxTaskHandler> {
        val device = get<com.kmp.base.data.DeviceRemoteDataSource>()
        com.kmp.base.push
            .PushTokenTaskHandler(device::registerPushToken)
    }
    single {
        val koin = getKoin()
        val tokens = com.kmp.base.core.notifications
            .PushTokenProvider()
        com.kmp.base.push.PushRegistrar(
            currentToken = tokens::getToken,
            deleteToken = tokens::deleteToken,
            // Resolved on use: the database must not be built on the thread asking for this.
            outbox = { RoomOutboxDataSource(koin.get<DatabaseManager>().getDatabase().outboxDao()) },
            drainOutbox = {
                val database = koin.get<DatabaseManager>().getDatabase()
                koin.get<SyncWorker>().performFullSync(RoomOutboxDataSource(database.outboxDao()))
            },
            isSignedIn = { koin.get<SessionManager>().isLoggedIn },
            scope = get(named("app_scope"))
        )
    }

    // Background Sync
    single { SyncWorker(handlers = getAll()) }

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

    // Inspector (DEMO, DEV) and fault injection (DEMO); ShowcaseTools.DISABLED elsewhere.
    single { ShowcaseTools.forEnvironment(get()) }
    // Read only when the showcase's Security tab opens; it exists in every build but nothing
    // outside the showcase resolves it.
    single<SecurityFactsSource> {
        AppSecurityFacts(database = get(), appLock = get(), biometrics = get(), environment = get())
    }

    single {
        val env = get<Environment>()
        val showcase = get<ShowcaseTools>()
        val chaos = showcase.chaos
        // DEMO flavor uses an in-process mock engine, which also serves the injected faults.
        val engine = if (env.flavor == AppFlavor.DEMO) {
            // The demo server checks every request's signature, as a real backend would.
            MockNetworkEngine.get(
                simulatedLatencyMs = 300L,
                chaos = chaos,
                signingKey = env.xApiKey,
                serverConfig = showcase.serverConfig,
            )
        } else {
            null
        }
        // Provide connectivity state via lambda so core:network doesn't depend on core:common.
        // DEMO has no real connection to check; the chaos panel's "offline" switch stands in
        // for one, so going offline runs the same fail-fast path as on a real device.
        val connectivityChecker: () -> Boolean =
            if (chaos != null) {
                { !chaos.state.value.offline }
            } else {
                { get<ConnectivityObserver>().isConnected.value }
            }
        NetworkClient(
            environment = env,
            tokenProvider = get(),
            authConfig = get(),
            json = get(),
            engine = engine,
            connectivityChecker = connectivityChecker,
            networkInspector = showcase.inspector,
        )
    }

    // The exact endpoints this app calls without a session. commonRestPattern() matched on
    // suffixes such as "/refresh" and "/login", so any future endpoint ending that way (e.g.
    // "/v1/orders/refresh") would silently have been sent without the user's token.
    single<com.kmp.base.core.network.AuthConfig> {
        com.kmp.base.core.network.AuthConfig(
            publicPaths = setOf(
                com.kmp.base.data.remote.ApiConstant.LOGIN,
                "/v1/auth/token/refresh",
                // Both are needed before anyone signs in: a forced update, and crash reports.
                com.kmp.base.core.network.showcase.DemoServerConfig.CONFIG_PATH,
                com.kmp.base.diagnostics.CRASH_REPORT_PATH,
            )
        )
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

    // AnalyticsTracker is bound by the platform modules.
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
                    hasToken = (storage.getString(com.kmp.base.core.common.util.StorageKeys.USER_ACCESS_TOKEN) != null)
                }
                hasToken
            },
            onClearData = {
                // Resolved dynamically to avoid circular dependencies. Each step is isolated:
                // one failing store must not leave the others holding this user's data.
                suspend fun step(
                    name: String,
                    block: suspend () -> Unit
                ) {
                    try {
                        block()
                    } catch (e: kotlin.coroutines.cancellation.CancellationException) {
                        throw e
                    } catch (
                        @Suppress("TooGenericExceptionCaught") e: Exception
                    ) {
                        AppLogger.e("Logout", "Failed to clear $name", e)
                    }
                }
                // Everything local first: it is quick, needs no network, and must happen even if
                // the process dies during the calls below.
                val refreshToken = runCatching { get<TokenProvider>().getRefreshToken() }.getOrNull()
                step("tokens") { get<TokenProvider>().clearTokens() }
                // The next person to sign in enrols their own hardware-bound app-lock secret.
                step("app-lock key") { get<com.kmp.base.core.common.auth.BiometricAuthManager>().resetDeviceKey() }
                step("user data") { get<UserRepository>().clearUserData() }
                step("pending uploads and cache metadata") {
                    val database = get<DatabaseManager>().getDatabase()
                    database.outboxDao().deleteAll()
                    database.cacheMetadataDao().deleteAll()
                    // The next person to sign in must not see this one's balances offline.
                    database.walletDao().clear()
                }

                // Clear cached HTTP clients & reset concurrency guard flag
                val networkClient = get<com.kmp.base.core.network.NetworkClient>()
                networkClient.clearCustomClientCache()
                // Ktor caches the bearer token; without this the next user to sign in would
                // keep sending this user's access token.
                networkClient.clearCachedAuthTokens()
                networkClient.resetLoggingOut()

                // Then the two calls that need the network, together and bounded, so an offline
                // device does not hold the logout: revoke the session on the server, and delete
                // this device's push token so a push sent to it cannot be delivered any more.
                // Awaited because the next sign-in registers a push token of its own.
                step("server session and push token") {
                    kotlinx.coroutines.withTimeoutOrNull(SIGN_OUT_NETWORK_TIMEOUT_MS) {
                        val unregister = get<com.kmp.base.push.PushRegistrar>().unregister()
                        if (!refreshToken.isNullOrEmpty()) networkClient.revokeSession(refreshToken)
                        unregister.join()
                    } ?: AppLogger.w("Logout", "Sign-out calls timed out; continuing")
                }
            },
            readUserId = {
                val storage = get<SecureStorage>()
                kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                    storage.getString(com.kmp.base.core.common.util.StorageKeys.USER_ID)
                }
            },
            onLoginSuccessCallback = {
                val networkClient = get<com.kmp.base.core.network.NetworkClient>()
                val appScope = get<kotlinx.coroutines.CoroutineScope>(
                    org.koin.core.qualifier
                        .named("app_scope")
                )
                // A new session must never reuse a token cached for a previous one (e.g. after a
                // forced logout that did not go through onClearData).
                networkClient.clearCachedAuthTokens()
                appScope.launch {
                    networkClient.resetLoggingOut()
                }
            }
        )
    }
}

private const val SIGN_OUT_NETWORK_TIMEOUT_MS = 5_000L

/**
 * The demo build fetches remote config from the demo server (edited from the chaos panel);
 * every other build uses [platformDefault].
 */
fun org.koin.core.scope.Scope.demoRemoteConfigOr(
    platformDefault: () -> com.kmp.base.core.feature.RemoteConfigProvider,
): com.kmp.base.core.feature.RemoteConfigProvider =
    if (get<Environment>().flavor == AppFlavor.DEMO) {
        serverRemoteConfig()
    } else {
        platformDefault()
    }

/** Remote config from the app's own backend, `GET /v1/config`. */
fun org.koin.core.scope.Scope.serverRemoteConfig(): com.kmp.base.core.feature.RemoteConfigProvider {
    val demo = get<Environment>().flavor == AppFlavor.DEMO
    return com.kmp.base.feature.ServerRemoteConfigProvider(
        networkClient = get(),
        errorNormalizer = get(),
        responseTransformer = get(),
        platform = if (get<Environment>().isAndroid) "android" else "ios",
        // The demo server forgets its config on restart, so the app must not remember it either.
        storage = if (demo) null else get(),
    )
}

package com.kmp.base

import android.app.Application
import com.kmp.base.config.AndroidBuildValues
import com.kmp.base.config.AppBuildConfig
import com.kmp.base.core.database.AppDatabase
import com.kmp.base.di.androidModule
import com.kmp.base.di.initKoin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.koin.androidContext
import org.koin.mp.KoinPlatform

import com.kmp.base.core.common.platform.AppContextProvider
import com.kmp.base.core.common.security.PlayIntegrityConfig
import com.kmp.base.core.network.NetworkContextHolder
import com.kmp.base.core.common.worker.schedulePeriodicDataSync
import com.kmp.base.worker.AppWorkerFactory
import dev.brewkits.kmpworkmanager.KmpWorkManager

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // First: the shared code reads build-time configuration through AppBuildConfig, and
        // BuildConfig exists only in this application module.
        AppBuildConfig.init(
            AndroidBuildValues(
                applicationId = BuildConfig.APPLICATION_ID,
                isDebug = BuildConfig.DEBUG,
                appEnv = BuildConfig.APP_ENV,
                sslPin1 = BuildConfig.SSL_PIN_1,
                sslPin2 = BuildConfig.SSL_PIN_2,
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
            )
        )

        // Init before Koin so platform functions (isSystemInDarkTheme, etc.) work immediately.
        AppContextProvider.init(this)
        // Init before Koin so HmacPlugin's deviceIdProvider (reads Settings.Secure.ANDROID_ID) works.
        NetworkContextHolder.init(this)
        PlayIntegrityConfig.cloudProjectNumber = BuildConfig.PLAY_INTEGRITY_PROJECT_NUMBER

        // Setup notification channels
        com.kmp.base.core.notifications.NotificationChannelManager
            .setupChannels(this)

        // androidModule goes in additionalModules, loaded after the common ones, as on iOS. Loaded
        // from this block it came first, so any common default with the same type replaced the
        // Android binding: the common StaticRemoteConfigProvider silently won over Firebase's.
        initKoin(additionalModules = listOf(androidModule)) {
            androidContext(this@MyApplication)
        }

        // Initialize Background Work Manager.
        //
        // This was commented out as "unresolved reference on Android target". The cause was the
        // call shape, not the library: it used `KmpWorkManager.init { registerWorker(...) }`,
        // neither of which exists. The real API is `initialize(context, workerFactory)` plus a
        // factory that maps worker class names to instances. Until now nothing ever constructed
        // AppSyncWorker, so SyncWorker, OutboxDao and OutboxRetryScheduler — including the
        // dedicated v3→v4 database migration — had never executed once.
        KmpWorkManager.initialize(
            context = this,
            workerFactory = AppWorkerFactory()
        )

        // Schedule the recurring outbox drain. Uses ExistingPolicy.KEEP internally, so calling
        // it on every launch does not keep resetting the interval.
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            runCatching {
                KmpWorkManager.getInstance().backgroundTaskScheduler.schedulePeriodicDataSync()
            }.onFailure {
                com.kmp.base.core.logger.AppLogger
                    .e("MyApplication", "Failed to schedule periodic background sync", it)
            }
        }

        // Eager database warm-up: Koin's single{} for AppDatabase calls
        // runBlocking{getDatabaseKey()} internally. Triggering it here on IO
        // ensures the singleton is ready before any ViewModel requests it,
        // avoiding the risk of blocking the Main thread on first access.
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            // Only a warm-up: a failure here must not crash the launch. The same error
            // surfaces to whoever actually needs the database, which retries the open.
            runCatching { KoinPlatform.getKoin().get<AppDatabase>() }
                .onFailure {
                    com.kmp.base.core.logger.AppLogger
                        .e("MyApplication", "Database warm-up failed", it)
                }
        }
    }
}

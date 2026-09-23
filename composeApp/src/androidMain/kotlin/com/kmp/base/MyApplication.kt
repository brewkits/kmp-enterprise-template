package com.kmp.base

import android.app.Application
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
import com.kmp.base.core.network.NetworkContextHolder

class MyApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Init before Koin so platform functions (isSystemInDarkTheme, etc.) work immediately.
        AppContextProvider.init(this)
        // Init before Koin so HmacPlugin's deviceIdProvider (reads Settings.Secure.ANDROID_ID) works.
        NetworkContextHolder.init(this)

        // Setup notification channels
        com.kmp.base.core.notifications.NotificationChannelManager
            .setupChannels(this)

        initKoin {
            androidContext(this@MyApplication)
            modules(listOf(androidModule))
        }

        // Initialize Background Work Manager
        /* Temporarily disabled: unresolved reference on Android target
        KmpWorkManager.init {
            registerWorker("AppSyncWorker") { com.kmp.base.core.common.worker.AppSyncWorker() }
        }
         */

        // Eager database warm-up: Koin's single{} for AppDatabase calls
        // runBlocking{getDatabaseKey()} internally. Triggering it here on IO
        // ensures the singleton is ready before any ViewModel requests it,
        // avoiding the risk of blocking the Main thread on first access.
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            KoinPlatform.getKoin().get<AppDatabase>()
        }
    }
}

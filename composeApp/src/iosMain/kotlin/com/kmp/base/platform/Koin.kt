package com.kmp.base.platform

import com.kmp.base.di.initKoin
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.logger.BuildConfiguration
import com.kmp.base.core.logger.PiiRedactingTree
import com.kmp.base.data.DeviceRemoteDataSource
import com.kmp.base.di.iosModule
import com.kmp.base.diagnostics.CrashReportUploader
import com.kmp.base.diagnostics.CrashRecorder
import com.kmp.base.diagnostics.NonFatalTree
import com.kmp.base.diagnostics.SystemLogTree
import com.kmp.base.diagnostics.installUncaughtExceptionHook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.core.qualifier.named
import org.koin.mp.KoinPlatform

/**
 * Initialize Koin for iOS
 * Called from Swift/Obj-C code
 */
fun doInitKoin() {
    initKoin(additionalModules = listOf(iosModule))
    startDiagnostics()
}

private fun startDiagnostics() {
    val koin = KoinPlatform.getKoin()
    val recorder = koin.get<CrashRecorder>()
    installUncaughtExceptionHook(recorder)
    AppLogger.plant(NonFatalTree(recorder))
    val isDebug = koin.get<BuildConfiguration>().isDebug
    // Debug builds already print everything through DebugTree.
    if (!isDebug) AppLogger.plant(PiiRedactingTree(delegate = SystemLogTree(), isDebug = false))

    // On the app scope: it reads the stored consent and builds the network client, neither of
    // which belongs on the main thread at launch.
    koin.get<CoroutineScope>(named("app_scope")).launch {
        val device = koin.get<DeviceRemoteDataSource>()
        CrashReportUploader(store = koin.get(), consent = koin.get(), send = device::sendCrashReport).run()
    }
}

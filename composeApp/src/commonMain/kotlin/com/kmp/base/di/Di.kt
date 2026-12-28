package com.kmp.base.di

import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration
import com.kmp.base.core.feature.featureToggleModule
import com.kmp.base.core.navigation.DeepLinkRouter
import com.kmp.base.core.network.Environment
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.logger.DebugTree
import com.kmp.base.core.logger.BuildConfiguration
import com.kmp.base.feature.di.featureImplementationModules // Aggregator
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.telemetry.AppTracer
import org.koin.core.Koin
import org.koin.core.qualifier.named
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Core infrastructure modules.
 */
private val coreModules = listOf(
    appModule,
    utilModule,
    viewModelModule,
    featureToggleModule
)

fun initKoin(
    additionalModules: List<Module> = emptyList(),
    config: KoinAppDeclaration? = null
) {
    val startupTrace = AppTracer.start("app_startup")

    startupTrace.addEvent("di_init_start")
    val koinApplication = startKoin {
        config?.invoke(this)
        // SuperApp Architecture: Core + Aggregated Feature Implementations
        modules(coreModules + featureImplementationModules + additionalModules)
    }
    startupTrace.addEvent("di_init_done")

    val koin = koinApplication.koin
    setupLogger(koin)
    // Before any link can arrive: https links are accepted only from the configured domain.
    DeepLinkRouter.universalHosts = setOf(koin.get<Environment>().linkHost.lowercase()) - ""

    // Off the main thread: builds AppDatabase (blocking I/O) via WorkerDependencies.init().
    // See the "worker_dependencies_init" single in AppModule.kt for why this isn't createdAtStart.
    koin.get<CoroutineScope>(named("app_scope")).launch {
        // Builds the database, which can fail (locked Keystore, disk); that must not crash launch.
        runCatching { koin.get<Unit>(named("worker_dependencies_init")) }
            .onFailure { AppLogger.e("Di", "Could not initialise background sync dependencies", it) }
    }

    /*
    // In DEBUG/DEMO mode: validate the entire Koin graph immediately.
    // Note: koin.verify() requires io.insert-koin:koin-test dependency in commonMain.
    val env = koin.getOrNull<Environment>()
    if (env?.flavor == AppFlavor.DEV || env?.flavor == AppFlavor.DEMO) {
        runCatching { koin.verify() }
            .onSuccess { startupTrace.addEvent("koin_graph_verified") }
            .onFailure { e -> AppLogger.w("DI", "Koin graph verification failed: ${e.message}") }
    }
     */

    startupTrace.addEvent("miniapp_registry_start")
    val registry = koin.get<MiniAppRegistry>()
    // Every module contributes its mini-apps as `single<MiniApp>(named(id))`.
    val apps = koin.getAll<MiniApp>()
    registry.registerAll(apps)
    startupTrace.addEvent("miniapp_registry_done")

    startupTrace.end()
}

private fun setupLogger(koin: Koin) {
    val env = koin.getOrNull<Environment>()
    val buildConfig = koin.getOrNull<BuildConfiguration>()

    // The Android module already plants a DebugTree at start-up; planting a second one printed
    // every debug log twice.
    val alreadyPlanted = AppLogger.isPlanted { it is DebugTree }
    if (!alreadyPlanted && (env?.flavor != AppFlavor.PRODUCTION || buildConfig?.isDebug == true)) {
        val config = buildConfig ?: com.kmp.base.core.logger
            .DefaultBuildConfiguration(isDebug = true)
        AppLogger.plant(DebugTree(config))
        AppLogger.d("Di", "AppLogger planted with DebugTree (Flavor: ${env?.flavor})")
    }
}

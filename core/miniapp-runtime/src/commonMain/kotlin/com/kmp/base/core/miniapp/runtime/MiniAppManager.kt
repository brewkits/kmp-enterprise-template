package com.kmp.base.core.miniapp.runtime

import com.kmp.base.core.logger.catching
import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.runtime.security.MiniAppSignatureVerifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.withLock
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** A launched mini-app and the private Koin application its code and UI resolve from. */
class RunningMiniApp internal constructor(
    val app: MiniApp,
    val koin: KoinApplication,
)

/**
 * Manages the lifecycle of active Mini-Apps.
 */
class MiniAppManager(
    private val registry: MiniAppRegistry,
    private val koin: Koin,
    private val signatureVerifier: MiniAppSignatureVerifier
) {
    private val _running = MutableStateFlow<RunningMiniApp?>(null)

    /** The active mini-app with its Koin application: what `MiniAppContainer` shows. */
    val running: StateFlow<RunningMiniApp?> = _running.asStateFlow()

    private val _activeApp = MutableStateFlow<MiniApp?>(null)
    val activeApp: StateFlow<MiniApp?> = _activeApp.asStateFlow()

    // A deep link and a tap can launch at the same time; interleaved, both stopped the same
    // current app and one of them leaked its Koin application.
    private val launchMutex = kotlinx.coroutines.sync.Mutex()

    suspend fun launchApp(id: String): Unit = launchMutex.withLock { launchLocked(id) }

    private suspend fun launchLocked(id: String) {
        val app = registry.getApp(id) ?: return

        // Verify cryptographic signature before initializing scope or calling onCreate
        if (!signatureVerifier.verify(app.manifest)) {
            val errorMsg = "FATAL: Mini-App ${app.manifest.name} (id: $id) has no valid signature. Aborting launch."
            com.kmp.base.core.logger.AppLogger
                .e("MiniAppManager", errorMsg)
            catching {
                val globalErrorManager = koin.get<com.kmp.base.core.common.error.GlobalErrorManager>()
                globalErrorManager.emitError(
                    com.kmp.base.core.error.model.ApiError(
                        messageKey = "error_miniapp_security_verification_failed",
                        messageArgs = listOf(app.manifest.name),
                        severity = com.kmp.base.core.error.model.ErrorSeverity.HIGH
                    )
                )
            }.onFailure {
                com.kmp.base.core.logger.AppLogger
                    .e("MiniAppManager", "Failed to report security failure to GlobalErrorManager", it)
            }
            throw com.kmp.base.core.miniapp.api
                .MiniAppSecurityException(errorMsg)
        }

        closeCurrentApp()

        val own = isolatedKoin(app)
        app.scope = own.koin.createScope("miniapp_$id", named("MiniApp"))

        try {
            app.onCreate()
            app.onStart()
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Throwable
        ) {
            // Cleanup and rethrow, cancellation included. Without this its Koin leaked and the
            // app was left half-created.
            app.scope = null
            own.close()
            throw e
        }

        _running.value = RunningMiniApp(app, own)
        _activeApp.value = app
    }

    fun closeCurrentApp() {
        val current = _running.value ?: return
        // No longer active whatever onStop does.
        _activeApp.value = null
        _running.value = null
        try {
            current.app.onStop()
        } finally {
            current.app.scope = null
            current.koin.close()
        }
    }

    /**
     * A Koin application holding the bridge and the mini-app's own modules, not linked to the
     * host's. The bridge is resolved on first use: it depends on this manager.
     */
    private fun isolatedKoin(app: MiniApp): KoinApplication =
        koinApplication {
            // A mini-app must not replace the bridge with one of its own.
            allowOverride(false)
            modules(listOf(module { single<MiniAppBridge> { this@MiniAppManager.koin.get() } }) + app.modules)
        }
}

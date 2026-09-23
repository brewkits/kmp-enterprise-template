package com.kmp.base.core.miniapp.runtime

import com.kmp.base.core.miniapp.api.MiniApp
import com.kmp.base.core.miniapp.api.MiniAppRegistry
import com.kmp.base.core.miniapp.runtime.security.MiniAppSignatureVerifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.koin.core.Koin
import org.koin.core.qualifier.named

/**
 * Manages the lifecycle of active Mini-Apps.
 */
class MiniAppManager(
    private val registry: MiniAppRegistry,
    private val koin: Koin,
    private val signatureVerifier: MiniAppSignatureVerifier
) {
    private val _activeApp = MutableStateFlow<MiniApp?>(null)
    val activeApp: StateFlow<MiniApp?> = _activeApp.asStateFlow()

    suspend fun launchApp(id: String) {
        val app = registry.getApp(id) ?: return

        // Verify cryptographic signature before initializing scope or calling onCreate
        if (!signatureVerifier.verify(app.manifest)) {
            val errorMsg = "FATAL: Mini-App ${app.manifest.name} (id: $id) has an invalid or unsigned signature! Aborting launch."
            com.kmp.base.core.logger.AppLogger
                .e("MiniAppManager", errorMsg)
            try {
                val globalErrorManager = koin.get<com.kmp.base.core.common.error.GlobalErrorManager>()
                globalErrorManager.emitError(
                    com.kmp.base.core.error.model.ApiError(
                        messageKey = "error_miniapp_security_verification_failed",
                        messageArgs = listOf(app.manifest.name),
                        severity = com.kmp.base.core.error.model.ErrorSeverity.HIGH
                    )
                )
            } catch (e: Exception) {
                com.kmp.base.core.logger.AppLogger
                    .e("MiniAppManager", "Failed to report security failure to GlobalErrorManager", e)
            }
            throw com.kmp.base.core.miniapp.api
                .MiniAppSecurityException(errorMsg)
        }

        // Stop current app if any
        val currentApp = _activeApp.value
        if (currentApp != null) {
            currentApp.onStop()
            currentApp.scope?.close()
            currentApp.scope = null
        }

        // Evict any stale scope from a previous incomplete lifecycle (e.g. force-quit mid-session).
        // koin.getScope() throws if the scope doesn't exist — runCatching handles that gracefully.
        val scopeId = "miniapp_$id"
        runCatching { koin.getScope(scopeId).close() }

        val scope = koin.getOrCreateScope(scopeId, named("MiniAppScope"))
        app.scope = scope

        app.onCreate()
        app.onStart()

        _activeApp.value = app
    }

    fun closeCurrentApp() {
        val currentApp = _activeApp.value
        if (currentApp != null) {
            currentApp.onStop()
            currentApp.scope?.close()
            currentApp.scope = null
            _activeApp.value = null
        }
    }
}

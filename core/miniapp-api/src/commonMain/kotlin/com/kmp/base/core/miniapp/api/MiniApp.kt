package com.kmp.base.core.miniapp.api

import androidx.compose.runtime.Composable
import org.koin.core.scope.Scope

/**
 * Metadata defining a Mini-App's identity and capabilities.
 */
data class MiniAppManifest(
    val id: String,
    val name: String,
    val version: String,
    val iconUrl: String? = null,
    val entryDeepLink: String,
    val requiredPermissions: List<String> = emptyList(),
    val signature: String = ""
)

/**
 * The standard contract for all Mini-Apps in the ecosystem.
 *
 * Each Mini-App must implement this interface in its `:impl` module.
 * The Main App uses this contract to manage the Mini-App lifecycle and UI.
 */
interface MiniApp {
    val manifest: MiniAppManifest

    /**
     * The Koin scope managing this Mini-App's private dependencies.
     * Set by the [MiniAppManager] during launch.
     */
    var scope: Scope?

    /**
     * Called when the Mini-App is first loaded into memory.
     */
    fun onCreate()

    /**
     * Called when the user navigates into the Mini-App.
     */
    fun onStart()

    /**
     * Called when the user leaves the Mini-App or it is being evicted from memory.
     * Use this to cancel long-running tasks and clear local caches.
     */
    fun onStop()

    /**
     * The entry point for the Mini-App's UI.
     * Will be wrapped in a [FeatureErrorBoundary] by the Host App.
     */
    @Composable
    fun Content(params: Map<String, String>)
}

public class MiniAppSecurityException(
    message: String
) : Exception(message)

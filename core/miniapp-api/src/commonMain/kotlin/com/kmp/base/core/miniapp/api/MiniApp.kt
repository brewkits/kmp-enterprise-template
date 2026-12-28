package com.kmp.base.core.miniapp.api

import androidx.compose.runtime.Composable
import org.koin.core.module.Module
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
     * This mini-app's own definitions. They are loaded into a Koin application of its own, which
     * holds nothing of the host's but [MiniAppBridge]: asking it for any other host type fails.
     */
    val modules: List<Module> get() = emptyList()

    /**
     * A scope of that private Koin application, open from launch until the mini-app is closed.
     * Set by the `MiniAppManager`.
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

package com.kmp.base.core.miniapp.runtime

import com.kmp.base.core.common.analytics.AnalyticsEvent
import com.kmp.base.core.common.analytics.AnalyticsTracker
import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.PermissionProxy
import com.kmp.base.core.navigation.Navigator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

import com.kmp.base.core.navigation.NavRoute

/**
 * Implementation of the [MiniAppBridge] providing Host App services to Mini-Apps.
 */
class MiniAppBridgeImpl(
    private val navigator: Navigator,
    private val analyticsTracker: AnalyticsTracker,
    private val miniAppManager: MiniAppManager,
    private val permissionProxy: PermissionProxy,
    private val publicPreferencesProvider: com.kmp.base.core.miniapp.api.PublicPreferencesProvider
) : MiniAppBridge {
    override fun navigateTo(deepLink: String) {
        // Simple mapping for this research phase.
        // In production, this would go through DeepLinkRouter.
        if (deepLink.contains("home")) {
            navigator.navigateTo(NavRoute.Home)
        }
    }

    override fun trackEvent(event: AnalyticsEvent) {
        analyticsTracker.track(event)
    }

    override suspend fun requestPermission(permission: String): Boolean {
        val app = miniAppManager.activeApp.value
        val manifest = app?.manifest
        if (manifest == null) return false
        
        // 🛡️ Sandboxing: Ensure requested permission is declared in Manifest
        if (!manifest.requiredPermissions.contains(permission)) {
            com.kmp.base.core.logger.AppLogger.e(
                "MiniAppBridge", 
                "⛔ SANDBOX BLOCK: Mini-App '${manifest.name}' attempted to request undeclared permission: $permission. Must be declared in MiniAppManifest."
            )
            return false
        }
        
        return permissionProxy.requestPermission(permission, manifest.name)
    }

    override fun getPublicPreferences(): Flow<Map<String, String>> {
        return publicPreferencesProvider.getPublicPreferences()
    }
}

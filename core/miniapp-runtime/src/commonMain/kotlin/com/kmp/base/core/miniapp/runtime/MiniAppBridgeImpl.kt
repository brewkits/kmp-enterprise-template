package com.kmp.base.core.miniapp.runtime

import com.kmp.base.core.common.analytics.AnalyticsEvent
import com.kmp.base.core.common.analytics.AnalyticsTracker
import com.kmp.base.core.miniapp.api.MiniAppBridge
import com.kmp.base.core.miniapp.api.PermissionProxy
import com.kmp.base.core.navigation.Navigator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

import com.kmp.base.core.navigation.DeepLinkRouter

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
    // The same parser and rules as links from outside: a mini-app gets no debug routes.
    override fun navigateTo(deepLink: String) {
        val route = DeepLinkRouter.parse(deepLink)?.let { DeepLinkRouter.toNavRoute(it) }
        if (route != null) navigator.navigateTo(route)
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

    override fun getPublicPreferences(): Flow<Map<String, String>> = publicPreferencesProvider.getPublicPreferences()
}

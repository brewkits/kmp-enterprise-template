package com.kmp.base.core.miniapp.runtime.permission

import com.kmp.base.core.miniapp.runtime.MiniAppBridgeImpl
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.common.permission.AppPermission
import com.kmp.base.core.common.permission.PermissionManager
import com.kmp.base.core.common.permission.PermissionState
import com.kmp.base.core.miniapp.api.PermissionProxy

/**
 * Proxies permission requests from Mini-Apps to the Host App's [PermissionManager].
 * [MiniAppBridgeImpl] has already checked that the mini-app's signed manifest declares it. The
 * system prompt names the host app: a product that runs other companies' mini-apps should first
 * show a dialog of its own that names [miniAppName][requestPermission].
 */
public class HostPermissionProxy(
    private val permissionManager: PermissionManager
) : PermissionProxy {
    override suspend fun requestPermission(
        permission: String,
        miniAppName: String
    ): Boolean {
        // Map requested string to Host AppPermission
        val appPermission = appPermissionFor(permission)
        if (appPermission == null) {
            AppLogger.w("MiniAppPermission", "$miniAppName asked for an unknown permission: $permission")
            return false
        }

        // Forward to the Host App's Permission Manager
        val state = permissionManager.requestPermission(appPermission)
        return state == PermissionState.GRANTED
    }
}

/** Manifests name Android permissions; the host speaks [AppPermission]. */
internal fun appPermissionFor(name: String): AppPermission? =
    when (name.removePrefix("android.permission.").uppercase()) {
        "CAMERA" -> AppPermission.CAMERA
        "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "LOCATION" -> AppPermission.LOCATION
        "POST_NOTIFICATIONS", "NOTIFICATION" -> AppPermission.NOTIFICATION
        "READ_MEDIA_IMAGES", "GALLERY" -> AppPermission.GALLERY
        "READ_CONTACTS", "CONTACTS" -> AppPermission.CONTACTS
        else -> null
    }

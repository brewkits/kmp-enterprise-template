package com.kmp.base.core.miniapp.runtime.permission

import com.kmp.base.core.common.permission.AppPermission
import com.kmp.base.core.common.permission.PermissionManager
import com.kmp.base.core.common.permission.PermissionState
import com.kmp.base.core.miniapp.api.PermissionProxy

/**
 * Proxies permission requests from Mini-Apps to the Host App's [PermissionManager].
 * In a full production implementation, this should show a transparency dialog
 * (e.g., "$miniAppName is requesting access to Camera") before making the system call.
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
            println("HostPermissionProxy: Unknown permission requested by $miniAppName: $permission")
            return false
        }

        // Simulate Transparency UI
        println("==================================================")
        println("TRANSPARENCY PROXY: '$miniAppName' is requesting '$permission'")
        println("==================================================")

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

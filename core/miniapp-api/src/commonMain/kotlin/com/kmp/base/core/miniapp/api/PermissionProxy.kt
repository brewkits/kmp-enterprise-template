package com.kmp.base.core.miniapp.api

/**
 * Proxy to intercept and handle permission requests from a Mini-App to the Main App.
 */
interface PermissionProxy {
    /**
     * Request a permission on behalf of a Mini-App.
     * @param permission The system permission string (e.g., "Camera", "Location")
     * @param miniAppName The name of the Mini-App requesting the permission
     * @return true if granted, false otherwise.
     */
    suspend fun requestPermission(
        permission: String,
        miniAppName: String
    ): Boolean
}

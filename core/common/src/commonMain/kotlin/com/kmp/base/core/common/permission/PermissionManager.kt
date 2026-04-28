package com.kmp.base.core.common.permission

/**
 * Brewkits - Grant
 * Generic Permission types for the KMP project.
 */
enum class AppPermission {
    CAMERA,
    LOCATION,
    NOTIFICATION,
    GALLERY,
    CONTACTS
}

/**
 * Permission state for UI handling.
 */
enum class PermissionState {
    GRANTED,
    DENIED,
    PERMANENTLY_DENIED,
    NOT_DETERMINED
}

/**
 * Interface for Permission Handling, wrapping your 'Grant' library.
 */
interface PermissionManager {
    /**
     * Checks current status without requesting.
     */
    suspend fun checkPermission(permission: AppPermission): PermissionState

    /**
     * Requests permission from OS.
     * Note: Implementation must handle Lifecycle (Resume/Pause) correctly to avoid hanging.
     */
    suspend fun requestPermission(permission: AppPermission): PermissionState

    /**
     * Checks if the permission is correctly declared in Manifest (Android) or Info.plist (iOS).
     * Critical for preventing production crashes.
     */
    fun isDeclared(permission: AppPermission): Boolean

    fun openAppSettings()
}

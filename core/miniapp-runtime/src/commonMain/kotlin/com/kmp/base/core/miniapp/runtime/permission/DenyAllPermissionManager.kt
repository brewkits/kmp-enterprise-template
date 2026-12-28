package com.kmp.base.core.miniapp.runtime.permission

import com.kmp.base.core.common.permission.AppPermission
import com.kmp.base.core.common.permission.PermissionManager
import com.kmp.base.core.common.permission.PermissionState

/**
 * Used while the host registers no real [PermissionManager]: every mini-app permission request is
 * refused instead of crashing dependency resolution.
 */
internal class DenyAllPermissionManager : PermissionManager {
    override suspend fun checkPermission(permission: AppPermission): PermissionState = PermissionState.DENIED

    override suspend fun requestPermission(permission: AppPermission): PermissionState = PermissionState.DENIED

    override fun isDeclared(permission: AppPermission): Boolean = false

    override fun openAppSettings() = Unit
}

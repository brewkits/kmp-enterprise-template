package com.kmp.base.core.miniapp.runtime.permission

import com.kmp.base.core.common.permission.AppPermission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PermissionNamesTest {
    @Test
    fun `manifest permission names map to host permissions`() {
        assertEquals(AppPermission.LOCATION, appPermissionFor("android.permission.ACCESS_FINE_LOCATION"))
        assertEquals(AppPermission.CAMERA, appPermissionFor("android.permission.CAMERA"))
        assertEquals(AppPermission.NOTIFICATION, appPermissionFor("android.permission.POST_NOTIFICATIONS"))
        assertEquals(AppPermission.CONTACTS, appPermissionFor("contacts"))
        assertNull(appPermissionFor("android.permission.SEND_SMS"))
    }
}

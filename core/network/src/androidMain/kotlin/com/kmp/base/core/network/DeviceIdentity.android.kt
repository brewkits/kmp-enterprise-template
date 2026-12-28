package com.kmp.base.core.network

import android.provider.Settings

actual fun rawDeviceIdentifier(): String =
    Settings.Secure.getString(
        NetworkContextHolder.context.contentResolver,
        Settings.Secure.ANDROID_ID
    ) ?: "unknown-android-device"

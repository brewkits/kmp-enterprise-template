package com.kmp.base.core.network

import android.content.Context
import android.provider.Settings

/**
 * Holds the Application Context for [rawDeviceIdentifier], which is a top-level `expect fun`
 * and can't receive parameters. Mirrors the equivalent holder in `core:common`'s AppSetting.kt —
 * duplicated rather than shared because `core:common` depends on `core:network`, not vice versa.
 *
 * Set once in `Application.onCreate()`, before any request needing HMAC signing is made.
 */
object NetworkContextHolder {
    private var _context: Context? = null

    val context: Context
        get() = _context ?: error(
            "NetworkContextHolder not initialized. Call NetworkContextHolder.init(applicationContext) in Application.onCreate()."
        )

    fun init(context: Context) {
        _context = context.applicationContext
    }
}

actual fun rawDeviceIdentifier(): String =
    Settings.Secure.getString(
        NetworkContextHolder.context.contentResolver,
        Settings.Secure.ANDROID_ID
    ) ?: "unknown-android-device"

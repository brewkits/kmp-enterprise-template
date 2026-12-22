package com.kmp.base.config

import platform.Foundation.NSBundle
import kotlin.experimental.ExperimentalNativeApi

/**
 * iOS actual reads SSL pins from Info.plist.
 *
 * Set these keys in Xcode Build Settings → Info.plist → Add key:
 *   SslPin1  → $(SSL_PIN_1)   (mapped from an Xcode user-defined build setting)
 *   SslPin2  → $(SSL_PIN_2)
 *
 * In CI, set `SSL_PIN_1` and `SSL_PIN_2` as Xcode build environment variables and
 * reference them from the xcconfig / Build Settings so they land in Info.plist at
 * archive time. The keys never appear in source control.
 */
@OptIn(ExperimentalNativeApi::class)
actual object AppBuildConfig {
    actual val sslPin1: String
        get() = (NSBundle.mainBundle.objectForInfoDictionaryKey("SslPin1") as? String)
            ?.takeIf { it.isNotBlank() }
            ?: "sha256/PLACEHOLDER_NOT_CONFIGURED="

    actual val sslPin2: String
        get() = (NSBundle.mainBundle.objectForInfoDictionaryKey("SslPin2") as? String)
            ?.takeIf { it.isNotBlank() }
            ?: "sha256/PLACEHOLDER_NOT_CONFIGURED="

    actual val isDebug: Boolean
        get() = Platform.isDebugBinary

    /**
     * Set `AppEnv` in `iosApp/Configuration/Config.xcconfig` (e.g. `APP_ENV=staging`) and map
     * it into Info.plist as `AppEnv = $(APP_ENV)`. Falls back to the offline demo backend so a
     * misconfigured build cannot silently talk to production.
     */
    actual val appEnv: String
        get() = (NSBundle.mainBundle.objectForInfoDictionaryKey("AppEnv") as? String)
            ?.takeIf { it.isNotBlank() }
            ?: "demo"

    actual val isAndroid: Boolean get() = false

    /** From `AppStoreId` in Info.plist (`APP_STORE_ID` in Config.xcconfig, or the release lane). */
    actual val storeUrl: String
        get() = (NSBundle.mainBundle.objectForInfoDictionaryKey("AppStoreId") as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            ?.let { "https://apps.apple.com/app/id$it" }
            .orEmpty()
}

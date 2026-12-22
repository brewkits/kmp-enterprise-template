package com.kmp.base.config

actual object AppBuildConfig {
    actual val sslPin1: String get() = com.kmp.base.BuildConfig.SSL_PIN_1
    actual val sslPin2: String get() = com.kmp.base.BuildConfig.SSL_PIN_2
    actual val isDebug: Boolean get() = com.kmp.base.BuildConfig.DEBUG
    actual val appEnv: String get() = com.kmp.base.BuildConfig.APP_ENV
    actual val isAndroid: Boolean get() = true

    // Derived from the real applicationId, so a renamed app never points at the template's page.
    actual val storeUrl: String
        get() = "https://play.google.com/store/apps/details?id=${com.kmp.base.BuildConfig.APPLICATION_ID}"
}

package com.kmp.base.config

actual object AppBuildConfig {
    actual val sslPin1: String get() = com.kmp.base.BuildConfig.SSL_PIN_1
    actual val sslPin2: String get() = com.kmp.base.BuildConfig.SSL_PIN_2
    actual val isDebug: Boolean get() = com.kmp.base.BuildConfig.DEBUG
}

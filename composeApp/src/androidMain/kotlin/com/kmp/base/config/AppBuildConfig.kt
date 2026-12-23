package com.kmp.base.config

/**
 * Build-time values of the Android app, handed over by :androidApp at start-up.
 *
 * BuildConfig belongs to the application module, which this shared library cannot depend on,
 * so `MyApplication.onCreate` passes them in through [init] before anything else runs.
 */
public data class AndroidBuildValues(
    val applicationId: String,
    val isDebug: Boolean,
    val appEnv: String,
    val sslPin1: String,
    val sslPin2: String,
    val versionName: String,
    val versionCode: Int,
)

actual object AppBuildConfig {
    @Volatile
    private var values: AndroidBuildValues? = null

    /** Called once by the application, first thing in `Application.onCreate`. */
    fun init(buildValues: AndroidBuildValues) {
        values = buildValues
    }

    private val current: AndroidBuildValues
        get() = checkNotNull(values) { "AppBuildConfig.init was not called by the Application" }

    actual val sslPin1: String get() = current.sslPin1
    actual val sslPin2: String get() = current.sslPin2
    actual val isDebug: Boolean get() = current.isDebug
    actual val appEnv: String get() = current.appEnv
    actual val isAndroid: Boolean get() = true

    val versionName: String get() = current.versionName
    val versionCode: Int get() = current.versionCode

    // Derived from the real applicationId, so a renamed app never points at the template's page.
    actual val storeUrl: String
        get() = "https://play.google.com/store/apps/details?id=${current.applicationId}"
}

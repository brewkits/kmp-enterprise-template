package com.kmp.base.logger

import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.kmp.base.core.logger.AppLogLevel
import com.kmp.base.core.logger.LogTree

/**
 * LogTree that forwards ERROR-level logs to Firebase Crashlytics.
 *
 * - Non-fatal exceptions are recorded via [FirebaseCrashlytics.recordException].
 * - Error messages without a throwable are added as breadcrumbs via [FirebaseCrashlytics.log].
 * - All calls are wrapped in a try-catch so a Crashlytics initialisation failure
 *   (e.g. missing google-services.json in CI) never crashes the host app.
 */
class FirebaseCrashlyticsTree : LogTree {
    override fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable?
    ): Boolean {
        if (level != AppLogLevel.ERROR) return false

        try {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.log("[$tag] $message")
            if (throwable != null) {
                crashlytics.recordException(throwable)
            }
        } catch (_: Exception) {
            // Firebase not initialised (CI environment, missing google-services.json).
            // Silently drop rather than crashing the app.
        }

        return true
    }
}

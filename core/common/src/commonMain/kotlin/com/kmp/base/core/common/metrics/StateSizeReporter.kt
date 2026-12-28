package com.kmp.base.core.common.metrics

import kotlin.concurrent.Volatile

interface StateSizeReporterImpl {
    fun reportStateSize(
        screenName: String,
        sizeBytes: Int,
        isWarning: Boolean,
        isHardLimit: Boolean
    )
}

private class NoOpStateSizeReporterImpl : StateSizeReporterImpl {
    override fun reportStateSize(
        screenName: String,
        sizeBytes: Int,
        isWarning: Boolean,
        isHardLimit: Boolean
    ) = Unit
}

/**
 * Global singleton for reporting MVI state serialization size metrics.
 *
 * Configure once at app startup (in androidModule or iosModule) with a platform-specific
 * reporter (e.g., CrashlyticsStateSizeReporter). Defaults to no-op so existing ViewModels
 * are unaffected until the reporter is configured.
 */
object StateSizeReporter {
    @Volatile
    private var impl: StateSizeReporterImpl = NoOpStateSizeReporterImpl()

    fun configure(reporter: StateSizeReporterImpl) {
        impl = reporter
    }

    fun reportStateSize(
        screenName: String,
        sizeBytes: Int,
        isWarning: Boolean,
        isHardLimit: Boolean
    ) {
        impl.reportStateSize(screenName, sizeBytes, isWarning, isHardLimit)
    }
}

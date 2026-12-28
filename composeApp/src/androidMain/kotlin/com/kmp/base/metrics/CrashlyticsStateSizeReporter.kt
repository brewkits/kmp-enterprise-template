package com.kmp.base.metrics

import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.kmp.base.core.common.metrics.StateSizeReporterImpl

class CrashlyticsStateSizeReporter : StateSizeReporterImpl {
    override fun reportStateSize(
        screenName: String,
        sizeBytes: Int,
        isWarning: Boolean,
        isHardLimit: Boolean
    ) {
        if (isHardLimit) {
            FirebaseCrashlytics.getInstance().recordException(
                IllegalStateException("STATE_SIZE_HARD_LIMIT: $screenName exceeded 50KB with ${sizeBytes}B")
            )
        } else if (isWarning) {
            FirebaseCrashlytics.getInstance().log("STATE_SIZE_WARN: $screenName = ${sizeBytes}B")
        }
    }
}

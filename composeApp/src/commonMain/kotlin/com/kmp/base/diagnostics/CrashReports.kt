package com.kmp.base.diagnostics

import com.kmp.base.core.common.privacy.PrivacyConsent
import com.kmp.base.core.logger.AppLogLevel
import com.kmp.base.core.logger.LogTree
import com.kmp.base.core.logger.PiiRedactingTree
import com.kmp.base.core.network.randomUUID
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlin.time.Clock

/** Where crash reports are posted; the backend answers any 2xx to accept one. */
const val CRASH_REPORT_PATH = "/v1/diagnostics/crashes"

/** [CrashReport.kind] of an error the app logged and survived. */
internal const val NON_FATAL = "nonfatal"

/**
 * One crash or serious error, for platforms without a vendor crash SDK (iOS). [stackTrace] is a
 * Kotlin stack trace, or for `native` reports the JSON MetricKit delivered.
 */
@Serializable
data class CrashReport(
    val id: String,
    /** `kotlin` (uncaught exception), `native` (from MetricKit) or `nonfatal` (a logged error). */
    val kind: String,
    val platform: String,
    val appVersion: String,
    val buildNumber: String,
    val osVersion: String,
    val occurredAtMillis: Long,
    val message: String,
    val stackTrace: String,
)

/** Keeps reports on the device until they can be sent. Must work while the app is crashing. */
interface CrashReportStore {
    /** Stores [report]; when full, the oldest one makes room. */
    fun save(report: CrashReport)

    fun all(): List<CrashReport>

    fun delete(id: String)
}

/** Builds reports, with personal data removed, and hands them to [store]. */
class CrashRecorder(
    private val store: CrashReportStore,
    private val platform: String,
    private val appVersion: String,
    private val buildNumber: String,
    private val osVersion: String,
    private val nowMillis: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    fun record(
        kind: String,
        message: String,
        stackTrace: String,
    ) = store.save(
        CrashReport(
            id = randomUUID(),
            kind = kind,
            platform = platform,
            appVersion = appVersion,
            buildNumber = buildNumber,
            osVersion = osVersion,
            occurredAtMillis = nowMillis(),
            message = PiiRedactingTree.redactPii(message).take(MAX_MESSAGE),
            stackTrace = PiiRedactingTree.redactPii(stackTrace).take(MAX_STACK),
        ),
    )

    private companion object {
        const val MAX_MESSAGE = 1_000
        const val MAX_STACK = 200_000
    }
}

/** Records logged errors that carry an exception, as Crashlytics does with non-fatals on Android. */
class NonFatalTree(
    private val recorder: CrashRecorder,
) : LogTree {
    override fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable?,
    ): Boolean {
        if (level != AppLogLevel.ERROR || throwable == null) return false
        recorder.record(NON_FATAL, "[$tag] $message", throwable.stackTraceToString())
        return true
    }
}

/**
 * Sends stored reports, but only once the user has allowed crash reports; if they said no, the
 * reports are deleted unsent. Until they answer, reports wait on the device.
 */
class CrashReportUploader(
    private val store: CrashReportStore,
    private val consent: PrivacyConsent,
    private val send: suspend (CrashReport) -> Boolean,
) {
    /** Runs for the life of the app, acting on the stored choice and on every change to it. */
    suspend fun run() {
        consent.loaded.first { it }
        consent.choices.collect { choices ->
            when {
                choices.crashReports -> sendAll()
                choices.decided -> store.all().forEach { store.delete(it.id) }
            }
        }
    }

    // A failed send keeps the report, and the rest, for the next launch.
    private suspend fun sendAll() {
        for (report in store.all()) {
            if (!send(report)) return
            store.delete(report.id)
        }
    }
}

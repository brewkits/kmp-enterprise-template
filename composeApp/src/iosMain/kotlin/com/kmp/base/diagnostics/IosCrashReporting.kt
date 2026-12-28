package com.kmp.base.diagnostics

import com.kmp.base.core.logger.AppLogLevel
import com.kmp.base.core.logger.LogTree
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.serialization.json.Json
import org.koin.mp.KoinPlatform
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSLog
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile
import kotlin.experimental.ExperimentalNativeApi

/** One small JSON file per report in Application Support: no database or keychain needed. */
@OptIn(ExperimentalForeignApi::class)
class IosCrashReportStore(
    private val directory: String = defaultDirectory(),
) : CrashReportStore {
    private val files = NSFileManager.defaultManager

    override fun save(report: CrashReport) {
        files.createDirectoryAtPath(directory, withIntermediateDirectories = true, attributes = null, error = null)
        // Logged errors make room before crashes do, and older reports before newer ones.
        names()
            .sorted()
            .sortedBy { "-$NON_FATAL-" !in it }
            .let { it.take((it.size - MAX_REPORTS + 1).coerceAtLeast(0)) }
            .forEach { files.removeItemAtPath("$directory/$it", error = null) }
        // Named by time first, so sorting the names sorts the reports by age.
        val path = "$directory/${report.occurredAtMillis}-${report.kind}-${report.id}.json"
        val json = Json.encodeToString(report)
        @Suppress("CAST_NEVER_SUCCEEDS")
        (json as NSString).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
    }

    override fun all(): List<CrashReport> =
        names().sorted().mapNotNull { name ->
            val path = "$directory/$name"
            val report = NSString
                .stringWithContentsOfFile(path, encoding = NSUTF8StringEncoding, error = null)
                ?.let { runCatching { Json.decodeFromString<CrashReport>(it) }.getOrNull() }
            // Unreadable (half written, or from another version): it can never be sent.
            if (report == null) files.removeItemAtPath(path, error = null)
            report
        }

    override fun delete(id: String) {
        names().filter { it.endsWith("-$id.json") }.forEach { files.removeItemAtPath("$directory/$it", error = null) }
    }

    private fun names(): List<String> {
        val entries = files.contentsOfDirectoryAtPath(directory, error = null).orEmpty()
        return entries.filterIsInstance<String>()
    }

    private companion object {
        const val MAX_REPORTS = 20

        fun defaultDirectory(): String {
            val support = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
            return "${support.first()}/crash_reports"
        }
    }
}

/** Warnings and errors to the system log (Console.app, sysdiagnose), where release builds had none. */
class SystemLogTree : LogTree {
    override fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable?,
    ): Boolean {
        val cause = throwable?.let { " | ${it::class.simpleName}: ${it.message}" }.orEmpty()
        // The text goes in as the format, so its own "%" signs are escaped.
        NSLog("${level.name} [$tag]: $message$cause".replace("%", "%%"))
        return true
    }
}

/** Records an uncaught Kotlin exception before the process ends as it would have anyway. */
@OptIn(ExperimentalNativeApi::class)
internal fun installUncaughtExceptionHook(recorder: CrashRecorder) {
    val previous = getUnhandledExceptionHook()
    setUnhandledExceptionHook { error ->
        runCatching { recorder.record("kotlin", error.toString(), error.stackTraceToString()) }
        if (previous != null) previous(error) else terminateWithUnhandledException(error)
    }
}

/**
 * A crash diagnostic from MetricKit: signals and Swift or Objective-C crashes, which the Kotlin
 * hook cannot see. iOS delivers it on a later launch. Called from Swift.
 */
fun onNativeCrashDiagnostic(json: String) {
    KoinPlatform.getKoin().get<CrashRecorder>().record("native", "MetricKit crash diagnostic", json)
}

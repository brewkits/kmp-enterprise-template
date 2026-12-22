package com.kmp.base.core.logger

/**
 * A tree that handles logging for AppLogger.
 *
 * Inspired by Timber's Tree pattern, this allows pluggable logging implementations.
 * Each tree can decide how to handle logs based on level, tag, and message.
 *
 * Example implementations:
 * - [DebugTree]: Logs to platform console (Logcat/NSLog)
 * - CrashlyticsTree: Sends ERROR logs to Firebase Crashlytics
 * - FileTree: Writes logs to file
 * - AnalyticsTree: Sends INFO logs to analytics
 *
 * Usage:
 * ```kotlin
 * // Plant trees during app initialization
 * val buildConfig: BuildConfiguration = ... // get from Koin
 * if (buildConfig.isDebug) {
 *     AppLogger.plant(DebugTree(buildConfig))
 * }
 * AppLogger.plant(CrashlyticsTree())  // Always active
 * ```
 * // Use logger as normal
 * AppLogger.d("TAG", "Debug message")  // Only DebugTree logs this
 * AppLogger.e("TAG", "Error", ex)      // Both trees log this
 * ```
 */
interface LogTree {
    /**
     * Called when a log is written.
     *
     * @param level The log level
     * @param tag The log tag
     * @param message The log message
     * @param throwable Optional exception
     * @return true if this tree handled the log, false otherwise
     */
    fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable? = null
    ): Boolean
}

/**
 * A tree that logs to the platform console (Logcat on Android, NSLog on iOS).
 *
 * This tree can be configured to only log in debug builds via the [buildConfig].
 */
class DebugTree(
    private val buildConfig: BuildConfiguration
) : LogTree {
    override fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable?
    ): Boolean {
        if (!buildConfig.isDebug) return false

        // Skip platform log in unit tests (handled by buildConfig check)
        if (buildConfig.isDebug) {
            try {
                platformLog(level, tag, message, throwable)
            } catch (e: Exception) {
                // Ignore platform log errors in non-platform environments (tests)
            }
        }
        return true
    }
}

/**
 * Example tree that only logs ERROR level to simulate Crashlytics reporting.
 *
 * In a real implementation, this would send logs to Firebase Crashlytics.
 * This tree runs in both Debug and Release builds.
 */
class CrashlyticsTree : LogTree {
    override fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable?
    ): Boolean {
        // Only log errors to Crashlytics
        if (level != AppLogLevel.ERROR) return false

        // In production, this would call:
        // FirebaseCrashlytics.getInstance().log("[$tag] $message")
        // if (throwable != null) {
        //     FirebaseCrashlytics.getInstance().recordException(throwable)
        // }

        // For now, just simulate by logging to platform (even in Release)
        try {
            platformLog(level, tag, "[Crashlytics] $message", throwable)
        } catch (e: Exception) {
            // Ignore platform log errors in non-platform environments (tests)
        }
        return true
    }
}

/**
 * A tree that masks Personally Identifiable Information (PII) from log messages
 * before forwarding them to a [delegate] tree.
 *
 * ## Behaviour by build type
 *
 * | Build    | DEBUG/INFO              | WARNING                   | ERROR                     |
 * |----------|-------------------------|---------------------------|---------------------------|
 * | Debug    | Pass through as-is      | Pass through as-is        | Pass through as-is        |
 * | Release  | **Dropped entirely**    | Forward with PII redacted | Forward with PII redacted |
 *
 * Dropping DEBUG/INFO in release builds prevents accidental data leaks via verbose
 * repository or ViewModel logs. WARNING/ERROR reach the crash-reporting delegate
 * (e.g. CrashlyticsTree) with all known PII patterns replaced by `[REDACTED]` tokens.
 *
 * ## Redacted patterns
 * - Email addresses (`user@example.com` → `[EMAIL_REDACTED]`)
 * - Bearer tokens (`Authorization: Bearer abc123` → `Authorization: Bearer [TOKEN_REDACTED]`)
 * - JWT strings (`eyJhbGci...` → `[JWT_REDACTED]`)
 * - Key=value PII (`password=secret` → `password=[REDACTED]`)
 *
 * ## Usage
 * ```kotlin
 * val base = CrashlyticsTree()
 * AppLogger.plant(PiiRedactingTree(delegate = base, isDebug = buildConfig.isDebug))
 * ```
 */
class PiiRedactingTree(
    private val delegate: LogTree,
    private val isDebug: Boolean
) : LogTree {
    override fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable?
    ): Boolean {
        // In debug builds emit everything unaltered for maximum debuggability.
        if (isDebug) return delegate.log(level, tag, message, throwable)

        // In release: silence verbose logs entirely to reduce attack surface.
        if (level == AppLogLevel.DEBUG || level == AppLogLevel.INFO) return false

        // WARNING and ERROR: sanitize then forward.
        return delegate.log(level, tag, redactPii(message), throwable?.redacted())
    }

    /**
     * Exception messages carry the same data as log messages, so they are redacted too.
     *
     * Redacts the messages (this one and every cause) but keeps the original stack frames.
     *
     * This used to wrap the whole redacted `stackTraceToString()` in a new RuntimeException
     * created here, so every redacted non-fatal carried this function's stack: Crashlytics,
     * which groups by stack frames, folded every such error into one issue. Frames are class
     * and method names, not user data, so they are copied as they are.
     */
    private fun Throwable.redacted(depth: Int = 0): Throwable {
        val original = message
        val clean = original?.let(::redactPii)
        val redactedCause = cause?.takeIf { depth < MAX_CAUSE_DEPTH }?.redacted(depth + 1)
        if (clean == original && redactedCause === cause) return this
        return RedactedException("${this::class.simpleName}: $clean", redactedCause)
            .also { copyStackTrace(from = this, to = it) }
    }

    private class RedactedException(
        redactedMessage: String,
        cause: Throwable?
    ) : RuntimeException(redactedMessage, cause)

    companion object {
        private const val MAX_CAUSE_DEPTH = 8

        // ── Regex patterns (compiled once, shared across all calls) ───────────

        // JWT: starts with eyJ (base64-encoded `{"`)
        private val JWT_REGEX =
            Regex("eyJ[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]*")

        // Authorization Bearer tokens
        private val BEARER_REGEX =
            Regex("(?i)(bearer\\s+)[A-Za-z0-9\\-._~+/]+=*")

        // Email addresses
        private val EMAIL_REGEX =
            Regex("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}")

        // Key=value / key:value PII fields (case-insensitive)
        private val KV_PII_REGEX = Regex(
            "(?i)(password|passwd|pwd|token|secret|api[_\\-]?key|access[_\\-]?key|" +
                "auth[_\\-]?key|authorization|refresh[_\\-]?token|id[_\\-]?token|" +
                "credit[_\\-]?card|cvv|ssn|national[_\\-]?id|phone|phoneNumber|" +
                "address|dob|dateOfBirth)(\\s*[=:]\\s*)\\S+"
        )

        /**
         * Returns [message] with all known PII patterns replaced by safe tokens.
         * Exposed as a companion function so it can be unit-tested independently.
         */
        fun redactPii(message: String): String =
            message
                .replace(JWT_REGEX, "[JWT_REDACTED]")
                .replace(BEARER_REGEX) { mr -> "${mr.groupValues[1]}[TOKEN_REDACTED]" }
                .replace(EMAIL_REGEX, "[EMAIL_REDACTED]")
                .replace(KV_PII_REGEX) { mr -> "${mr.groupValues[1]}${mr.groupValues[2]}[REDACTED]" }
    }
}

/**
 * Example tree that filters logs by minimum level.
 *
 * Useful for controlling verbosity at runtime.
 */
class FilteredTree(
    private val minLevel: AppLogLevel,
    private val delegate: LogTree
) : LogTree {
    override fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable?
    ): Boolean {
        if (level.ordinal < minLevel.ordinal) return false
        return delegate.log(level, tag, message, throwable)
    }
}

/**
 * Example tree that only logs specific tags.
 *
 * Useful for debugging specific components.
 */
class TagFilterTree(
    private val allowedTags: Set<String>,
    private val delegate: LogTree
) : LogTree {
    override fun log(
        level: AppLogLevel,
        tag: String,
        message: String,
        throwable: Throwable?
    ): Boolean {
        if (tag !in allowedTags) return false
        return delegate.log(level, tag, message, throwable)
    }
}

/** Copies the stack frames of [from] onto [to] where the platform allows it (JVM); no-op elsewhere. */
internal expect fun copyStackTrace(
    from: Throwable,
    to: Throwable
)

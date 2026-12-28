package com.kmp.base.core.common.error

/*
 * Standardized error classification for analytics, Crashlytics, and Sentry.
 *
 * Provides a structured way to categorize errors so that monitoring dashboards
 * can automatically group, filter, and alert on specific error patterns without
 * relying on free-text message matching.
 *
 * Usage:
 * ```kotlin
 * val categorized = CategorizedError(
 *     category = ErrorCategory.NETWORK,
 *     severity = ErrorSeverity.RECOVERABLE,
 *     code = ErrorCodes.NETWORK_TIMEOUT,
 *     message = "Connection timed out after 30s",
 * )
 * crashlytics.setCustomKey("error_code", categorized.code)
 * ```
 */

/** High-level domain that produced the error. */
enum class ErrorCategory {
    /** Network/HTTP layer: timeouts, DNS, connection refused, SSL errors. */
    NETWORK,

    /** Authentication/Authorization: expired tokens, invalid credentials, 401/403. */
    AUTH,

    /** Local storage: database corruption, disk full, encryption key errors. */
    STORAGE,

    /** Business logic: validation failures, insufficient balance, domain rules. */
    BUSINESS,

    /** System/Platform: OS permission denied, out of memory, fatal runtime errors. */
    SYSTEM,
}

/** Impact severity — determines alerting threshold and user-facing behavior. */
enum class ErrorSeverity {
    /** Recoverable: retry possible, user can try again (e.g. network timeout). */
    RECOVERABLE,

    /** Degraded: feature partially broken, app still functional (e.g. cache miss). */
    DEGRADED,

    /** Fatal: unrecoverable, requires app restart or user intervention. */
    FATAL,
}

/**
 * A structured error with machine-readable code, category, and severity.
 *
 * Designed to be sent to analytics/crash reporting services for automated
 * grouping. The [code] field uses SCREAMING_SNAKE_CASE to match industry
 * conventions (e.g. Stripe error codes, Google API error codes).
 */
data class CategorizedError(
    val category: ErrorCategory,
    val severity: ErrorSeverity,
    val code: String,
    val message: String? = null,
    val originalError: Throwable? = null,
) {
    /** Is this error worth alerting the on-call team? */
    val isAlertWorthy: Boolean get() = severity == ErrorSeverity.FATAL

    /** Properties map for analytics services (Crashlytics custom keys, Sentry tags). */
    fun toAnalyticsMap(): Map<String, String> =
        buildMap {
            put("error_category", category.name)
            put("error_severity", severity.name)
            put("error_code", code)
            message?.let { put("error_message", it) }
        }
}

/**
 * Pre-defined error codes for common scenarios.
 *
 * Using constants instead of free-text strings ensures consistency across
 * the codebase and makes dashboard queries deterministic.
 */
object ErrorCodes {
    // ── Network ──────────────────────────────────────────────────────────────
    const val NETWORK_TIMEOUT = "NETWORK_TIMEOUT"
    const val NETWORK_CONNECTION_REFUSED = "NETWORK_CONNECTION_REFUSED"
    const val NETWORK_DNS_FAILURE = "NETWORK_DNS_FAILURE"
    const val NETWORK_SSL_PINNING_FAILURE = "NETWORK_SSL_PINNING_FAILURE"
    const val NETWORK_SERVER_ERROR = "NETWORK_SERVER_ERROR"
    const val NETWORK_CIRCUIT_OPEN = "NETWORK_CIRCUIT_OPEN"
    const val NETWORK_RATE_LIMITED = "NETWORK_RATE_LIMITED"

    // ── Auth ─────────────────────────────────────────────────────────────────
    const val AUTH_TOKEN_EXPIRED = "AUTH_TOKEN_EXPIRED"
    const val AUTH_INVALID_CREDENTIALS = "AUTH_INVALID_CREDENTIALS"
    const val AUTH_SESSION_REVOKED = "AUTH_SESSION_REVOKED"
    const val AUTH_BIOMETRIC_FAILED = "AUTH_BIOMETRIC_FAILED"
    const val AUTH_BIOMETRIC_LOCKED_OUT = "AUTH_BIOMETRIC_LOCKED_OUT"

    // ── Storage ──────────────────────────────────────────────────────────────
    const val STORAGE_DB_CORRUPTED = "STORAGE_DB_CORRUPTED"
    const val STORAGE_DISK_FULL = "STORAGE_DISK_FULL"
    const val STORAGE_ENCRYPTION_KEY_LOST = "STORAGE_ENCRYPTION_KEY_LOST"
    const val STORAGE_OUTBOX_FULL = "STORAGE_OUTBOX_FULL"

    // ── Business ─────────────────────────────────────────────────────────────
    const val BUSINESS_VALIDATION_FAILED = "BUSINESS_VALIDATION_FAILED"
    const val BUSINESS_INSUFFICIENT_BALANCE = "BUSINESS_INSUFFICIENT_BALANCE"
    const val BUSINESS_FEATURE_DISABLED = "BUSINESS_FEATURE_DISABLED"

    // ── System ───────────────────────────────────────────────────────────────
    const val SYSTEM_PERMISSION_DENIED = "SYSTEM_PERMISSION_DENIED"
    const val SYSTEM_OUT_OF_MEMORY = "SYSTEM_OUT_OF_MEMORY"
    const val SYSTEM_JAILBROKEN = "SYSTEM_JAILBROKEN"
    const val SYSTEM_INTEGRITY_CHECK_FAILED = "SYSTEM_INTEGRITY_CHECK_FAILED"
}

package com.kmp.base.core.network

import io.ktor.client.plugins.logging.Logger
import com.kmp.base.core.logger.AppLogger

/**
 * High-performance logger that sanitizes sensitive data before logging.
 *
 * **Performance Optimizations:**
 * - **Single-Pass Regex**: Combines all sensitive keys into one regex pattern
 *   (password|token|cvv|...) to scan message only once instead of 45 times.
 *   This reduces complexity from O(N*M) to O(N).
 * - **Quick Pre-Check**: Uses fast string.contains() before expensive regex operations
 * - **Size Limit**: Skips sanitization for logs > 100KB to prevent CPU spikes
 *
 * **Supported Formats:**
 * - JSON quoted: `"password": "secret123"`
 * - JSON unquoted: `"otp": 123456`
 * - Form URL-encoded: `password=secret&grant_type=password`
 * - HTTP headers: `Authorization: Bearer xxx`
 *
 * **Usage:**
 * ```kotlin
 * // Default configuration
 * install(Logging) {
 *     level = LogLevel.ALL
 *     logger = SanitizedLogger()
 * }
 *
 * // With custom sensitive keys
 * install(Logging) {
 *     level = LogLevel.ALL
 *     logger = SanitizedLogger(
 *         additionalSensitiveKeys = setOf("customField", "internalId")
 *     )
 * }
 * ```
 *
 * @param additionalSensitiveKeys Custom field names to redact in addition to defaults
 * @param maxLogSize Maximum log size before skipping sanitization (default: 100KB)
 */
class SanitizedLogger(
    additionalSensitiveKeys: Set<String> = emptySet(),
    private val maxLogSize: Int = MAX_LOG_SIZE
) : Logger {
    companion object {
        private const val MAX_LOG_SIZE = 100_000 // 100KB
        private const val REDACTED = "[REDACTED]"

        /**
         * Sensitive HTTP header names to redact.
         */
        private val sensitiveHeaderKeys = setOf(
            "Authorization",
            "Cookie",
            "Set-Cookie",
            "X-Auth-Token",
            "X-API-Key",
            "RefreshToken",
            // Proxy-Authorization is already covered by the "Authorization" pattern; the device id
            // is a stable per-device identifier, i.e. personal data.
            "X-Device-ID"
        )

        /**
         * Default sensitive field names that are always redacted.
         *
         * Performance: These keys are compiled into a single regex pattern
         * (password|token|cvv|...) for optimal performance.
         */
        private val defaultSensitiveKeys = setOf(
            // Authentication & Authorization
            "password",
            "accessToken",
            "refreshToken",
            "apiKey",
            "secret",
            "token",
            "authorization",
            "sessionToken",
            "bearer",
            "privateKey",
            "privateKeyHex",
            "clientSecret",
            "seedPhrase",
            // Security & Verification
            "pin",
            "mpin",
            "pinCode",
            "otp",
            "otpCode",
            "smsCode",
            "verificationCode",
            "twoFactorCode",
            "securityCode",
            // Payment Information
            "creditCard",
            "cardNumber",
            "cvv",
            "cvc",
            "expiryDate",
            "cardHolder",
            "iban",
            "accountNumber",
            "walletAddress",
            // Personal Identifiable Information (PII)
            "ssn",
            "socialSecurityNumber",
            "passport",
            "drivingLicense",
            "nationalId",
            // Optional PII (uncomment if needed)
            "email",
            "phoneNumber",
            "phone",
            "dateOfBirth",
            "address"
        )
    }

    // Combined list of all sensitive keys
    private val sensitiveKeys = defaultSensitiveKeys + additionalSensitiveKeys

    // FIX: containsSensitiveData() was calling it.lowercase() on every key for every log
    // message — O(N*M) allocations at runtime. Precompute once at construction time.
    private val lowerSensitiveKeys: Set<String> = sensitiveKeys.mapTo(HashSet()) { it.lowercase() }
    private val lowerSensitiveHeaderKeys: Set<String> = sensitiveHeaderKeys.mapTo(HashSet()) { it.lowercase() }

    /**
     * PERFORMANCE OPTIMIZATION: Pre-compiled regex patterns.
     *
     * Instead of looping 45 times with individual regex replacements,
     * we combine all keys into single patterns: (password|token|cvv|...)
     *
     * This reduces sanitization from O(N*M) to O(N) where:
     * - N = message length
     * - M = number of sensitive keys (45+)
     */

    // Combined pattern for all sensitive keys (escaped for regex safety)
    private val keysPattern by lazy {
        sensitiveKeys.joinToString("|") { Regex.escape(it) }
    }

    // Regex #1: any JSON member — the key is checked by [isSensitiveKey] rather than by the regex.
    //
    // Matching only exact key names let real-world spellings through verbatim: access_token,
    // refresh_token, id_token, newPassword, client_secret, totpSecret...
    // Group 1: key. Group 2: quoted value. Group 3: unquoted value (number, boolean, null).
    private val jsonMemberRegex =
        Regex("\"([^\"\\\\]{1,64})\"\\s*:\\s*(?:\"((?:[^\"\\\\]|\\\\.)*)\"|([^,}\\]\\s\"]+))")

    // Sensitive keys in normalised form (lowercase, no separators), see [isSensitiveKey].
    private val normalisedSensitiveKeys: Set<String> = sensitiveKeys.mapTo(HashSet()) { normaliseKey(it) }

    private fun normaliseKey(key: String) = key.lowercase().filter { it != '_' && it != '-' && it != '.' }

    /**
     * A key is sensitive when, normalised, it equals or ends with a sensitive word: so
     * `access_token`, `newPassword` and `client_secret` are caught, while `tokenType` and
     * `shipping` (which merely contain one) are not.
     */
    private fun isSensitiveKey(key: String): Boolean {
        val normalised = normaliseKey(key)
        return normalisedSensitiveKeys.any { normalised == it || normalised.endsWith(it) }
    }

    // Regex #3: Form URL-Encoded / Query Params
    // Matches: password=secret&grant_type=password
    // Group 1: Key name
    // Group 2: Value
    private val urlEncodedRegex by lazy {
        val pattern = "($keysPattern)=([^&\\n]+)"
        Regex(pattern, RegexOption.IGNORE_CASE)
    }

    // Regex #4: HTTP Headers
    // Matches: Authorization: Bearer xxx, Cookie: session=xxx
    // Group 1: Header name
    // Group 2: Header value
    private val headerRegex by lazy {
        val headerKeys = sensitiveHeaderKeys.joinToString("|") { Regex.escape(it) }
        Regex("($headerKeys):\\s*([^\\n]+)", RegexOption.IGNORE_CASE)
    }

    // Regex #5: Multipart form field values for sensitive keys.
    //
    // Multipart body format:
    //   Content-Disposition: form-data; name="password"
    //
    //   actualValue
    //   ------boundary
    //
    // We match the Content-Disposition line whose name= is a sensitive key,
    // then skip any additional part headers and the blank separator line,
    // and capture the field value on the next non-boundary line.
    //
    // Group 1: Content-Disposition line (preserved)
    // Group 2: Intermediate lines + blank separator (preserved)
    // Group 3: Field value (REDACTED)
    private val multipartSensitiveFieldRegex by lazy {
        val pattern = "(Content-Disposition:[^\\n]*\\bname=\"(?:$keysPattern)\"[^\\n]*)" +
            "((?:\\r?\\n(?!-)[^\\n]*)*\\r?\\n\\r?\\n)" +
            "([^\\r\\n-][^\\r\\n]*)"
        Regex(pattern, setOf(RegexOption.IGNORE_CASE))
    }

    // Regex #6: Binary multipart part bodies.
    //
    // When a multipart part has a binary Content-Type (image/*, audio/*, video/*,
    // application/octet-stream, application/pdf), its body is opaque bytes that
    // (a) look like garbage in logs, (b) may contain EXIF/metadata with PII, and
    // (c) waste CPU on regex scans. Replace the raw content with a placeholder.
    //
    // Group 1: Content-Type header line + blank separator (preserved)
    // Group 2: Raw body content (replaced with placeholder)
    private val multipartBinaryBodyRegex by lazy {
        Regex(
            "(Content-Type:\\s*(?:image|audio|video|application/octet-stream|application/pdf)[^\\r\\n]*\\r?\\n\\r?\\n)" +
                "([^\\r\\n-]{4,})",
            setOf(RegexOption.IGNORE_CASE)
        )
    }

    override fun log(message: String) {
        val sanitized = sanitizeMessage(message)
        AppLogger.d(tag = "NetworkClient", message = sanitized)
    }

    /**
     * Sanitizes a log message by redacting sensitive data.
     *
     * **Performance Strategy:**
     * 1. Check size limit (skip if too large)
     * 2. Quick pre-check with string.contains() (O(N), very fast)
     * 3. If sensitive data detected, apply regex replacements (single pass per format)
     *
     * Internal visibility for testing.
     *
     * @param message Original log message
     * @return Sanitized message with sensitive data replaced by [REDACTED]
     */
    internal fun sanitizeMessage(message: String): String {
        // Step 1: Check size limit (performance optimization)
        if (message.length > maxLogSize) {
            // The kept head must be sanitised too: it used to be emitted verbatim, and the start
            // of a request is exactly where credentials sit.
            return "[LOG TOO LARGE - ${message.length} chars - Truncated]\n" +
                sanitizeMessage(message.take(minOf(1000, maxLogSize))) + "\n...[TRUNCATED]"
        }

        // Step 2: Quick pre-check (performance optimization)
        // If message doesn't contain any sensitive keywords, skip regex entirely
        if (!containsSensitiveData(message)) {
            return message
        }

        var result = message

        // Step 3: Apply regex replacements
        // Order matters: Headers → JSON → URL-encoded

        // 3.1 Sanitize HTTP Headers
        result = headerRegex.replace(result) { matchResult ->
            "${matchResult.groupValues[1]}: $REDACTED"
        }

        // 3.2 Sanitize JSON members whose key is sensitive (quoted and unquoted values)
        result = redactNestedSensitiveValues(result)

        result = jsonMemberRegex.replace(result) { matchResult ->
            val key = matchResult.groupValues[1]
            when {
                !isSensitiveKey(key) -> matchResult.value
                matchResult.groups[2] != null -> "\"$key\": \"$REDACTED\""
                else -> "\"$key\": $REDACTED"
            }
        }

        // 3.4 Sanitize URL-Encoded / Form Data
        result = urlEncodedRegex.replace(result) { matchResult ->
            "${matchResult.groupValues[1]}=$REDACTED"
        }

        // 3.5 Sanitize multipart form field values for sensitive keys.
        // Must run BEFORE binary redaction so the binary regex doesn't eat the
        // Content-Disposition header that 3.5 needs to identify the field name.
        result = multipartSensitiveFieldRegex.replace(result) { matchResult ->
            "${matchResult.groupValues[1]}${matchResult.groupValues[2]}$REDACTED"
        }

        // 3.6 Replace binary multipart content (images, files, audio, etc.) with a
        // human-readable placeholder. Raw bytes are useless in logs and may contain
        // PII-bearing metadata (EXIF GPS coordinates, author fields, etc.).
        result = multipartBinaryBodyRegex.replace(result) { matchResult ->
            val size = matchResult.groupValues[2].length
            "${matchResult.groupValues[1]}[BINARY CONTENT - $size chars redacted]"
        }

        return result
    }

    /**
     * Quick pre-check if message contains potential sensitive data.
     *
     * Uses fast string.contains() instead of regex for initial screening.
     * This is much faster than running regex replace operations.
     *
     * **Performance:**
     * - string.contains() is O(N) with simple string matching
     * - Regex.replace() is O(N) but with higher constant factor
     * - Loop through ~50 keys with contains() is faster than
     *   running 4 regex replacements if data is not sensitive
     *
     * @return true if message likely contains sensitive data
     */
    private val nestedValueStartRegex = Regex("\"([^\"\\\\]{1,64})\"\\s*:\\s*([\\[{])")

    /**
     * Replaces the whole object or array held by a sensitive key, e.g. `"card": {"number": ...}`.
     * [jsonMemberRegex] only matches scalar values, so such a value used to be logged intact.
     */
    @Suppress("LoopWithTooManyJumpStatements")
    private fun redactNestedSensitiveValues(message: String): String {
        val out = StringBuilder()
        var cursor = 0
        while (true) {
            val match = nestedValueStartRegex.find(message, cursor) ?: break
            val key = match.groupValues[1]
            val open = match.groups[2]!!.range.first
            if (!isSensitiveKey(key)) {
                out.append(message, cursor, open + 1)
                cursor = open + 1
                continue
            }
            val close = matchingBracket(message, open)
            out.append(message, cursor, match.range.first)
            out.append("\"$key\": \"$REDACTED\"")
            // Unbalanced (truncated log line): drop the rest rather than leak it.
            cursor = if (close < 0) message.length else close + 1
        }
        out.append(message, cursor, message.length)
        return out.toString()
    }

    /** Index of the bracket closing the one at [open], skipping string contents; -1 if none. */
    private fun matchingBracket(
        text: String,
        open: Int
    ): Int {
        var depth = 0
        var inString = false
        var i = open
        while (i < text.length) {
            val c = text[i]
            when {
                inString && c == '\\' -> i++
                c == '"' -> inString = !inString
                !inString && (c == '{' || c == '[') -> depth++
                !inString && (c == '}' || c == ']') -> if (--depth == 0) return i
            }
            i++
        }
        return -1
    }

    private fun containsSensitiveData(message: String): Boolean {
        val lowerMessage = message.lowercase()

        // Check headers first (most common case in HTTP logs).
        // Uses precomputed lowercase sets — no allocation per call.
        if (lowerSensitiveHeaderKeys.any { lowerMessage.contains(it) }) {
            return true
        }

        // Multipart bodies always need sanitization: they may contain sensitive
        // form fields or binary content with embedded PII metadata.
        if (lowerMessage.contains("content-disposition: form-data")) {
            return true
        }

        return lowerSensitiveKeys.any { lowerMessage.contains(it) }
    }
}

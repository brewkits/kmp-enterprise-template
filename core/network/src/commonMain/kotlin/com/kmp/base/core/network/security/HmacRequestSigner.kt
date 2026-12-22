package com.kmp.base.core.network.security

import com.kmp.base.core.logger.AppLogger
import io.ktor.utils.io.core.toByteArray
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.HMAC
import dev.whyoleg.cryptography.algorithms.SHA256
import kotlin.time.Clock
import kotlin.concurrent.Volatile
import kotlin.experimental.ExperimentalNativeApi

/**
 * HMAC-SHA256 request signer for API request integrity and anti-replay protection.
 *
 * Each outgoing HTTP request is signed with a keyed hash to prevent:
 * - **Replay attacks**: timestamp + nonce make each signature unique.
 * - **Tampering**: the method, path, every query value and the body are covered.
 *
 * The full contract, with a worked test vector, is `doc/backend/REQUEST_SIGNING.md`; a backend
 * must reproduce [canonicalRequest] byte for byte.
 *
 * ## Headers added to every request
 * - `X-Signature-Version`: `2`
 * - `X-Timestamp`: milliseconds since epoch (adjusted by server clock offset)
 * - `X-Nonce`: 32 lowercase hex chars (16 random bytes)
 * - `X-Device-ID`: SHA-256 hash of the device's identifier
 * - `X-Signature`: lowercase hex HMAC-SHA256(apiKey, canonicalRequest)
 *
 * ## Canonical request (v2): lines joined by `\n`, no trailing newline
 * ```
 * KMP-HMAC-SHA256-V2
 * <METHOD, upper case>
 * <path, percent-encoded as sent>
 * <canonical query>
 * <X-Timestamp>
 * <X-Nonce>
 * <X-Device-ID>
 * <hex SHA-256 of the body bytes, or UNSIGNED-PAYLOAD>
 * ```
 * Version 1 concatenated the fields with no separator (so their boundaries could shift),
 * left out the method, kept only the first value of a repeated query parameter, and mixed the
 * device id into the key. Each of those let a different request produce the same signature.
 *
 * ## Clock synchronization
 * On every HTTP response, the `Date` header is parsed and the offset between server time
 * and local time is stored. Subsequent requests use this offset to correct timestamp drift.
 *
 * Usage:
 * ```kotlin
 * install(HmacPlugin) {
 *     apiKey = environment.xApiKey
 *     deviceIdProvider = { deviceIdentityService.getHashedId() }
 * }
 * ```
 */
class HmacRequestSigner(
    private val apiKey: String,
    private val deviceIdProvider: suspend () -> String,
    private val clock: Clock = Clock.System,
) {
    /**
     * Server time offset.
     * Updated from HTTP `Date` response headers to compensate for client clock drift.
     */
    @Volatile
    private var serverOffsetMs: Long = 0L

    /** Convenience overload for callers that have a decoded single-valued query and a text body. */
    suspend fun sign(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        body: String = "",
        method: String = "GET",
    ): Map<String, String> =
        sign(
            method = method,
            encodedPath = path,
            query = queryParams.map { (k, v) -> k to v },
            bodyBytes = body.encodeToByteArray()
        )

    /**
     * Signs a request and returns the headers to attach.
     *
     * @param encodedPath path exactly as it goes on the wire (percent-encoding included)
     * @param query decoded query parameters, every value of a repeated key included
     * @param bodyBytes the exact body bytes sent, or `null` when they are not available to sign
     */
    suspend fun sign(
        method: String,
        encodedPath: String,
        query: List<Pair<String, String>>,
        bodyBytes: ByteArray?,
    ): Map<String, String> {
        val deviceId = deviceIdProvider()
        val timestamp = (clock.now().toEpochMilliseconds() + serverOffsetMs).toString()
        val nonce = generateNonce()

        val canonical = canonicalRequest(method, encodedPath, query, timestamp, nonce, deviceId, bodyBytes)
        val signature = hmacSha256Hex(apiKey.encodeToByteArray(), canonical.encodeToByteArray())

        return mapOf(
            SIGNATURE_VERSION_HEADER to SIGNATURE_VERSION,
            "X-Timestamp" to timestamp,
            "X-Signature" to signature,
            "X-Device-ID" to deviceId,
            "X-Nonce" to nonce,
        )
    }

    /**
     * Updates the server clock offset from a response's `Date` header value.
     * Call this from the response interceptor to keep timestamps synchronized.
     *
     * @param serverDateMs server time in epoch milliseconds, parsed from HTTP `Date` header
     */
    fun syncClockOffset(serverDateMs: Long) {
        val localNow = clock.now().toEpochMilliseconds()
        val newOffset = serverDateMs - localNow
        // Only update if the drift is significant (>500ms) to avoid jitter
        if (kotlin.math.abs(newOffset - serverOffsetMs) > 500) {
            AppLogger.d("HmacSigner", "Clock offset updated: ${serverOffsetMs}ms → ${newOffset}ms")
            serverOffsetMs = newOffset
        }
    }

    /** Current server offset in milliseconds (exposed for testing). */
    fun currentOffsetMs(): Long = serverOffsetMs

    // ── Internal helpers ──────────────────────────────────────────────────────

    /**
     * Canonical query: every (key, value) pair RFC 3986-encoded, sorted by encoded key and then
     * encoded value, joined as `k=v` with `&`. Repeated keys keep all their values.
     */
    internal fun buildCanonicalQuery(params: List<Pair<String, String>>): String = canonicalQuery(params)

    companion object {
        private const val HEX_CHARS = "0123456789abcdef"
        private const val UPPER_HEX = "0123456789ABCDEF"

        const val SIGNATURE_VERSION_HEADER = "X-Signature-Version"
        const val SIGNATURE_VERSION = "2"
        internal const val ALGORITHM_LINE = "KMP-HMAC-SHA256-V2"

        /** Body line for a request whose bytes cannot be signed (multipart, streams). */
        const val UNSIGNED_PAYLOAD = "UNSIGNED-PAYLOAD"

        /** The exact string that is HMAC'd. Public to the module so tests can pin it. */
        @Suppress("LongParameterList")
        internal fun canonicalRequest(
            method: String,
            encodedPath: String,
            query: List<Pair<String, String>>,
            timestamp: String,
            nonce: String,
            deviceId: String,
            bodyBytes: ByteArray?,
        ): String =
            listOf(
                ALGORITHM_LINE,
                method.uppercase(),
                encodedPath.ifEmpty { "/" },
                canonicalQuery(query),
                timestamp,
                nonce,
                deviceId,
                bodyBytes?.let(::sha256Hex) ?: UNSIGNED_PAYLOAD,
            ).joinToString("\n")

        private fun canonicalQuery(params: List<Pair<String, String>>): String =
            params
                .map { (k, v) -> rfc3986(k) to rfc3986(v) }
                .sortedWith(compareBy<Pair<String, String>> { it.first }.thenBy { it.second })
                .joinToString("&") { (k, v) -> "$k=$v" }

        private const val UNRESERVED_SYMBOLS = "-_.~"

        private fun Char.isUnreserved(): Boolean {
            val alphanumeric = this in 'A'..'Z' || this in 'a'..'z' || this in '0'..'9'
            return alphanumeric || this in UNRESERVED_SYMBOLS
        }

        /** Percent-encodes UTF-8 bytes, leaving only RFC 3986 unreserved characters. */
        internal fun rfc3986(value: String): String =
            buildString {
                value.encodeToByteArray().forEach { byte ->
                    val c = byte.toInt() and 0xFF
                    val ch = c.toChar()
                    if (ch.isUnreserved()) {
                        append(ch)
                    } else {
                        append('%').append(UPPER_HEX[c shr 4]).append(UPPER_HEX[c and 0x0F])
                    }
                }
            }

        /**
         * Generates a UUID v4 nonce (16 random bytes → 32 hex chars).
         * Simpler than a full UUID library; sufficient for replay protection.
         */
        private fun generateNonce(): String {
            val bytes = ByteArray(16)
            // Use platform-specific secure random
            fillSecureRandom(bytes)
            return bytes.joinToString("") { byte ->
                val v = byte.toInt() and 0xFF
                "${HEX_CHARS[v shr 4]}${HEX_CHARS[v and 0x0F]}"
            }
        }

        private fun ByteArray.toHex(): String =
            joinToString("") { byte ->
                val v = byte.toInt() and 0xFF
                "${HEX_CHARS[v shr 4]}${HEX_CHARS[v and 0x0F]}"
            }

        /**
         * HMAC-SHA256 (RFC 2104) as lowercase hex, from the platform provider (JCA on Android,
         * CommonCrypto on iOS) instead of the hand-written SHA-256 this used to carry. Same
         * output for the same input, so signatures the backend already verifies are unchanged.
         */
        internal fun hmacSha256Hex(
            key: ByteArray,
            message: ByteArray
        ): String =
            CryptographyProvider.Default
                .get(HMAC)
                .keyDecoder(SHA256)
                .decodeFromByteArrayBlocking(HMAC.Key.Format.RAW, key)
                .signatureGenerator()
                .generateSignatureBlocking(message)
                .toHex()

        internal fun sha256Hex(data: ByteArray): String = sha256(data).toHex()

        /** SHA-256 digest from the platform provider. */
        internal fun sha256(input: ByteArray): ByteArray =
            CryptographyProvider.Default
                .get(SHA256)
                .hasher()
                .hashBlocking(input)
    }
}

/**
 * Platform-specific secure random fill.
 * Implemented in androidMain/iosMain via expect/actual.
 */
expect fun fillSecureRandom(bytes: ByteArray)

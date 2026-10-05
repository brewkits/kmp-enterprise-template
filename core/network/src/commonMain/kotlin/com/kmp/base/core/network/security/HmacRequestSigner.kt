package com.kmp.base.core.network.security

import com.kmp.base.core.logger.AppLogger
import io.ktor.utils.io.core.toByteArray
import kotlin.time.Clock
import kotlin.concurrent.Volatile
import kotlin.experimental.ExperimentalNativeApi

/**
 * HMAC-SHA256 request signer for API request integrity and anti-replay protection.
 *
 * Ported from `flutter_base`'s `HmacInterceptor`. Each outgoing HTTP request is signed
 * with a keyed-hash to prevent:
 * - **Replay attacks**: timestamp + nonce make each signature unique.
 * - **Parameter tampering**: sorted query params and body hash are included in the signature.
 * - **Man-in-the-Middle forgery**: without the shared secret, an attacker cannot forge a valid signature.
 *
 * ## Headers added to every request:
 * - `X-Timestamp`: milliseconds since epoch (adjusted by server clock offset)
 * - `X-Signature`: HMAC-SHA256 hex digest
 * - `X-Device-ID`: SHA-256 hash of the device's unique identifier
 * - `X-Nonce`: UUID v4 to prevent replay even with identical timestamps
 *
 * ## Signature computation:
 * ```
 * message = path + timestamp + nonce + sortedQueryString + bodyHash
 * key     = apiKey + deviceId
 * signature = HMAC-SHA256(key, message)
 * ```
 *
 * ## Clock synchronization:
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
     * Server time offset — shared across all signer instances.
     * Updated from HTTP `Date` response headers to compensate for client clock drift.
     */
    @Volatile
    private var serverOffsetMs: Long = 0L

    /**
     * Signs a request and returns the headers to attach.
     *
     * @param path URL path (e.g. "/v1/users/me")
     * @param queryParams sorted query parameters (key=value pairs)
     * @param body raw request body string (empty string for GET)
     * @return map of headers: X-Timestamp, X-Signature, X-Device-ID, X-Nonce
     */
    suspend fun sign(
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        body: String = "",
    ): Map<String, String> = sign(path, queryParams, body.encodeToByteArray())

    /** Signs the exact bytes that go on the wire (see HmacPlugin). */
    suspend fun sign(
        path: String,
        queryParams: Map<String, String>,
        bodyBytes: ByteArray,
    ): Map<String, String> {
        val deviceId = deviceIdProvider()
        val timestamp = (clock.now().toEpochMilliseconds() + serverOffsetMs).toString()
        val nonce = generateNonce()

        val sortedQuery = buildCanonicalQuery(queryParams)
        val bodyHash = if (bodyBytes.isNotEmpty()) sha256Hex(bodyBytes) else ""
        val message = "$path$timestamp$nonce$sortedQuery$bodyHash"

        val secret = "$apiKey$deviceId"
        val signature = hmacSha256Hex(secret.encodeToByteArray(), message.encodeToByteArray())

        return mapOf(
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
     * Builds a canonical query string from sorted parameters.
     * Sorting ensures deterministic signatures regardless of parameter insertion order.
     */
    internal fun buildCanonicalQuery(params: Map<String, String>): String {
        if (params.isEmpty()) return ""
        return params.entries
            .sortedBy { it.key }
            .joinToString("&") { "${it.key}=${it.value}" }
    }

    companion object {
        private const val HEX_CHARS = "0123456789abcdef"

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

        /**
         * HMAC-SHA256 using pure Kotlin implementation.
         * Avoids platform-specific crypto dependencies for KMP compatibility.
         */
        internal fun hmacSha256Hex(
            key: ByteArray,
            message: ByteArray
        ): String {
            val blockSize = 64
            val adjustedKey = when {
                key.size > blockSize -> sha256(key)
                key.size < blockSize -> key + ByteArray(blockSize - key.size)
                else -> key
            }

            val iKeyPad = ByteArray(blockSize) { (adjustedKey[it].toInt() xor 0x36).toByte() }
            val oKeyPad = ByteArray(blockSize) { (adjustedKey[it].toInt() xor 0x5C).toByte() }

            val innerHash = sha256(iKeyPad + message)
            val outerHash = sha256(oKeyPad + innerHash)

            return outerHash.joinToString("") { byte ->
                val v = byte.toInt() and 0xFF
                "${HEX_CHARS[v shr 4]}${HEX_CHARS[v and 0x0F]}"
            }
        }

        internal fun sha256Hex(data: ByteArray): String =
            sha256(data).joinToString("") { byte ->
                val v = byte.toInt() and 0xFF
                "${HEX_CHARS[v shr 4]}${HEX_CHARS[v and 0x0F]}"
            }

        /**
         * Pure Kotlin SHA-256 implementation.
         * Based on FIPS 180-4. Used to avoid platform-specific dependencies in commonMain.
         */
        internal fun sha256(input: ByteArray): ByteArray {
            val k = intArrayOf(
                0x428a2f98.toInt(),
                0x71374491,
                0xb5c0fbcf.toInt(),
                0xe9b5dba5.toInt(),
                0x3956c25b,
                0x59f111f1,
                0x923f82a4.toInt(),
                0xab1c5ed5.toInt(),
                0xd807aa98.toInt(),
                0x12835b01,
                0x243185be,
                0x550c7dc3,
                0x72be5d74,
                0x80deb1fe.toInt(),
                0x9bdc06a7.toInt(),
                0xc19bf174.toInt(),
                0xe49b69c1.toInt(),
                0xefbe4786.toInt(),
                0x0fc19dc6,
                0x240ca1cc,
                0x2de92c6f,
                0x4a7484aa,
                0x5cb0a9dc,
                0x76f988da,
                0x983e5152.toInt(),
                0xa831c66d.toInt(),
                0xb00327c8.toInt(),
                0xbf597fc7.toInt(),
                0xc6e00bf3.toInt(),
                0xd5a79147.toInt(),
                0x06ca6351,
                0x14292967,
                0x27b70a85,
                0x2e1b2138,
                0x4d2c6dfc,
                0x53380d13,
                0x650a7354,
                0x766a0abb,
                0x81c2c92e.toInt(),
                0x92722c85.toInt(),
                0xa2bfe8a1.toInt(),
                0xa81a664b.toInt(),
                0xc24b8b70.toInt(),
                0xc76c51a3.toInt(),
                0xd192e819.toInt(),
                0xd6990624.toInt(),
                0xf40e3585.toInt(),
                0x106aa070,
                0x19a4c116,
                0x1e376c08,
                0x2748774c,
                0x34b0bcb5,
                0x391c0cb3,
                0x4ed8aa4a,
                0x5b9cca4f,
                0x682e6ff3,
                0x748f82ee,
                0x78a5636f,
                0x84c87814.toInt(),
                0x8cc70208.toInt(),
                0x90befffa.toInt(),
                0xa4506ceb.toInt(),
                0xbef9a3f7.toInt(),
                0xc67178f2.toInt(),
            )

            var h0 = 0x6a09e667
            var h1 = 0xbb67ae85.toInt()
            var h2 = 0x3c6ef372
            var h3 = 0xa54ff53a.toInt()
            var h4 = 0x510e527f
            var h5 = 0x9b05688c.toInt()
            var h6 = 0x1f83d9ab
            var h7 = 0x5be0cd19

            val msgLen = input.size
            val bitLen = msgLen.toLong() * 8
            // padding: append 1 bit, then zeros, then 64-bit big-endian length
            val paddingLen = (56 - (msgLen + 1) % 64 + 64) % 64
            val padded = ByteArray(msgLen + 1 + paddingLen + 8)
            input.copyInto(padded)
            padded[msgLen] = 0x80.toByte()
            for (i in 0..7) {
                padded[padded.size - 1 - i] = (bitLen ushr (8 * i)).toByte()
            }

            // Process each 512-bit (64-byte) block
            for (offset in padded.indices step 64) {
                val w = IntArray(64)
                for (i in 0..15) {
                    w[i] = ((padded[offset + i * 4].toInt() and 0xFF) shl 24) or
                        ((padded[offset + i * 4 + 1].toInt() and 0xFF) shl 16) or
                        ((padded[offset + i * 4 + 2].toInt() and 0xFF) shl 8) or
                        (padded[offset + i * 4 + 3].toInt() and 0xFF)
                }
                for (i in 16..63) {
                    val s0 = w[i - 15].rotateRight(7) xor w[i - 15].rotateRight(18) xor (w[i - 15] ushr 3)
                    val s1 = w[i - 2].rotateRight(17) xor w[i - 2].rotateRight(19) xor (w[i - 2] ushr 10)
                    w[i] = w[i - 16] + s0 + w[i - 7] + s1
                }

                var a = h0
                var b = h1
                var c = h2
                var d = h3
                var e = h4
                var f = h5
                var g = h6
                var hh = h7

                for (i in 0..63) {
                    val s1 = e.rotateRight(6) xor e.rotateRight(11) xor e.rotateRight(25)
                    val ch = (e and f) xor (e.inv() and g)
                    val temp1 = hh + s1 + ch + k[i] + w[i]
                    val s0 = a.rotateRight(2) xor a.rotateRight(13) xor a.rotateRight(22)
                    val maj = (a and b) xor (a and c) xor (b and c)
                    val temp2 = s0 + maj

                    hh = g
                    g = f
                    f = e
                    e = d + temp1
                    d = c
                    c = b
                    b = a
                    a = temp1 + temp2
                }

                h0 += a
                h1 += b
                h2 += c
                h3 += d
                h4 += e
                h5 += f
                h6 += g
                h7 += hh
            }

            return intArrayOf(h0, h1, h2, h3, h4, h5, h6, h7)
                .flatMap { v ->
                    listOf(
                        (v ushr 24).toByte(),
                        (v ushr 16).toByte(),
                        (v ushr 8).toByte(),
                        v.toByte(),
                    )
                }.toByteArray()
        }

        private fun Int.rotateRight(n: Int): Int = (this ushr n) or (this shl (32 - n))
    }
}

/**
 * Platform-specific secure random fill.
 * Implemented in androidMain/iosMain via expect/actual.
 */
expect fun fillSecureRandom(bytes: ByteArray)

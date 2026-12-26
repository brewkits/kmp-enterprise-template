package com.kmp.base.core.network.showcase

import com.kmp.base.core.network.security.HmacRequestSigner
import io.ktor.client.request.HttpRequestData
import io.ktor.http.content.OutgoingContent
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlin.time.Clock

/**
 * What the demo server does with every signed request, as a real backend should: rebuild the
 * canonical request from what arrived, recompute the HMAC with the shared key, and refuse the
 * call when the signature differs, the timestamp is more than five minutes off, or the nonce
 * was already used (a replay).
 *
 * The demo key is public on purpose (see [Environment.DEMO]): it shows the mechanism, it does
 * not protect anything. A real key comes from the build environment, never from source.
 */
internal class DemoRequestVerifier(
    private val key: String,
    private val clock: Clock = Clock.System,
) {
    private val seenNonces = LinkedHashSet<String>()
    private val lock = Mutex()

    /** Null when the request is genuine; otherwise why it was refused. */
    suspend fun reject(
        request: HttpRequestData,
        tampered: Boolean = false,
    ): String? {
        val headers = request.headers
        val signature = headers["X-Signature"]
        val timestamp = headers["X-Timestamp"]
        val nonce = headers["X-Nonce"]
        val deviceId = headers["X-Device-ID"].orEmpty()
        val millis = timestamp?.toLongOrNull()
        return when {
            signature == null || millis == null || nonce == null -> "unsigned"
            abs(clock.now().toEpochMilliseconds() - millis) > MAX_SKEW_MS -> "timestamp_out_of_window"
            !matches(request, signature, timestamp, nonce, deviceId, tampered) -> "signature_mismatch"
            !firstUse(nonce) -> "nonce_replayed"
            else -> null
        }
    }

    @Suppress("LongParameterList")
    private fun matches(
        request: HttpRequestData,
        signature: String,
        timestamp: String,
        nonce: String,
        deviceId: String,
        tampered: Boolean,
    ): Boolean {
        val query = request.url.parameters
            .entries()
            .flatMap { (name, values) -> values.map { name to it } }
        var body = bodyBytesOf(request.body)
        // The chaos panel's man-in-the-middle: one byte of what arrives differs from what was signed.
        if (tampered) body = (body ?: ByteArray(0)) + TAMPER_BYTE
        val canonical = HmacRequestSigner.canonicalRequest(
            method = request.method.value,
            encodedPath = request.url.encodedPath,
            query = query,
            timestamp = timestamp,
            nonce = nonce,
            deviceId = deviceId,
            bodyBytes = body,
        )
        val expected = HmacRequestSigner.hmacSha256Hex(key.encodeToByteArray(), canonical.encodeToByteArray())
        return constantTimeEquals(expected, signature)
    }

    private suspend fun firstUse(nonce: String): Boolean =
        lock.withLock {
            if (!seenNonces.add(nonce)) return@withLock false
            if (seenNonces.size > MAX_NONCES) seenNonces.remove(seenNonces.first())
            true
        }

    private fun bodyBytesOf(body: OutgoingContent): ByteArray? =
        when (body) {
            is OutgoingContent.ByteArrayContent -> body.bytes()
            is OutgoingContent.NoContent -> ByteArray(0)
            else -> null
        }

    private fun constantTimeEquals(
        a: String,
        b: String,
    ): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
        return diff == 0
    }

    private companion object {
        const val MAX_SKEW_MS = 5 * 60 * 1000L
        const val MAX_NONCES = 1_000
        const val TAMPER_BYTE: Byte = 0x20
    }
}

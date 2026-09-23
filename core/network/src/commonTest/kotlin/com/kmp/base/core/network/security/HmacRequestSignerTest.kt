package com.kmp.base.core.network.security

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class HmacRequestSignerTest {
    private fun createSigner(
        apiKey: String = "test-api-key",
        deviceId: String = "hashed-device-id",
    ) = HmacRequestSigner(
        apiKey = apiKey,
        deviceIdProvider = { deviceId },
    )

    @Test
    fun `sign produces all required headers`() =
        runTest {
            // Signatures are never deterministic across calls (a random nonce is mixed
            // in each time) — this only verifies the expected header keys are present.
            val signer = createSigner()
            val headers = signer.sign(path = "/v1/users", body = "{\"name\":\"test\"}")

            assertTrue(headers.containsKey("X-Timestamp"))
            assertTrue(headers.containsKey("X-Signature"))
            assertTrue(headers.containsKey("X-Device-ID"))
            assertTrue(headers.containsKey("X-Nonce"))
            assertEquals("hashed-device-id", headers["X-Device-ID"])
        }

    @Test
    fun `sign produces different nonce each call`() =
        runTest {
            val signer = createSigner()
            val h1 = signer.sign(path = "/test")
            val h2 = signer.sign(path = "/test")

            assertNotEquals(h1["X-Nonce"], h2["X-Nonce"], "Nonces must be unique per request")
        }

    @Test
    fun `different paths produce different signatures`() =
        runTest {
            val signer = createSigner()
            val h1 = signer.sign(path = "/v1/login")
            val h2 = signer.sign(path = "/v1/logout")

            assertNotEquals(h1["X-Signature"], h2["X-Signature"])
        }

    @Test
    fun `different api keys produce different signatures`() =
        runTest {
            val s1 = createSigner(apiKey = "key-a")
            val s2 = createSigner(apiKey = "key-b")
            // Use same nonce workaround: we can't control nonce, but different keys
            // guarantee different signatures regardless of nonce.
            val h1 = s1.sign(path = "/test")
            val h2 = s2.sign(path = "/test")

            assertNotEquals(h1["X-Signature"], h2["X-Signature"])
        }

    @Test
    fun `query params are sorted for canonical signing`() {
        val signer = createSigner()
        val canonical = signer.buildCanonicalQuery(
            mapOf("z" to "3", "a" to "1", "m" to "2")
        )
        assertEquals("a=1&m=2&z=3", canonical)
    }

    @Test
    fun `empty query params produce empty string`() {
        val signer = createSigner()
        assertEquals("", signer.buildCanonicalQuery(emptyMap()))
    }

    @Test
    fun `syncClockOffset updates offset when drift is significant`() {
        val signer = createSigner()
        assertEquals(0L, signer.currentOffsetMs())

        // Simulate a server that is 5 seconds ahead
        val now = kotlin.time.Clock.System
            .now()
            .toEpochMilliseconds()
        signer.syncClockOffset(now + 5000)

        // Offset should be approximately 5000ms (within tolerance)
        val offset = signer.currentOffsetMs()
        assertTrue(offset in 4000..6000, "Expected offset ~5000ms, got $offset")
    }

    @Test
    fun `syncClockOffset ignores small drifts`() {
        val signer = createSigner()
        val now = kotlin.time.Clock.System
            .now()
            .toEpochMilliseconds()

        // Small drift (<500ms) should be ignored
        signer.syncClockOffset(now + 100)
        assertEquals(0L, signer.currentOffsetMs(), "Small drift should be ignored")
    }

    @Test
    fun `empty body produces valid signature`() =
        runTest {
            val signer = createSigner()
            val headers = signer.sign(path = "/test", body = "")

            assertTrue(headers["X-Signature"]!!.isNotEmpty())
            assertEquals(64, headers["X-Signature"]!!.length, "HMAC-SHA256 hex should be 64 chars")
        }

    @Test
    fun `signature length is always 64 hex chars`() =
        runTest {
            val signer = createSigner()
            repeat(10) {
                val headers = signer.sign(path = "/path/$it", body = "body$it")
                assertEquals(64, headers["X-Signature"]!!.length)
            }
        }

    // ── SHA-256 correctness ──────────────────────────────────────────────────

    @Test
    fun `sha256 produces correct hash for empty input`() {
        val hash = HmacRequestSigner.sha256Hex(ByteArray(0))
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            hash,
            "SHA-256 of empty input must match NIST test vector"
        )
    }

    @Test
    fun `sha256 produces correct hash for abc`() {
        val hash = HmacRequestSigner.sha256Hex("abc".encodeToByteArray())
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            hash,
            "SHA-256 of 'abc' must match NIST test vector"
        )
    }

    @Test
    fun `hmacSha256 produces correct output`() {
        // HMAC-SHA256("key", "The quick brown fox jumps over the lazy dog")
        // Known test vector
        val result = HmacRequestSigner.hmacSha256Hex(
            "key".encodeToByteArray(),
            "The quick brown fox jumps over the lazy dog".encodeToByteArray()
        )
        assertEquals(
            "f7bc83f430538424b13298e6aa6fb143ef4d59a14946175997479dbc2d1a3cd8",
            result,
        )
    }
}

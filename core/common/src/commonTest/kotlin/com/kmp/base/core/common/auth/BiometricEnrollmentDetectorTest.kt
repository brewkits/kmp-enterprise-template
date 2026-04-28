package com.kmp.base.core.common.auth

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals

/**
 * Unit tests for [BiometricEnrollmentDetector].
 *
 * All tests run against [FakeEnrollmentStore] so no Android KeyStore or iOS LocalAuthentication
 * APIs are needed — the comparison logic is fully exercised in pure Kotlin.
 */
internal class BiometricEnrollmentDetectorTest {
    // ─── Helpers ──────────────────────────────────────────────────────────────

    /** Simple in-memory [BiometricEnrollmentStore] for testing. */
    private class FakeEnrollmentStore(
        private val currentTokenValue: String? = "token_a",
        initialBaseline: String? = null
    ) : BiometricEnrollmentStore {
        var savedBaseline: String? = initialBaseline
            private set

        override fun loadBaseline(): String? = savedBaseline

        override fun saveBaseline(token: String) {
            savedBaseline = token
        }

        override fun currentToken(): String? = currentTokenValue
    }

    /** Store whose [currentToken] always throws to simulate a platform exception. */
    private class ThrowingEnrollmentStore(
        private val throwFromCurrentToken: Boolean = true,
        private val throwFromLoadBaseline: Boolean = false
    ) : BiometricEnrollmentStore {
        override fun loadBaseline(): String? = if (throwFromLoadBaseline) throw RuntimeException("load failed") else "baseline"

        override fun saveBaseline(token: String) {}

        override fun currentToken(): String? = if (throwFromCurrentToken) throw RuntimeException("platform error") else "token"
    }

    // ─── First-call / baseline establishment ─────────────────────────────────

    @Test
    internal fun `first call with no baseline stores token and returns false`() {
        val store = FakeEnrollmentStore(currentTokenValue = "token_a", initialBaseline = null)
        val detector = BiometricEnrollmentDetector(store)

        val result = detector.hasChanged()

        assertFalse(result, "First call should return false (no baseline yet)")
        assertEquals("token_a", store.savedBaseline, "Baseline should be stored after first call")
    }

    @Test
    internal fun `first call with null current token returns false and does not store baseline`() {
        val store = FakeEnrollmentStore(currentTokenValue = null, initialBaseline = null)
        val detector = BiometricEnrollmentDetector(store)

        val result = detector.hasChanged()

        assertFalse(result, "Should return false when current token is unavailable")
        assertEquals(null, store.savedBaseline, "Baseline should not be written when token is null")
    }

    // ─── No change ────────────────────────────────────────────────────────────

    @Test
    internal fun `same token as baseline returns false`() {
        val store = FakeEnrollmentStore(currentTokenValue = "token_a", initialBaseline = "token_a")
        val detector = BiometricEnrollmentDetector(store)

        assertFalse(detector.hasChanged(), "Same token should mean no change")
    }

    @Test
    internal fun `same token — calling twice both return false`() {
        val store = FakeEnrollmentStore(currentTokenValue = "token_a", initialBaseline = "token_a")
        val detector = BiometricEnrollmentDetector(store)

        assertFalse(detector.hasChanged())
        assertFalse(detector.hasChanged())
    }

    // ─── Enrollment changed ───────────────────────────────────────────────────

    @Test
    internal fun `different token from baseline returns true`() {
        val store = FakeEnrollmentStore(currentTokenValue = "token_b", initialBaseline = "token_a")
        val detector = BiometricEnrollmentDetector(store)

        assertTrue(detector.hasChanged(), "Different token should signal enrollment change")
    }

    @Test
    internal fun `after enrollment change baseline is updated to new token`() {
        val store = FakeEnrollmentStore(currentTokenValue = "token_b", initialBaseline = "token_a")
        val detector = BiometricEnrollmentDetector(store)

        detector.hasChanged() // consume the change

        assertEquals(
            "token_b",
            store.savedBaseline,
            "Baseline should be updated to the new token after a detected change"
        )
    }

    @Test
    internal fun `second call after change returns false if token is now stable`() {
        // Simulate: first change detected, then the enrollment state stabilises.
        val mutableStore = object : BiometricEnrollmentStore {
            var baseline: String? = "token_a"
            var currentToken: String = "token_b"

            override fun loadBaseline(): String? = baseline

            override fun saveBaseline(token: String) {
                baseline = token
            }

            override fun currentToken(): String = currentToken
        }
        val detector = BiometricEnrollmentDetector(mutableStore)

        assertTrue(detector.hasChanged(), "First call: change detected")
        assertFalse(detector.hasChanged(), "Second call: baseline updated, no further change")
    }

    // ─── Fail-safe (platform errors) ─────────────────────────────────────────

    @Test
    internal fun `currentToken throws exception returns false without crashing`() {
        val detector = BiometricEnrollmentDetector(ThrowingEnrollmentStore(throwFromCurrentToken = true))
        assertFalse(detector.hasChanged(), "Platform exception should be treated as no change")
    }

    @Test
    internal fun `loadBaseline throws exception returns false without crashing`() {
        val detector = BiometricEnrollmentDetector(
            ThrowingEnrollmentStore(throwFromCurrentToken = false, throwFromLoadBaseline = true)
        )
        assertFalse(detector.hasChanged(), "Baseline read failure should be treated as no change")
    }

    @Test
    internal fun `null current token when baseline exists returns false`() {
        val store = FakeEnrollmentStore(currentTokenValue = null, initialBaseline = "old_token")
        val detector = BiometricEnrollmentDetector(store)

        assertFalse(
            detector.hasChanged(),
            "Unavailable hardware should not be misread as an enrollment change"
        )
        assertEquals(
            "old_token",
            store.savedBaseline,
            "Baseline should be preserved when current token is unavailable"
        )
    }

    // ─── Sequential calls — typical app lifecycle ────────────────────────────

    @Test
    internal fun `lifecycle sequence first unlock then new fingerprint then stable again`() {
        val mutableStore = object : BiometricEnrollmentStore {
            var baseline: String? = null
            var tokenSequence = listOf("v1", "v1", "v2", "v2")
            var callCount = 0

            override fun loadBaseline(): String? = baseline

            override fun saveBaseline(token: String) {
                baseline = token
            }

            override fun currentToken(): String =
                tokenSequence[callCount.coerceAtMost(tokenSequence.lastIndex)]
                    .also { callCount++ }
        }
        val detector = BiometricEnrollmentDetector(mutableStore)

        assertFalse(detector.hasChanged(), "Call 1: first run, no change")
        assertFalse(detector.hasChanged(), "Call 2: same token v1, no change")
        assertTrue(detector.hasChanged(), "Call 3: token changed v1→v2, enrollment change")
        assertFalse(detector.hasChanged(), "Call 4: stable at v2, no change")
    }
}

package com.kmp.base.core.network

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Validates SSL pinning configuration in [Environment.PRODUCTION].
 *
 * These tests enforce the "always ship 2 pins" rotation protocol documented in
 * [Environment.Companion.PRODUCTION]. They run in CI on every build and fail
 * loudly if pins are missing, malformed, or still contain placeholder values.
 */
class SslPinningValidationTest {
    // ── Format helpers ────────────────────────────────────────────────────────

    private val sha256PinRegex = Regex("^sha256/[A-Za-z0-9+/=]{44}$")

    private fun String.looksLikePlaceholder() =
        contains("PLACEHOLDER", ignoreCase = true) ||
            contains("AAAAAAAAAA") ||
            // Base64 of all-zero bytes — a common copy-paste mistake
            this == "sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="

    private fun String.isWellFormedPin() = matches(sha256PinRegex)

    // ── PRODUCTION environment ────────────────────────────────────────────────

    @Test
    fun `PRODUCTION environment has SSL pins configured`() {
        assertTrue(
            Environment.PRODUCTION.sslPins.isNotEmpty(),
            "Production environment must have SSL certificate pins configured"
        )
    }

    @Test
    fun `PRODUCTION SSL pins follow sha256-slash format`() {
        Environment.PRODUCTION.sslPins.forEach { (domain, pins) ->
            pins.forEach { pin ->
                assertTrue(
                    pin.isWellFormedPin(),
                    "Pin '$pin' for domain '$domain' is not in 'sha256/<base64>' format"
                )
            }
        }
    }

    @Test
    fun `PRODUCTION SSL pins contain at least 2 entries per domain for rotation safety`() {
        Environment.PRODUCTION.sslPins.forEach { (domain, pins) ->
            assertTrue(
                pins.size >= 2,
                "Domain '$domain' must have at least 2 SSL pins (current + backup). Got ${pins.size}. " +
                    "See rotation protocol in Environment.Companion.PRODUCTION."
            )
        }
    }

    @Test
    fun `PRODUCTION SSL pins do not contain placeholder values`() {
        Environment.PRODUCTION.sslPins.forEach { (domain, pins) ->
            pins.forEach { pin ->
                assertFalse(
                    pin.looksLikePlaceholder(),
                    "Pin '$pin' for domain '$domain' looks like a placeholder. Replace it with the real SPKI SHA-256 hash before shipping."
                )
            }
        }
    }

    // ── DEMO environment ──────────────────────────────────────────────────────

    @Test
    fun `DEMO environment has no SSL pins as it uses mock engine`() {
        assertTrue(
            Environment.DEMO.sslPins.isEmpty(),
            "DEMO environment should have no SSL pins — it uses MockNetworkEngine"
        )
    }

    // ── Generic pin format validation ─────────────────────────────────────────

    @Test
    fun `well-formed pin passes regex`() {
        // SHA-256 of empty string — valid 44-char base64 pin, known-good format
        val validPin = "sha256/47DEQpj8HBSa+/TImW+5JCeuQeRkm5NMpJWZG3hSuFU="
        assertTrue(validPin.isWellFormedPin(), "Valid pin should pass format check")
    }

    @Test
    fun `malformed pin without sha256 prefix fails regex`() {
        assertFalse("g8CPvY7TCL17U0K0C80X8A9L8".isWellFormedPin())
    }

    @Test
    fun `placeholder pin is detected`() {
        assertTrue("sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=".looksLikePlaceholder())
    }
}

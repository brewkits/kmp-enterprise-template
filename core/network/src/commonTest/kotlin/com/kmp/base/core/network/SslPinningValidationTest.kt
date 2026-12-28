package com.kmp.base.core.network

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Validates SSL pin format-checking helpers, and that neither bundled [Environment] constant
 * ships hardcoded pins.
 *
 * Real production pins are never baked into `core:network` — [Environment.PRODUCTION] must stay
 * empty here, since this module can't see per-platform build config (see the KDoc on
 * [Environment.Companion.PRODUCTION]). `:composeApp`'s `AppModule` injects the real pins from
 * `AppBuildConfig.sslPin1/sslPin2` and fails fast at startup if they still look like placeholders —
 * that fail-fast guard is what actually enforces the "always ship 2 real pins" rotation protocol.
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
    fun `PRODUCTION environment ships with no hardcoded SSL pins`() {
        assertTrue(
            Environment.PRODUCTION.sslPins.isEmpty(),
            "Environment.PRODUCTION must not carry hardcoded pins — real pins are injected by " +
                "composeApp's AppModule from AppBuildConfig at composition time. A non-empty value " +
                "here would be used verbatim by anything that constructs Environment.PRODUCTION " +
                "directly, bypassing that injection and its placeholder fail-fast guard."
        )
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

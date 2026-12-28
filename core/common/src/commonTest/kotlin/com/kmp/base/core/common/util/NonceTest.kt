package com.kmp.base.core.common.util

import kotlin.test.Test
import kotlin.test.assertTrue

class NonceTest {
    @Test
    fun `generateNonce returns non-empty string`() {
        val nonce = generateNonce()
        assertTrue(nonce.isNotEmpty())
    }

    @Test
    fun `generateNonce produces unique values`() {
        val nonces = (1..10).map { generateNonce() }.toSet()
        assertTrue(nonces.size == 10, "All generated nonces should be unique")
    }

    @Test
    fun `generateNonce output contains only URL-safe characters`() {
        val nonce = generateNonce()
        val urlSafePattern = Regex("^[A-Za-z0-9_-]+$")
        assertTrue(urlSafePattern.matches(nonce), "Nonce must only contain URL-safe Base64 characters: $nonce")
    }

    @Test
    fun `generateNonce length is reasonable for attestation`() {
        val nonce = generateNonce()
        // 32 bytes → ~43 Base64 chars (no padding in URL-safe variant)
        assertTrue(nonce.length in 40..50, "Expected nonce length ~43 chars, got ${nonce.length}")
    }
}

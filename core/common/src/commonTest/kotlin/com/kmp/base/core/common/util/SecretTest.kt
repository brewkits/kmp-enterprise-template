package com.kmp.base.core.common.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

internal class SecretTest {
    @Test
    internal fun `security - secret should wipe data correctly`() {
        val original = "top_secret_123"
        val secret = Secret.fromString(original)

        // Verify we can access it initially
        assertEquals(original, secret.raw.concatToString())

        // Manual wipe
        secret.wipe()

        // Verify it is now unreachable
        assertFailsWith<IllegalStateException> {
            secret.raw
        }
    }

    @Test
    internal fun `security - manual wipe should zero out the backing array`() {
        val original = "password"
        val secret = Secret.fromString(original)
        val backingArray = secret.raw // Hold a reference to check zeroing

        secret.wipe()

        backingArray.forEach {
            assertEquals('\u0000', it, "Byte in memory should be zeroed")
        }
    }
}

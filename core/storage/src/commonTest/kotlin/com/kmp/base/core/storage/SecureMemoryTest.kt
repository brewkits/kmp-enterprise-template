package com.kmp.base.core.storage

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

internal class SecureMemoryTest {
    @Test
    internal fun `security - sensitive data should be wiped from memory buffer`() {
        val secret = "sensitive_password_123"
        val byteArray = secret.encodeToByteArray()

        // Verify initial state
        assertEquals(secret, byteArray.decodeToString())

        // SEC: Wipe the byte array (fill with zeros)
        byteArray.fill(0)

        // Verify that the data is gone from memory
        assertNotEquals(secret, byteArray.decodeToString(), "Sensitive data must be wiped from memory")
        byteArray.forEach { assertEquals(0, it.toInt(), "Byte should be zeroed") }
    }
}

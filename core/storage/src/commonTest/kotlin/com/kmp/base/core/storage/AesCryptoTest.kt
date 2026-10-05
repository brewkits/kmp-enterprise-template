package com.kmp.base.core.storage

import com.kmp.base.core.common.security.EncryptionKeyProvider

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Validates the Native AES Encryption Bridge.
 * This test runs on both Android and iOS targets to ensure platform consistency.
 */
internal class AesCryptoTest {
    private val fakeKeyProvider = object : EncryptionKeyProvider {
        // AES-GCM-256 requires exactly 32 bytes. Old key was 33 chars — fixed.
        override suspend fun getDatabaseKey(): ByteArray = "test_key_32_bytes_long_123456789".encodeToByteArray()

        // AesCrypto uses this one, not the database key. Kept deliberately different so a
        // regression that swaps the two keys shows up as a test failure rather than passing
        // silently.
        override suspend fun getFieldEncryptionKey(): ByteArray = "field_key_32_bytes_long_12345678".encodeToByteArray()
    }

    // Note: getPlatformAesCrypto is an expect/actual function
    private val aes = getPlatformAesCrypto(fakeKeyProvider)

    @Test
    internal fun `encrypt should return a different string from plain text`() =
        runTest {
            val plainText = "Hello KMP Security"
            val encrypted = aes.encrypt(plainText)

            assertNotEquals(plainText, encrypted)
            // Ensure it's likely Base64
            assertTrue(encrypted.length > plainText.length)
        }

    @Test
    internal fun `decrypt should return original plain text`() =
        runTest {
            val originalText = "Sensitive Data 123"
            val encrypted = aes.encrypt(originalText)
            val decrypted = aes.decrypt(encrypted)

            assertEquals(originalText, decrypted)
        }

    @Test
    internal fun `decrypt falls back to the legacy raw key for pre-derivation values`() =
        runTest {
            // Before field keys were derived, values were encrypted with the raw master key,
            // which is what getDatabaseKey() still returns.
            val legacyKeyProvider = object : EncryptionKeyProvider {
                override suspend fun getDatabaseKey(): ByteArray = fakeKeyProvider.getDatabaseKey()

                override suspend fun getFieldEncryptionKey(): ByteArray = fakeKeyProvider.getDatabaseKey()
            }
            val legacyEncrypted = getPlatformAesCrypto(legacyKeyProvider).encrypt("old value")

            assertEquals("old value", aes.decrypt(legacyEncrypted))
        }
}

package com.kmp.base.core.storage

import com.kmp.base.core.common.security.DatabaseSecurityKeyProvider
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Guards the HKDF domain separation added to [SecureEncryptionKeyProvider].
 *
 * Previously this class returned the hardware-backed master secret verbatim for both the
 * SQLCipher database key and field-level AES encryption, while `CommonAesCrypto`'s KDoc
 * claimed HKDF derivation happened "upstream". It did not. One key served two purposes with
 * very different exposure profiles, so a weakness in either implicated the other.
 */
class SecureEncryptionKeyProviderTest {
    private class FakeMasterKeyProvider(
        private val master: ByteArray = ByteArray(32) { it.toByte() }
    ) : DatabaseSecurityKeyProvider {
        var calls = 0
            private set

        override fun getOrCreateKey(): ByteArray {
            calls++
            return master
        }
    }

    @Test
    fun `database key is the raw master so existing databases stay openable`() =
        runTest {
            val master = ByteArray(32) { it.toByte() }
            val provider = SecureEncryptionKeyProvider(FakeMasterKeyProvider(master))

            assertContentEquals(master, provider.getDatabaseKey())
        }

    @Test
    fun `field key is derived and differs from the master`() =
        runTest {
            val master = ByteArray(32) { it.toByte() }
            val provider = SecureEncryptionKeyProvider(FakeMasterKeyProvider(master))

            assertFalse(provider.getFieldEncryptionKey().contentEquals(master))
        }

    @Test
    fun `keys are 256-bit`() =
        runTest {
            val provider = SecureEncryptionKeyProvider(FakeMasterKeyProvider())

            assertEquals(32, provider.getDatabaseKey().size)
            assertEquals(32, provider.getFieldEncryptionKey().size)
        }

    @Test
    fun `derivation is deterministic for the same master secret`() =
        runTest {
            // Two independent provider instances over the same master must agree, otherwise data
            // written by one process could not be read by the next.
            val master = ByteArray(32) { (it * 7).toByte() }

            val first = SecureEncryptionKeyProvider(FakeMasterKeyProvider(master))
            val second = SecureEncryptionKeyProvider(FakeMasterKeyProvider(master))

            assertContentEquals(first.getDatabaseKey(), second.getDatabaseKey())
            assertContentEquals(first.getFieldEncryptionKey(), second.getFieldEncryptionKey())
        }

    @Test
    fun `different master secrets derive different keys`() =
        runTest {
            val a = SecureEncryptionKeyProvider(FakeMasterKeyProvider(ByteArray(32) { 1 }))
            val b = SecureEncryptionKeyProvider(FakeMasterKeyProvider(ByteArray(32) { 2 }))

            assertFalse(a.getDatabaseKey().contentEquals(b.getDatabaseKey()))
            assertFalse(a.getFieldEncryptionKey().contentEquals(b.getFieldEncryptionKey()))
        }

    @Test
    fun `keys are cached rather than re-derived on every call`() =
        runTest {
            // AesCrypto resolves a key on every encrypt and decrypt; without caching each one
            // costs a Keystore/Keychain round-trip plus an HKDF computation.
            val master = FakeMasterKeyProvider()
            val provider = SecureEncryptionKeyProvider(master)

            repeat(5) { provider.getFieldEncryptionKey() }

            assertTrue(
                master.calls <= 1,
                "Expected at most one master-key fetch for the field key, got ${master.calls}"
            )
        }
}

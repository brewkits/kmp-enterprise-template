package com.kmp.base.core.storage

import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.common.security.DatabaseSecurityKeyProvider
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.HKDF
import dev.whyoleg.cryptography.algorithms.SHA256
import dev.whyoleg.cryptography.BinarySize.Companion.bytes
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Enterprise Security: serves the 256-bit keys used across the app from the single
 * hardware-backed master secret held by [DatabaseSecurityKeyProvider] (Android Keystore /
 * iOS Keychain).
 *
 * ## Backward compatibility (do not change without a migration)
 *
 * [getDatabaseKey] returns the master secret **verbatim**. Every existing install's SQLCipher
 * file was created under that key; switching it to a derived key makes the file unopenable, and
 * `DatabaseManager` treats that as corruption and deletes the database — i.e. wipes user data.
 * Moving the DB to a derived key needs an explicit `PRAGMA rekey` migration first.
 *
 * [getFieldEncryptionKey] is HKDF-derived. Values encrypted before that change used the master
 * key directly, so `CommonAesCrypto.decrypt` falls back to [getDatabaseKey] for legacy values.
 *
 * ## Why derivation rather than the raw key
 *
 * This class used to return the master key verbatim for *both* the SQLCipher database and
 * field-level [AesCrypto] encryption — while [CommonAesCrypto]'s documentation claimed
 * "HKDF derivation is handled upstream by SecureEncryptionKeyProvider". No derivation existed.
 *
 * Using one key for two purposes means the two uses are not cryptographically independent:
 * whole-database encryption and per-value encryption have different exposure profiles and
 * different failure modes, and a problem in either would have implicated the other. HKDF with
 * a distinct `info` label per purpose (RFC 5869 §3.2) gives proper domain separation, so the
 * derived keys are independent even though they share a root.
 *
 * ## Key rotation note
 *
 * Changing [FIELD_INFO] changes the derived key and makes existing ciphertext
 * unreadable. Treat the label as a wire format.
 */
public class SecureEncryptionKeyProvider(
    private val securityKeyProvider: DatabaseSecurityKeyProvider
) : EncryptionKeyProvider {
    private companion object {
        private const val KEY_SIZE_BYTES = 32

        /** HKDF `info` label binding the derived key to field-level encryption. */
        private val FIELD_INFO = "com.kmp.base/field-encryption/v1".encodeToByteArray()
    }

    private val hkdf by lazy { CryptographyProvider.Default.get(HKDF) }

    /**
     * Cached because derivation is called on hot paths: [AesCrypto] resolves a key on every
     * encrypt and decrypt, and each miss would otherwise mean a Keystore/Keychain round-trip
     * plus an HKDF computation.
     */
    private var cachedFieldKey: ByteArray? = null
    private val mutex = Mutex()

    // Raw master key on purpose — see "Backward compatibility" above. The platform providers
    // memoise it, so no extra cache is needed here.
    override suspend fun getDatabaseKey(): ByteArray = securityKeyProvider.getOrCreateKey()

    // Double-checked: the fast path avoids the mutex entirely once warm, and the re-read
    // inside the lock keeps concurrent first callers from deriving twice.
    override suspend fun getFieldEncryptionKey(): ByteArray =
        cachedFieldKey ?: mutex.withLock {
            cachedFieldKey ?: derive(FIELD_INFO).also { cachedFieldKey = it }
        }

    private suspend fun derive(info: ByteArray): ByteArray {
        val master = securityKeyProvider.getOrCreateKey()
        // salt = null means HKDF uses a zero-filled string of hash length, per RFC 5869. The
        // master secret already comes from a CSPRNG and is full-entropy, so the extract step
        // adds nothing here; the security comes from `info` separating the two purposes.
        return hkdf
            .secretDerivation(
                digest = SHA256,
                outputSize = KEY_SIZE_BYTES.bytes,
                salt = null,
                info = info
            ).deriveSecretToByteArray(master)
    }
}

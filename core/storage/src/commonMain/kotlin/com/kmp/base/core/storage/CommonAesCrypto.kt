package com.kmp.base.core.storage

import com.kmp.base.core.common.security.EncryptionKeyProvider

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.AES
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Platform-selected provider for AES.GCM.
 * cryptography-provider-apple (CommonCrypto) does not implement AES.GCM on Apple targets —
 * only cryptography-provider-cryptokit does — so this can't use CryptographyProvider.Default,
 * which resolves to a single highest-priority provider rather than merging per-algorithm.
 */
internal expect fun aesGcmProvider(): CryptographyProvider

/**
 * Unified AES-GCM-256 implementation using cryptography-kotlin (whyoleg/cryptography-kotlin).
 *
 * This single implementation replaces AndroidAesCrypto (AES-GCM) and IosAesCrypto (AES-CBC),
 * providing byte-for-byte identical encryption across all platforms:
 *   - Android → JCA (AES/GCM/NoPadding via Android Keystore)
 *   - iOS     → Apple CryptoKit (AES.GCM)
 *   - WASM    → WebCrypto API (AES-GCM)
 *
 * Wire format: Base64-URL( [IV: 12 bytes] [Ciphertext + GCM-tag: N+16 bytes] )
 * This format is byte-for-byte compatible across ALL platforms — Cloud Sync safe.
 *
 * Key derivation: uses [EncryptionKeyProvider.getFieldEncryptionKey], which SecureEncryptionKeyProvider
 * derives from the hardware-backed master secret via HKDF-SHA256 with a field-encryption `info`
 * label. Decrypt falls back to the legacy raw master key for values written before derivation.
 */
@OptIn(ExperimentalEncodingApi::class)
class CommonAesCrypto(
    private val keyProvider: EncryptionKeyProvider
) : AesCrypto {
    private val aesGcm by lazy { aesGcmProvider().get(AES.GCM) }

    /**
     * The decoded key and its cipher are built once and reused.
     *
     * Both were previously reconstructed on every single encrypt and decrypt: each call went
     * back to [EncryptionKeyProvider] (a Keystore/Keychain round-trip plus HKDF), decoded the
     * raw key, and allocated a new cipher. For a type used on hot paths like token storage,
     * that cost was paid per operation for no benefit — the key does not change at runtime.
     */
    private val cipherMutex = Mutex()
    private var cachedCipher: dev.whyoleg.cryptography.operations.AuthenticatedCipher? = null

    private var cachedLegacyCipher: dev.whyoleg.cryptography.operations.AuthenticatedCipher? = null

    private suspend fun buildCipher(rawKey: ByteArray): dev.whyoleg.cryptography.operations.AuthenticatedCipher {
        val key = aesGcm.keyDecoder().decodeFromByteArray(AES.Key.Format.RAW, rawKey)
        return key.cipher()
    }

    private suspend fun cipher(): dev.whyoleg.cryptography.operations.AuthenticatedCipher =
        cachedCipher ?: cipherMutex.withLock {
            cachedCipher ?: buildCipher(keyProvider.getFieldEncryptionKey()).also { cachedCipher = it }
        }

    /** Values written before field keys were derived were encrypted with the raw master key. */
    private suspend fun legacyCipher(): dev.whyoleg.cryptography.operations.AuthenticatedCipher =
        cachedLegacyCipher ?: cipherMutex.withLock {
            cachedLegacyCipher ?: buildCipher(keyProvider.getDatabaseKey()).also { cachedLegacyCipher = it }
        }

    override suspend fun encrypt(plainText: String): String =
        try {
            val plainBytes = plainText.encodeToByteArray()
            // The library automatically generates and prepends the random IV.
            val ciphertext = cipher().encrypt(plainBytes)
            Base64.UrlSafe.encode(ciphertext)
        } catch (e: Exception) {
            AppLogger.e("CommonAesCrypto", "Encryption failed: ${e.message}", e)
            throw e
        }

    override suspend fun decrypt(cipherText: String): String =
        try {
            val decoded = Base64.UrlSafe.decode(cipherText)
            // The library automatically reads and strips the IV prefix.
            val decrypted =
                try {
                    cipher().decrypt(decoded)
                } catch (_: Exception) {
                    // GCM tag mismatch: possibly a pre-derivation value. Retry with the legacy key;
                    // if that fails too, its exception propagates to the handler below.
                    legacyCipher().decrypt(decoded)
                }
            decrypted.decodeToString()
        } catch (e: Exception) {
            AppLogger.e("CommonAesCrypto", "Decryption failed: ${e.message}", e)
            throw e
        }
}

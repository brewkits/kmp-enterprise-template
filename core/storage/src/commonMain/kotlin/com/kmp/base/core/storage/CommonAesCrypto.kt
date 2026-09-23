package com.kmp.base.core.storage

import com.kmp.base.core.common.security.EncryptionKeyProvider

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.AES
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import com.kmp.base.core.logger.AppLogger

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
 * Key derivation: The raw 32-byte key from [EncryptionKeyProvider] is used directly.
 * HKDF derivation is handled upstream by SecureEncryptionKeyProvider.
 */
@OptIn(ExperimentalEncodingApi::class)
class CommonAesCrypto(
    private val keyProvider: EncryptionKeyProvider
) : AesCrypto {
    private val aesGcm by lazy { aesGcmProvider().get(AES.GCM) }

    override suspend fun encrypt(plainText: String): String =
        try {
            val rawKey = keyProvider.getDatabaseKey()
            val format = dev.whyoleg.cryptography.algorithms.AES.Key.Format.RAW
            val key = aesGcm.keyDecoder().decodeFromByteArray(format, rawKey)
            val cipher = key.cipher()
            val plainBytes = plainText.encodeToByteArray()
            // The library automatically generates and prepends the random IV.
            val ciphertext = cipher.encrypt(plainBytes)
            Base64.UrlSafe.encode(ciphertext)
        } catch (e: Exception) {
            AppLogger.e("CommonAesCrypto", "Encryption failed: ${e.message}", e)
            throw e
        }

    override suspend fun decrypt(cipherText: String): String =
        try {
            val decoded = Base64.UrlSafe.decode(cipherText)
            val rawKey = keyProvider.getDatabaseKey()
            val format = dev.whyoleg.cryptography.algorithms.AES.Key.Format.RAW
            val key = aesGcm.keyDecoder().decodeFromByteArray(format, rawKey)
            val cipher = key.cipher()
            // The library automatically reads and strips the IV prefix.
            val decrypted = cipher.decrypt(decoded)
            decrypted.decodeToString()
        } catch (e: Exception) {
            AppLogger.e("CommonAesCrypto", "Decryption failed: ${e.message}", e)
            throw e
        }
}

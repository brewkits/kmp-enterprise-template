package com.kmp.base.core.network

import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.SHA256

/**
 * Raw platform per-install identifier (Android: Settings.Secure.ANDROID_ID;
 * iOS: UIDevice.identifierForVendor). Use [hashedDeviceIdentifier] instead of this
 * directly — that hashes it before it's ever used as HMAC signing material.
 */
expect fun rawDeviceIdentifier(): String

/**
 * Per-install device identifier for [security.HmacRequestSigner]'s anti-replay signing.
 * Hashed so the raw stable hardware identifier is never transmitted or logged.
 */
suspend fun hashedDeviceIdentifier(): String {
    val hasher = CryptographyProvider.Default.get(SHA256).hasher()
    val digest = hasher.hash(rawDeviceIdentifier().encodeToByteArray())
    return digest.toHexString()
}

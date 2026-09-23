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
    val hexChars = "0123456789abcdef"
    return buildString(digest.size * 2) {
        for (byte in digest) {
            val i = byte.toInt() and 0xFF
            append(hexChars[i shr 4])
            append(hexChars[i and 0x0F])
        }
    }
}

package com.kmp.base.core.common.security

/**
 * Interface for providing a hardware-backed cryptographic key for database encryption.
 * Resolves to Keystore on Android and Keychain on iOS.
 */
public interface DatabaseSecurityKeyProvider {
    /**
     * Obtains or generates a 256-bit (32-byte) hardware-backed key.
     */
    public fun getOrCreateKey(): ByteArray
}

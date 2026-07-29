package com.kmp.base.core.storage

import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.common.security.DatabaseSecurityKeyProvider

/**
 * Enterprise Security: Provides the 256-bit encryption key for SQLCipher / Encrypted Database.
 * Resolves to the hardware-backed DatabaseSecurityKeyProvider.
 */
public class SecureEncryptionKeyProvider(
    private val securityKeyProvider: DatabaseSecurityKeyProvider
) : EncryptionKeyProvider {

    override suspend fun getDatabaseKey(): ByteArray {
        return securityKeyProvider.getOrCreateKey()
    }
}

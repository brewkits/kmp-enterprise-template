package com.kmp.base.core.database

import platform.Foundation.*
import platform.Security.*
import platform.CoreFoundation.*
import platform.posix.memcpy
import kotlinx.cinterop.*
import kotlinx.cinterop.ExperimentalForeignApi
import com.kmp.base.core.common.security.DatabaseSecurityKeyProvider

@OptIn(ExperimentalForeignApi::class)
public class IosDatabaseSecurityKeyProvider : DatabaseSecurityKeyProvider {
    private companion object {
        private const val KEY_SERVICE = "com.kmp.base.core.database"
        private const val KEY_ACCOUNT = "db_key_secure_v1"
        private const val KEY_SIZE_BYTES = 32
    }

    override fun getOrCreateKey(): ByteArray {
        // 1. Try to read existing key from Keychain
        val query = mutableMapOf<Any?, Any?>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to KEY_SERVICE,
            kSecAttrAccount to KEY_ACCOUNT,
            kSecReturnData to kCFBooleanTrue,
            kSecMatchLimit to kSecMatchLimitOne
        )

        memScoped {
            val result = alloc<CFTypeRefVar>()
            val status = SecItemCopyMatching(query as CFDictionaryRef, result.ptr)
            if (status == errSecSuccess) {
                val data = result.value as? NSData
                if (data != null && data.length.toInt() == KEY_SIZE_BYTES) {
                    val bytes = ByteArray(KEY_SIZE_BYTES)
                    bytes.usePinned { pin ->
                        memcpy(pin.addressOf(0), data.bytes, KEY_SIZE_BYTES.toULong())
                    }
                    return bytes
                }
            }
        }

        // 2. Generate a new 256-bit secure key
        val newKey = ByteArray(KEY_SIZE_BYTES)
        memScoped {
            val status = SecRandomCopyBytes(kSecRandomDefault, KEY_SIZE_BYTES.toULong(), newKey.refTo(0))
            if (status != 0) {
                // Fallback to random bytes generation if native SecRandom fails
                val random = kotlin.random.Random.Default
                for (i in 0 until KEY_SIZE_BYTES) {
                    newKey[i] = random.nextInt().toByte()
                }
            }
        }

        // 3. Save new key to Keychain with kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly protection
        val nsData = newKey.usePinned { pin ->
            NSData.dataWithBytes(pin.addressOf(0), KEY_SIZE_BYTES.toULong())
        }

        val saveQuery = mutableMapOf<Any?, Any?>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to KEY_SERVICE,
            kSecAttrAccount to KEY_ACCOUNT,
            kSecValueData to nsData,
            kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        )

        // Clear existing just in case
        val deleteQuery = mutableMapOf<Any?, Any?>(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to KEY_SERVICE,
            kSecAttrAccount to KEY_ACCOUNT
        )
        SecItemDelete(deleteQuery as CFDictionaryRef)

        SecItemAdd(saveQuery as CFDictionaryRef, null)
        return newKey
    }
}

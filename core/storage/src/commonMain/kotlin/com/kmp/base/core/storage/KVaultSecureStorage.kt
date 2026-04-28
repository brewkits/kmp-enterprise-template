package com.kmp.base.core.storage

import com.liftric.kvault.KVault

/**
 * Internal implementation of SecureStorage using KVault
 * This class is not exported outside the module
 */
internal class KVaultSecureStorage(private val kVault: KVault) : SecureStorage {
    override suspend fun saveString(
        key: String,
        value: String
    ) {
        try {
            kVault.set(key, value)
        } catch (e: Exception) {
            handleStorageError(e, "save", key)
        }
    }

    override suspend fun getString(key: String): String? {
        return try {
            kVault.string(key)
        } catch (e: Exception) {
            handleStorageError(e, "read", key)
            null
        }
    }

    private fun handleStorageError(
        e: Exception,
        operation: String,
        key: String
    ) {
        val message = e.message ?: ""
        com.kmp.base.core.logger.AppLogger.e("SECURE_STORAGE", "Failed to $operation key: $key", e)

        // 🚨 EDGE CASE: Hardware Key Invalidation
        // If the user changed biometrics or OS was upgraded, the encryption key might be invalidated.
        // We catch this to prevent crashes and potentially clear the corrupted storage.
        if (message.contains("KeyPermanentlyInvalidated", ignoreCase = true) ||
            message.contains("UnrecoverableKeyException", ignoreCase = true)
        ) {
            com.kmp.base.core.logger.AppLogger.w("SECURE_STORAGE", "Hardware key permanently invalidated. Clearing storage for recovery.")
            kVault.clear()
        }
    }

    override suspend fun saveInt(
        key: String,
        value: Int
    ) {
        kVault.set(key, value)
    }

    override suspend fun getInt(key: String): Int? {
        return kVault.int(key)
    }

    override suspend fun saveBoolean(
        key: String,
        value: Boolean
    ) {
        try {
            kVault.set(key, value)
        } catch (e: Exception) {
            handleStorageError(e, "save", key)
        }
    }

    override suspend fun getBoolean(key: String): Boolean? {
        return try {
            kVault.bool(key)
        } catch (e: Exception) {
            handleStorageError(e, "read", key)
            null
        }
    }

    override suspend fun saveLong(
        key: String,
        value: Long
    ) {
        // Fix: Store as String to prevent overflow (Long > Int.MAX_VALUE)
        // Example: timestamp 1707660000000 > Int.MAX_VALUE (2,147,483,647)
        kVault.set(key, value.toString())
    }

    override suspend fun getLong(key: String): Long? {
        val raw = kVault.string(key) ?: return null
        val value = raw.toLongOrNull()
        if (value == null) {
            // Stored value is not a valid Long — storage may be corrupted or migrated from an old format.
            // Remove the corrupt entry to prevent repeated silent failures.
            kVault.deleteObject(key)
        }
        return value
    }

    override suspend fun remove(key: String) {
        try {
            kVault.deleteObject(key)
        } catch (e: Exception) {
            handleStorageError(e, "remove", key)
        }
    }

    override suspend fun clear() {
        try {
            kVault.clear()
        } catch (e: Exception) {
            handleStorageError(e, "clear", "all")
        }
    }

    override suspend fun exists(key: String): Boolean {
        return try {
            kVault.existsObject(key)
        } catch (e: Exception) {
            handleStorageError(e, "check_exists", key)
            false
        }
    }
}

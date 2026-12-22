package com.kmp.base.core.storage

import com.liftric.kvault.KVault

/**
 * Internal implementation of SecureStorage using KVault
 * This class is not exported outside the module
 */
internal class KVaultSecureStorage(
    private val kVault: KVault
) : SecureStorage {
    override suspend fun saveString(
        key: String,
        value: String
    ) {
        try {
            kVault.set(key, value)
        } catch (e: Exception) {
            // Rethrown: a write that silently fails lets a caller carry on as if the value were
            // stored. Login then "succeeded" with no persisted token and the user was signed out
            // on the next launch, with nothing to say why.
            handleStorageError(e, "save", key)
            throw e
        }
    }

    override suspend fun getString(key: String): String? =
        try {
            kVault.string(key)
        } catch (e: Exception) {
            handleStorageError(e, "read", key)
            null
        }

    private fun handleStorageError(
        e: Exception,
        operation: String,
        key: String
    ) {
        com.kmp.base.core.logger.AppLogger
            .e("SECURE_STORAGE", "Failed to $operation key: $key", e)

        // 🚨 EDGE CASE: Hardware Key Invalidation
        //
        // When the user enrols a new biometric or the secure hardware is reset, values already
        // written become permanently undecryptable. Only that situation justifies discarding
        // anything, and only the affected entry.
        //
        // This used to match `e.message.contains("KeyPermanentlyInvalidated")` and then call
        // kVault.clear() — wiping EVERY secret, including both auth tokens, on any exception
        // whose message merely happened to contain that text. A transient I/O fault wrapped by
        // a logging layer was enough to log the user out and destroy their stored state.
        // [isKeyInvalidationError] now matches on exception type through the cause chain.
        if (isKeyInvalidationError(e)) {
            com.kmp.base.core.logger.AppLogger.w(
                "SECURE_STORAGE",
                "Hardware key permanently invalidated for '$key'. Removing just this entry; " +
                    "the caller must re-authenticate to repopulate it."
            )
            runCatching { kVault.deleteObject(key) }
                .onFailure {
                    com.kmp.base.core.logger.AppLogger
                        .e("SECURE_STORAGE", "Could not remove invalidated key '$key'", it)
                }
        }
    }

    override suspend fun saveInt(
        key: String,
        value: Int
    ) {
        try {
            kVault.set(key, value)
        } catch (e: Exception) {
            handleStorageError(e, "save", key)
            throw e
        }
    }

    override suspend fun getInt(key: String): Int? =
        try {
            kVault.int(key)
        } catch (e: Exception) {
            handleStorageError(e, "read", key)
            null
        }

    override suspend fun saveBoolean(
        key: String,
        value: Boolean
    ) {
        try {
            kVault.set(key, value)
        } catch (e: Exception) {
            handleStorageError(e, "save", key)
            throw e
        }
    }

    override suspend fun getBoolean(key: String): Boolean? =
        try {
            kVault.bool(key)
        } catch (e: Exception) {
            handleStorageError(e, "read", key)
            null
        }

    override suspend fun saveLong(
        key: String,
        value: Long
    ) {
        // Fix: Store as String to prevent overflow (Long > Int.MAX_VALUE)
        // Example: timestamp 1707660000000 > Int.MAX_VALUE (2,147,483,647)
        try {
            kVault.set(key, value.toString())
        } catch (e: Exception) {
            handleStorageError(e, "save", key)
            throw e
        }
    }

    override suspend fun getLong(key: String): Long? {
        val raw =
            try {
                kVault.string(key)
            } catch (e: Exception) {
                handleStorageError(e, "read", key)
                null
            } ?: return null
        val value = raw.toLongOrNull()
        if (value == null) {
            // Stored value is not a valid Long — storage may be corrupted or migrated from an old format.
            // Remove the corrupt entry to prevent repeated silent failures.
            runCatching { kVault.deleteObject(key) }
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

    override suspend fun exists(key: String): Boolean =
        try {
            kVault.existsObject(key)
        } catch (e: Exception) {
            handleStorageError(e, "check_exists", key)
            false
        }
}

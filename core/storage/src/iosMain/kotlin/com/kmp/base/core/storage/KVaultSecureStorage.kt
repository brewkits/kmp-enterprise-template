package com.kmp.base.core.storage

import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.logger.catching
import com.liftric.kvault.KVault

private const val TAG = "SECURE_STORAGE"

/**
 * Internal implementation of SecureStorage using KVault
 * This class is not exported outside the module
 */
internal class KVaultSecureStorage(
    private val vault: KVault
) : SecureStorage {
    override suspend fun saveString(
        key: String,
        value: String
    ) = vault.save(key) { vault.set(key, value) }

    override suspend fun getString(key: String): String? = vault.guarded("read", key) { vault.string(key) }.getOrNull()

    override suspend fun saveBoolean(
        key: String,
        value: Boolean
    ) = vault.save(key) { vault.set(key, value) }

    override suspend fun getBoolean(key: String): Boolean? = vault.guarded("read", key) { vault.bool(key) }.getOrNull()

    /** Stored as a string: KVault's integer is 32 bits and a timestamp overflows it. */
    override suspend fun saveLong(
        key: String,
        value: Long
    ) = vault.save(key) { vault.set(key, value.toString()) }

    override suspend fun getLong(key: String): Long? {
        val raw = getString(key) ?: return null
        val value = raw.toLongOrNull()
        // Not a Long: corrupted, or migrated from an old format. Remove it, or every later read
        // would fail the same way.
        if (value == null) catching { vault.deleteObject(key) }
        return value
    }

    override suspend fun remove(key: String) {
        vault.guarded("remove", key) { vault.deleteObject(key) }.getOrNull()
    }

    override suspend fun clear() {
        vault.guarded("clear", "all") { vault.clear() }.getOrNull()
    }

    override suspend fun exists(key: String): Boolean {
        val found = vault.guarded("check_exists", key) { vault.existsObject(key) }
        return found.getOrDefault(false)
    }
}

/**
 * Throws when the value was not stored. KVault reports a refused Keychain write by returning
 * false, not by throwing; ignoring it would let login "succeed" with no persisted token, and sign
 * the user out on the next launch with nothing to say why.
 */
private fun KVault.save(
    key: String,
    write: () -> Boolean
) {
    guarded("save", key) { check(write()) { "The Keychain refused the write" } }.getOrThrow()
}

private fun <T> KVault.guarded(
    operation: String,
    key: String,
    block: () -> T
): Result<T> = catching(block).onFailure { discardIfInvalidated(it, operation, key) }

/**
 * When the user enrols a new biometric or the secure hardware is reset, values already
 * written become permanently undecryptable. Only that situation justifies discarding
 * anything, and only the affected entry.
 *
 * [isKeyInvalidationError] matches on exception type through the cause chain, never on the message
 * text, and only the affected entry is removed. Calling clear() here would wipe EVERY secret,
 * including both auth tokens.
 */
private fun KVault.discardIfInvalidated(
    e: Throwable,
    operation: String,
    key: String
) {
    AppLogger.e(TAG, "Failed to $operation key: $key", e)
    if (isKeyInvalidationError(e)) {
        AppLogger.w(
            TAG,
            "Hardware key permanently invalidated for '$key'. Removing just this entry; " +
                "the caller must re-authenticate to repopulate it."
        )
        catching { deleteObject(key) }
            .onFailure { AppLogger.e(TAG, "Could not remove invalidated key '$key'", it) }
    }
}

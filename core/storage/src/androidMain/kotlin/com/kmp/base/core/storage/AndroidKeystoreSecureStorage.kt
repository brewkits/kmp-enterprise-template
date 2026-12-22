package com.kmp.base.core.storage

import android.content.SharedPreferences
import com.kmp.base.core.logger.AppLogger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Android [SecureStorage] built directly on Android Keystore, replacing KVault and the
 * deprecated `androidx.security:security-crypto` (EncryptedSharedPreferences) underneath it.
 *
 * Every entry is stored in a private SharedPreferences file as:
 * - **name**: HMAC-SHA256 of the logical key under a Keystore HMAC key, so the file does not
 *   reveal what is stored ("access_token", ...);
 * - **value**: AES-256-GCM under a Keystore AES key (fresh 96-bit IV per write, generated
 *   inside Keystore), with the entry name as associated data, so a value cannot be moved to
 *   another entry without failing authentication.
 *
 * Neither key ever leaves the Keystore. The plaintext carries a one-byte type tag, so a value
 * read with the wrong getter returns `null` instead of garbage.
 *
 * All work runs on [ioDispatcher]. The first operation migrates whatever the previous storage
 * left (see [LegacyStoreMigration]) before anything is read.
 */
// TooManyFunctions: the ten SecureStorage operations plus the migration and codec helpers.
@Suppress("TooManyFunctions")
internal class AndroidKeystoreSecureStorage(
    private val prefs: SharedPreferences,
    private val cipher: EntryCipher,
    private val migration: (suspend (AndroidKeystoreSecureStorage) -> Unit)? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : SecureStorage {
    private val readyLock = Mutex()

    @Volatile
    private var ready = false

    private suspend fun <T> io(block: () -> T): T =
        withContext(ioDispatcher) {
            ensureReady()
            block()
        }

    private suspend fun ensureReady() {
        if (ready) return
        readyLock.withLock {
            if (ready) return
            migration?.invoke(this)
            ready = true
        }
    }

    // ── Writes: throw on failure (SecureStorage contract) ─────────────────────

    override suspend fun saveString(
        key: String,
        value: String
    ) = io { put(key, TYPE_STRING, value) }

    override suspend fun saveInt(
        key: String,
        value: Int
    ) = io { put(key, TYPE_INT, value.toString()) }

    override suspend fun saveBoolean(
        key: String,
        value: Boolean
    ) = io { put(key, TYPE_BOOLEAN, if (value) "1" else "0") }

    override suspend fun saveLong(
        key: String,
        value: Long
    ) = io { put(key, TYPE_LONG, value.toString()) }

    // ── Reads: null on failure ────────────────────────────────────────────────

    override suspend fun getString(key: String): String? = io { get(key)?.valueIf(TYPE_STRING) }

    override suspend fun getInt(key: String): Int? = io { get(key)?.valueIf(TYPE_INT)?.toIntOrNull() }

    override suspend fun getBoolean(key: String): Boolean? = io { get(key)?.valueIf(TYPE_BOOLEAN)?.let { it == "1" } }

    // Legacy KVault stored longs as strings, so migrated longs arrive with the string tag.
    override suspend fun getLong(key: String): Long? =
        io {
            val entry = get(key) ?: return@io null
            (entry.valueIf(TYPE_LONG) ?: entry.valueIf(TYPE_STRING))?.toLongOrNull()
        }

    override suspend fun remove(key: String) =
        io {
            if (!prefs.edit().remove(cipher.entryName(key)).commit()) {
                AppLogger.e(TAG, "Could not remove a secure entry")
            }
        }

    override suspend fun clear() =
        io {
            if (!prefs.edit().clear().commit()) AppLogger.e(TAG, "Could not clear secure storage")
        }

    override suspend fun exists(key: String): Boolean = io { prefs.contains(cipher.entryName(key)) }

    // ── Internals ─────────────────────────────────────────────────────────────

    /** Whether [key] has a stored entry, without waiting for [ensureReady]; for the migration. */
    internal fun hasEntry(key: String): Boolean = prefs.contains(cipher.entryName(key))

    /** Writes without waiting for [ensureReady]; used by the migration itself. */
    internal fun put(
        key: String,
        type: Char,
        value: String
    ) {
        val name = cipher.entryName(key)
        val plaintext = (type + value).encodeToByteArray()
        val sealed = cipher.seal(name, plaintext)
        val encoded = java.util.Base64
            .getEncoder()
            .encodeToString(byteArrayOf(FORMAT_VERSION) + sealed)
        check(prefs.edit().putString(name, encoded).commit()) { "Could not persist a secure entry" }
    }

    private class Entry(
        val type: Char,
        val value: String
    ) {
        fun valueIf(expected: Char): String? = value.takeIf { type == expected }
    }

    private fun get(key: String): Entry? {
        val name = cipher.entryName(key)
        val encoded = prefs.getString(name, null) ?: return null
        return try {
            val bytes = java.util.Base64
                .getDecoder()
                .decode(encoded)
            require(bytes.isNotEmpty() && bytes[0] == FORMAT_VERSION) { "Unknown entry format" }
            val plaintext = cipher.open(name, bytes.copyOfRange(1, bytes.size)).decodeToString()
            require(plaintext.isNotEmpty()) { "Empty entry" }
            Entry(plaintext[0], plaintext.substring(1))
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            // Undecryptable (key reset, tampered file): the entry can never be read again.
            // Drop just this one; the owner re-creates it (e.g. by signing in again).
            AppLogger.w(TAG, "Discarding an unreadable secure entry", e)
            prefs.edit().remove(name).commit()
            null
        }
    }

    internal companion object {
        private const val TAG = "SecureStorage"
        private const val FORMAT_VERSION: Byte = 1

        const val TYPE_STRING = 'S'
        const val TYPE_INT = 'I'
        const val TYPE_BOOLEAN = 'B'
        const val TYPE_LONG = 'L'
    }
}

/** The cryptography behind [AndroidKeystoreSecureStorage]; swapped for a JCA fake in unit tests. */
internal interface EntryCipher {
    /** Stable, non-reversible storage name for [key]. */
    fun entryName(key: String): String

    /** AES-GCM encrypts [plaintext] bound to [entryName]; returns IV followed by ciphertext. */
    fun seal(
        entryName: String,
        plaintext: ByteArray
    ): ByteArray

    /** Reverses [seal]; throws if the data or its binding to [entryName] was altered. */
    fun open(
        entryName: String,
        sealed: ByteArray
    ): ByteArray
}

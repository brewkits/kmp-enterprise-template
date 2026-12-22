package com.kmp.base.core.storage

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.kmp.base.core.logger.AppLogger

/** SharedPreferences file of [AndroidKeystoreSecureStorage]. */
private const val STORE_FILE = "secure_store_v3"

/** File written by the previous storage (KVault over EncryptedSharedPreferences). */
private const val LEGACY_STORE_FILE = "enterprise_secure_store_v2"

internal actual fun createPlatformSecureStorage(context: Any?): SecureStorage {
    requireNotNull(context) { "Android requires non-null Context for SecureStorage" }
    require(context is Context) { "Expected Android Context, got ${context::class.simpleName}" }
    // applicationContext: the storage is a singleton and must not hold an Activity.
    val appContext = context.applicationContext
    val prefs = appContext.getSharedPreferences(STORE_FILE, Context.MODE_PRIVATE)
    val cipher = KeystoreEntryCipher(onKeysReset = { prefs.edit().clear().commit() })
    return AndroidKeystoreSecureStorage(
        prefs = prefs,
        cipher = cipher,
        migration = { storage -> LegacyStoreMigration.run(appContext, storage) }
    )
}

/**
 * One-time move of the entries KVault wrote (EncryptedSharedPreferences, file
 * [LEGACY_STORE_FILE]) into [AndroidKeystoreSecureStorage], so updating the app keeps everyone
 * signed in. The legacy file is deleted only once every entry has been copied; a failed copy
 * is retried on the next launch. A legacy file that cannot be decrypted is unrecoverable and
 * is deleted.
 */
internal object LegacyStoreMigration {
    private const val TAG = "SecureStorageMigration"

    // Guard clauses: nothing to migrate, unreadable legacy file, failed copy.
    @Suppress("ReturnCount")
    fun run(
        context: Context,
        target: AndroidKeystoreSecureStorage
    ) {
        if (!context.legacyFileExists()) return

        val entries =
            try {
                readLegacy(context)
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception
            ) {
                AppLogger.e(TAG, "Previous secure storage is unreadable; discarding it", e)
                context.deleteSharedPreferences(LEGACY_STORE_FILE)
                return
            }

        try {
            copyAll(entries, target)
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception
        ) {
            AppLogger.e(TAG, "Copying previous secure storage failed; will retry next launch", e)
            return
        }
        context.deleteSharedPreferences(LEGACY_STORE_FILE)
        AppLogger.i(TAG, "Migrated ${entries.size} entries from the previous secure storage")
    }

    /** Visible for tests: copies typed legacy values. Unknown types are skipped. */
    internal fun copyAll(
        entries: Map<String, *>,
        target: AndroidKeystoreSecureStorage
    ) {
        entries.forEach { (key, value) ->
            // A retried migration must not overwrite a value written since the first attempt
            // (a rotated refresh token, for one): the new store always wins.
            if (target.hasEntry(key)) return@forEach
            when (value) {
                is String -> target.put(key, AndroidKeystoreSecureStorage.TYPE_STRING, value)
                is Int -> target.put(key, AndroidKeystoreSecureStorage.TYPE_INT, value.toString())
                is Boolean -> target.put(key, AndroidKeystoreSecureStorage.TYPE_BOOLEAN, if (value) "1" else "0")
                is Long -> target.put(key, AndroidKeystoreSecureStorage.TYPE_LONG, value.toString())
                else -> AppLogger.w(TAG, "Skipping a legacy entry of type ${value?.let { it::class.simpleName }}")
            }
        }
    }

    // Same parameters KVault 1.12 used to create the file.
    @Suppress("DEPRECATION")
    private fun readLegacy(context: Context): Map<String, *> {
        val masterKey = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        return EncryptedSharedPreferences
            .create(
                context,
                LEGACY_STORE_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            ).all
    }

    private fun Context.legacyFileExists(): Boolean =
        java.io
            .File(filesDir.parentFile, "shared_prefs/$LEGACY_STORE_FILE.xml")
            .exists()
}

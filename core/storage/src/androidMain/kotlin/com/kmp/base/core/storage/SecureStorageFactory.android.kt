package com.kmp.base.core.storage

import android.content.Context
import com.liftric.kvault.KVault

private const val STORAGE_NAME = "enterprise_secure_store_v2"

/**
 * Android implementation of KVault creation.
 * Optimized to prevent Memory Leaks by using applicationContext.
 */
internal actual fun createPlatformKVault(context: Any?): KVault {
    requireNotNull(context) { "Android requires non-null Context for SecureStorage" }
    require(context is Context) { "Expected Android Context, got ${context::class.simpleName}" }

    // 🚩 BUG FIX: Always use applicationContext to prevent Memory Leaks
    val appContext = context.applicationContext
    return try {
        KVault(appContext, STORAGE_NAME)
    } catch (e: Exception) {
        // If there's an encryption/decryption error (e.g. key corruption, reinstall), delete the corrupt preferences file and retry
        try {
            appContext.getSharedPreferences(STORAGE_NAME, Context.MODE_PRIVATE).edit().clear().commit()
            val sharedPrefsFile = java.io.File(appContext.filesDir.parent, "shared_prefs/$STORAGE_NAME.xml")
            if (sharedPrefsFile.exists()) {
                sharedPrefsFile.delete()
            }
        } catch (cleanupException: Exception) {
            // Ignore cleanup exception to avoid overshadowing original error
        }
        // Retry creating KVault (it will re-initialize the encryption key and storage)
        KVault(appContext, STORAGE_NAME)
    }
}

package com.kmp.base.core.storage

import android.content.Context
import com.kmp.base.core.logger.AppLogger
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
        // Any failure here wipes secure storage, so log the original cause first —
        // this is meant to recover from key corruption/reinstall, not mask a transient
        // I/O or OOM fault that happens to hit the same catch block.
        AppLogger.e("SecureStorageFactory", "KVault init failed, wiping and retrying: ${e.message}", e)
        try {
            appContext
                .getSharedPreferences(STORAGE_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()
            val sharedPrefsFile = java.io.File(appContext.filesDir.parent, "shared_prefs/$STORAGE_NAME.xml")
            if (sharedPrefsFile.exists()) {
                sharedPrefsFile.delete()
            }
        } catch (cleanupException: Exception) {
            AppLogger.e("SecureStorageFactory", "Cleanup after KVault init failure also failed: ${cleanupException.message}", cleanupException)
        }
        // Retry creating KVault (it will re-initialize the encryption key and storage)
        KVault(appContext, STORAGE_NAME)
    }
}

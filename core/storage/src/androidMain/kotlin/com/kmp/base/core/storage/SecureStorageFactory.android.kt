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
    return KVault(appContext, STORAGE_NAME)
}

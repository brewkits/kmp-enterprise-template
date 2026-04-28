package com.kmp.base.core.storage

import com.liftric.kvault.KVault

/**
 * Platform-specific factory function to create KVault
 * This is internal and not exposed outside the module
 *
 * @param context Platform-specific context (Android: Context, iOS: unused)
 */
internal expect fun createPlatformKVault(context: Any?): KVault

/**
 * Public factory function to create SecureStorage
 * This is the only way composeApp should get SecureStorage
 *
 * @param context Platform-specific context. Required for Android (Context),
 *                optional/unused for iOS. Pass from DI container.
 *
 * Example usage in Koin:
 * ```
 * // Android
 * single<SecureStorage> { createSecureStorage(androidContext()) }
 *
 * // iOS
 * single<SecureStorage> { createSecureStorage(null) }
 * ```
 */
fun createSecureStorage(context: Any? = null): SecureStorage {
    return KVaultSecureStorage(createPlatformKVault(context))
}

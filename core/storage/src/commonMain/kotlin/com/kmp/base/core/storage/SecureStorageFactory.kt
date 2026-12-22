package com.kmp.base.core.storage

/**
 * Platform storage behind [SecureStorage]:
 * - Android: [AndroidKeystoreSecureStorage], AES-256-GCM entries under Android Keystore keys.
 * - iOS: the Keychain, through KVault.
 *
 * @param context Android requires its Context; iOS ignores it.
 */
internal expect fun createPlatformSecureStorage(context: Any?): SecureStorage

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
fun createSecureStorage(context: Any? = null): SecureStorage = createPlatformSecureStorage(context)

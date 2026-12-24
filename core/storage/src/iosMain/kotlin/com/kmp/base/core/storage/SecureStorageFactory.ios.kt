package com.kmp.base.core.storage

import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSUserDefaults

import com.kmp.base.core.logger.AppLogger
import com.liftric.kvault.KVault
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess

internal const val KEYCHAIN_SERVICE = "com.kmp.base.secure_store"
private const val KEYCHAIN_ACCESS_GROUP = ""

private const val INSTALLED_FLAG = "kmp.secure_store.installed"
private const val ACCESSIBILITY_FLAG = "kmp.secure_store.after_first_unlock"

internal actual fun createPlatformSecureStorage(context: Any?): SecureStorage {
    val vault = createKeychainVault()
    return KVaultSecureStorage(vault)
}

private fun createKeychainVault(): KVault {
    val vault = KVault(
        serviceName = KEYCHAIN_SERVICE,
        accessGroup = KEYCHAIN_ACCESS_GROUP.ifEmpty { null },
        // Not KVault's default, WhenUnlocked: background work (token refresh, push
        // registration, outbox sync) reads the session while the screen is locked, and
        // ThisDeviceOnly keeps the tokens out of backups restored onto another phone.
        accessibility = KVault.Accessible.AfterFirstUnlockThisDeviceOnly
    )
    clearLeftoversFromAPreviousInstall(vault)
    upgradeItemsWrittenBeforeTheAccessibilityWasSet()
    return vault
}

/**
 * Items written by earlier builds were added with KVault's default class, WhenUnlocked, and
 * KVault never changes the class of an existing item. Moved once; retried on the next launch
 * if the device had not been unlocked since boot.
 */
private fun upgradeItemsWrittenBeforeTheAccessibilityWasSet() {
    val defaults = NSUserDefaults.standardUserDefaults
    if (defaults.boolForKey(ACCESSIBILITY_FLAG)) return
    when (val status = upgradeKeychainAccessibility(KEYCHAIN_SERVICE)) {
        errSecSuccess, errSecItemNotFound -> defaults.setBool(true, forKey = ACCESSIBILITY_FLAG)
        else -> AppLogger.w("SECURE_STORAGE", "Keychain accessibility upgrade deferred (OSStatus $status)")
    }
}

/**
 * iOS keeps Keychain items when an app is deleted, so a reinstall would start already signed in.
 * UserDefaults and the database do go with the app: with neither present, this is a new install.
 * Checking the database too keeps an update from signing existing users out.
 */
private fun clearLeftoversFromAPreviousInstall(vault: KVault) {
    val defaults = NSUserDefaults.standardUserDefaults
    if (defaults.boolForKey(INSTALLED_FLAG)) return
    val home = NSHomeDirectory()
    val hasDatabase = listOf("Library/Application Support/Database/kmp_base.db", "Documents/kmp_base.db")
        .any { NSFileManager.defaultManager.fileExistsAtPath("$home/$it") }
    if (!hasDatabase) vault.clear()
    defaults.setBool(true, forKey = INSTALLED_FLAG)
}

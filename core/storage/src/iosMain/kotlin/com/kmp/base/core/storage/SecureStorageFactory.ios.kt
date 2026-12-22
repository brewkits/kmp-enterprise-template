package com.kmp.base.core.storage

import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSUserDefaults

import com.liftric.kvault.KVault

private const val KEYCHAIN_SERVICE = "com.kmp.base.secure_store"
private const val KEYCHAIN_ACCESS_GROUP = ""

private const val INSTALLED_FLAG = "kmp.secure_store.installed"

internal actual fun createPlatformSecureStorage(context: Any?): SecureStorage {
    val vault = createKeychainVault()
    return KVaultSecureStorage(vault)
}

private fun createKeychainVault(): KVault {
    val vault = KVault(
        serviceName = KEYCHAIN_SERVICE,
        accessGroup = KEYCHAIN_ACCESS_GROUP.ifEmpty { null }
    )
    clearLeftoversFromAPreviousInstall(vault)
    return vault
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

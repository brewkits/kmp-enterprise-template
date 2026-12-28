package com.kmp.base.platform

import com.kmp.base.core.storage.SecureStoreKeychain

/**
 * Swift-facing view of the secure store's Keychain protection: core:storage is not exported
 * to the framework. Used by the iOS app tests; reads attributes only, never stored values.
 */
object SecureStoreDiagnostics {
    /** The accessibility class of a stored session item, or null while nothing is stored. */
    fun storedAccessibility(): String? = SecureStoreKeychain.storedAccessibility()

    /** Runs the secure store's one-time Keychain accessibility upgrade; returns the OSStatus. */
    fun upgradeStoredItems(): Int = SecureStoreKeychain.upgradeStoredItems()
}

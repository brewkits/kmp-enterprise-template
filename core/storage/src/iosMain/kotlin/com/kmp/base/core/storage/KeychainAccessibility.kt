package com.kmp.base.core.storage

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFRetain
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSString
import platform.Foundation.create
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemUpdate
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleAfterFirstUnlock
import platform.Security.kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
import platform.Security.kSecAttrAccessibleWhenPasscodeSetThisDeviceOnly
import platform.Security.kSecAttrAccessibleWhenUnlocked
import platform.Security.kSecAttrAccessibleWhenUnlockedThisDeviceOnly
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnAttributes

/**
 * Moves every generic-password item of [service] to
 * `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`, in place.
 *
 * KVault stamps the accessibility class on an item only when it adds it; its updates leave the
 * class alone. Items written before the vault was given that class therefore keep
 * `kSecAttrAccessibleWhenUnlocked` until they are rewritten, and the session token is rewritten
 * only at the next login. `SecItemUpdate` changes the class without reading or rewriting any
 * value, so nothing can be lost halfway.
 *
 * Returns the OSStatus: `errSecSuccess`, `errSecItemNotFound` (nothing stored yet), or
 * `errSecInteractionNotAllowed` while the device has not been unlocked since boot.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal fun upgradeKeychainAccessibility(service: String): Int {
    val serviceRef = CFBridgingRetain(NSString.create(string = service)) as CFStringRef?
    val query = dictionaryOf(kSecClass to kSecClassGenericPassword, kSecAttrService to serviceRef)
    val changes = dictionaryOf(kSecAttrAccessible to kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly)
    return try {
        SecItemUpdate(query, changes)
    } finally {
        listOf(query, changes, serviceRef).forEach { ref -> ref?.let { CFRelease(it) } }
    }
}

/**
 * The accessibility class of one stored item of [service], read back from the Keychain, or
 * null when the service holds nothing yet (or the Keychain cannot be read right now).
 * Never returns the item's value: the query asks for attributes only.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal fun storedKeychainAccessibility(service: String): KeychainAccessibility? {
    val serviceRef = CFBridgingRetain(NSString.create(string = service)) as CFStringRef?
    val query = dictionaryOf(
        kSecClass to kSecClassGenericPassword,
        kSecAttrService to serviceRef,
        kSecReturnAttributes to kCFBooleanTrue,
        kSecMatchLimit to kSecMatchLimitOne
    )
    return try {
        memScoped {
            val result = alloc<CFTypeRefVar>()
            if (SecItemCopyMatching(query, result.ptr) != errSecSuccess) return@memScoped null
            val attributes = result.value ?: return@memScoped null
            try {
                @Suppress("UNCHECKED_CAST")
                val stored = CFDictionaryGetValue(attributes as CFDictionaryRef, kSecAttrAccessible).asString()
                val known = KeychainAccessibility.entries.filter { it != KeychainAccessibility.OTHER }
                known.firstOrNull { it.constant().asString() == stored } ?: KeychainAccessibility.OTHER
            } finally {
                CFRelease(attributes)
            }
        }
    } finally {
        listOf(query, serviceRef).forEach { ref -> ref?.let { CFRelease(it) } }
    }
}

/** The Keychain accessibility classes this app can meet on its own items. */
internal enum class KeychainAccessibility {
    AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY,
    AFTER_FIRST_UNLOCK,
    WHEN_UNLOCKED_THIS_DEVICE_ONLY,
    WHEN_UNLOCKED,
    WHEN_PASSCODE_SET_THIS_DEVICE_ONLY,
    OTHER;

    @OptIn(ExperimentalForeignApi::class)
    fun constant(): CFStringRef? =
        when (this) {
            AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY -> kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            AFTER_FIRST_UNLOCK -> kSecAttrAccessibleAfterFirstUnlock
            WHEN_UNLOCKED_THIS_DEVICE_ONLY -> kSecAttrAccessibleWhenUnlockedThisDeviceOnly
            WHEN_UNLOCKED -> kSecAttrAccessibleWhenUnlocked
            WHEN_PASSCODE_SET_THIS_DEVICE_ONLY -> kSecAttrAccessibleWhenPasscodeSetThisDeviceOnly
            OTHER -> null
        }
}

/** A copy of a CoreFoundation string as a Kotlin string; the original keeps its owner. */
@OptIn(ExperimentalForeignApi::class)
private fun CFTypeRef?.asString(): String? = this?.let { CFBridgingRelease(CFRetain(it)) as? String }

@OptIn(ExperimentalForeignApi::class)
private fun dictionaryOf(vararg entries: Pair<CFStringRef?, CFTypeRef?>): CFMutableDictionaryRef? {
    val dictionary = CFDictionaryCreateMutable(
        kCFAllocatorDefault,
        entries.size.convert(),
        kCFTypeDictionaryKeyCallBacks.ptr,
        kCFTypeDictionaryValueCallBacks.ptr
    )
    entries.forEach { (key, value) -> CFDictionaryAddValue(dictionary, key, value) }
    return dictionary
}

/**
 * The secure store's Keychain protection, read back from the Keychain itself. For diagnostics
 * (the demo's Security tab) and the iOS app tests; never reads or returns a stored value.
 */
public object SecureStoreKeychain {
    /** The accessibility class of a stored session item, or null while nothing is stored. */
    public fun storedAccessibility(): String? = storedKeychainAccessibility(KEYCHAIN_SERVICE)?.name

    /** Runs the one-time accessibility upgrade again; returns the OSStatus. */
    public fun upgradeStoredItems(): Int = upgradeKeychainAccessibility(KEYCHAIN_SERVICE)
}

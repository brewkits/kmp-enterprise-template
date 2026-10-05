package com.kmp.base.core.storage

/**
 * iOS has no equivalent of Android's "key permanently invalidated" state for the Keychain
 * items KVault uses: an item protected with `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`
 * either exists and is readable, or it is gone. Keychain errors surface as OSStatus codes on
 * individual operations rather than as a whole-store invalidation, so there is nothing here
 * that would justify destroying stored values.
 */
internal actual fun isKeyInvalidationError(e: Throwable): Boolean = false

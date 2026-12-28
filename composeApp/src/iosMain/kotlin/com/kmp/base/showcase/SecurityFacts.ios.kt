package com.kmp.base.showcase

import com.kmp.base.core.storage.SecureStoreKeychain
import com.kmp.base.feature.showcase.api.SecurityFact
import com.kmp.base.feature.showcase.api.SecurityStatus
import com.kmp.base.isScreenProtectionEnabled

internal actual fun sessionStorageFact(): SecurityFact {
    val accessibility = SecureStoreKeychain.storedAccessibility()
    return SecurityFact(
        title = "Session storage",
        value = when (accessibility) {
            null -> "Keychain, nothing stored yet"
            "AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY" -> "Keychain, after first unlock, this device only"
            else -> "Keychain, ${accessibility.lowercase().replace('_', ' ')}"
        },
        source = "kSecAttrAccessible of a stored Keychain item",
        status = when (accessibility) {
            null -> SecurityStatus.UNKNOWN
            "AFTER_FIRST_UNLOCK_THIS_DEVICE_ONLY" -> SecurityStatus.ACTIVE
            else -> SecurityStatus.WEAK
        },
    )
}

/**
 * The Swift shield (app-switcher cover, capture cover, screenshot-proof layer) is installed
 * from this same function at launch, so its answer is the shield's state.
 */
internal actual fun screenShieldFact(protectedBuild: Boolean): SecurityFact {
    val on = isScreenProtectionEnabled()
    return SecurityFact(
        title = "Screen shield",
        value = if (on) "On: captures and the app switcher see a cover" else "Off: screenshots allowed",
        source = "isScreenProtectionEnabled(), which ContentView.swift installs the shield from",
        status = when {
            on -> SecurityStatus.ACTIVE
            protectedBuild -> SecurityStatus.WEAK
            else -> SecurityStatus.OFF_IN_THIS_BUILD
        },
    )
}

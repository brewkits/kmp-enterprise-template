package com.kmp.base.showcase

import android.app.Activity
import android.view.WindowManager
import com.kmp.base.core.common.util.ActivityHolder
import com.kmp.base.core.storage.KeystoreProtection
import com.kmp.base.core.storage.SecureStoreKeystore
import com.kmp.base.feature.showcase.api.SecurityFact
import com.kmp.base.feature.showcase.api.SecurityStatus

internal actual fun sessionStorageFact(): SecurityFact {
    val protection = SecureStoreKeystore.protection()
    return SecurityFact(
        title = "Session storage",
        value = when (protection) {
            KeystoreProtection.STRONGBOX -> "AES-256-GCM key in StrongBox"
            KeystoreProtection.TRUSTED_ENVIRONMENT -> "AES-256-GCM key in the TEE"
            KeystoreProtection.SOFTWARE -> "AES-256-GCM key, software Keystore (no secure hardware)"
            KeystoreProtection.NOT_CREATED -> "No key yet: nothing stored"
            KeystoreProtection.UNKNOWN -> "Keystore did not answer"
        },
        source = "KeyInfo.securityLevel of the store's Keystore key",
        status = when (protection) {
            KeystoreProtection.STRONGBOX, KeystoreProtection.TRUSTED_ENVIRONMENT -> SecurityStatus.ACTIVE
            KeystoreProtection.SOFTWARE -> SecurityStatus.WEAK
            KeystoreProtection.NOT_CREATED, KeystoreProtection.UNKNOWN -> SecurityStatus.UNKNOWN
        },
    )
}

internal actual fun screenShieldFact(protectedBuild: Boolean): SecurityFact {
    val window = (ActivityHolder.currentActivity.value as? Activity)?.window
    val secure = window
        ?.attributes
        ?.flags
        ?.and(WindowManager.LayoutParams.FLAG_SECURE)
        ?.let { it != 0 }
    return SecurityFact(
        title = "Screen shield",
        value = when (secure) {
            true -> "On: screenshots, recordings and the recents preview are blank"
            false -> "Off: screenshots allowed"
            null -> "No window to inspect"
        },
        source = "FLAG_SECURE on the current window",
        status = when {
            secure == true -> SecurityStatus.ACTIVE
            secure == null -> SecurityStatus.UNKNOWN
            protectedBuild -> SecurityStatus.WEAK
            else -> SecurityStatus.OFF_IN_THIS_BUILD
        },
    )
}

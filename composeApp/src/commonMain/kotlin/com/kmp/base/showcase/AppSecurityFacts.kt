package com.kmp.base.showcase

import com.kmp.base.core.common.auth.AppLockManager
import com.kmp.base.core.common.auth.BiometricAuthManager
import com.kmp.base.core.database.DatabaseManager
import com.kmp.base.core.network.AppFlavor
import com.kmp.base.core.network.Environment
import com.kmp.base.feature.showcase.api.SecurityFact
import com.kmp.base.feature.showcase.api.SecurityFactsSource
import com.kmp.base.feature.showcase.api.SecurityStatus

/**
 * The Security tab's facts, each read from the object the app itself uses: the open database,
 * the Keystore or Keychain entry of the session store, the window, the app lock and the
 * environment the HTTP client was built from. Nothing here restates configuration from memory.
 */
internal class AppSecurityFacts(
    private val database: DatabaseManager,
    private val appLock: AppLockManager,
    private val biometrics: BiometricAuthManager,
    private val environment: Environment,
) : SecurityFactsSource {
    private val protectedBuild: Boolean
        get() = environment.flavor in setOf(AppFlavor.STAGING, AppFlavor.PRODUCTION)

    override suspend fun read(): List<SecurityFact> =
        listOf(sessionStorageFact(), databaseFact(), screenShieldFact(protectedBuild), appLockFact()) +
            networkFacts()

    private suspend fun databaseFact(): SecurityFact {
        val encryption = runCatching { database.encryption() }.getOrNull()
        val cipher = encryption?.cipherVersion
        val status = when {
            encryption == null -> SecurityStatus.UNKNOWN
            cipher != null && encryption.plaintextHeader == false -> SecurityStatus.ACTIVE
            else -> SecurityStatus.WEAK
        }
        val header = when (encryption?.plaintextHeader) {
            false -> "file header unreadable"
            true -> "file header is plain SQLite"
            null -> "file not read"
        }
        return SecurityFact(
            title = "Local database",
            value = if (cipher != null) "SQLCipher $cipher, $header" else "Not encrypted, $header",
            source = "PRAGMA cipher_version + first 16 bytes of the file",
            status = status,
        )
    }

    private suspend fun appLockFact(): SecurityFact {
        // AppViewModel unlocks at once when the device has no way to authenticate (otherwise
        // the user would be signed out on every launch), so without it there is no lock at all.
        val canAuthenticate = runCatching { biometrics.isAvailable() }.getOrDefault(false)
        return SecurityFact(
            title = "App lock",
            value = if (canAuthenticate) {
                "Locks after ${appLock.lockTimeoutSeconds} s in the background"
            } else {
                "Off: this device has no biometrics or screen lock to unlock with"
            },
            source = "AppLockManager.lockTimeoutSeconds, BiometricAuthManager.isAvailable()",
            status = if (canAuthenticate) SecurityStatus.ACTIVE else SecurityStatus.WEAK,
        )
    }

    private fun networkFacts(): List<SecurityFact> {
        val pins = environment.sslPins.values.sumOf { it.size }
        val signing = environment.xApiKey.isNotBlank()
        val offStatus = if (protectedBuild) SecurityStatus.WEAK else SecurityStatus.OFF_IN_THIS_BUILD
        return listOf(
            SecurityFact(
                title = "Certificate pinning",
                value = if (pins > 0) {
                    "$pins pins for ${environment.sslPins.keys.joinToString()}"
                } else {
                    if (environment.flavor == AppFlavor.DEMO) {
                        "No pins: the demo server is in-process, no TLS"
                    } else {
                        "No pins configured for this environment"
                    }
                },
                source = "Environment.sslPins given to the HTTP client",
                status = if (pins > 0) SecurityStatus.ACTIVE else offStatus,
            ),
            SecurityFact(
                title = "Request signing",
                value = when {
                    !signing -> {
                        "Off: no API key in this build"
                    }

                    environment.flavor == AppFlavor.DEMO -> {
                        "HMAC-SHA256 on every request, checked by the demo server (public demo key)"
                    }

                    else -> {
                        "HMAC-SHA256 on every request"
                    }
                },
                source = "Environment.xApiKey (the HMAC plugin is installed only when set)",
                status = if (signing) SecurityStatus.ACTIVE else offStatus,
            ),
        )
    }
}

/** Where the session tokens are kept, as the Keystore or Keychain reports it. */
internal expect fun sessionStorageFact(): SecurityFact

/** Whether screenshots, recordings and the app switcher see the app's content right now. */
internal expect fun screenShieldFact(protectedBuild: Boolean): SecurityFact

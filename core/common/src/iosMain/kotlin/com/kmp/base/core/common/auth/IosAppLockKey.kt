package com.kmp.base.core.common.auth

import com.kmp.base.core.logger.AppLogger
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.CoreCrypto.CC_SHA256
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUserDefaults
import platform.Foundation.base64EncodedStringWithOptions
import platform.Foundation.create
import platform.Foundation.dataWithBytes
import platform.LocalAuthentication.LAContext
import platform.Security.SecAccessControlCreateWithFlags
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecRandomCopyBytes
import platform.Security.errSecAuthFailed
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.errSecUserCanceled
import platform.Security.kSecAccessControlBiometryCurrentSet
import platform.Security.kSecAttrAccessControl
import platform.Security.kSecAttrAccessibleWhenPasscodeSetThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecRandomDefault
import platform.Security.kSecReturnData
import platform.Security.kSecUseAuthenticationContext
import platform.Security.kSecValueData
import platform.posix.memcpy

/**
 * The hardware-bound app-lock secret behind [IosBiometricAuthManager.unlockWithDeviceKey].
 *
 * 32 random bytes in a Keychain item whose access control is `biometryCurrentSet` (and
 * `WhenPasscodeSetThisDeviceOnly`): the Secure Enclave releases it only after Face ID or
 * Touch ID matches, it never leaves this device, and iOS invalidates it when the enrolled
 * biometrics change. The SHA-256 of the secret is kept in UserDefaults; an unlock succeeds only
 * when the released bytes hash to it.
 *
 * UserDefaults go with the app on uninstall while the Keychain item does not, so a fresh
 * install (no digest) enrols a new secret and deletes any leftover item first.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class IosAppLockKey {
    private val defaults = NSUserDefaults.standardUserDefaults

    // Retained for the life of this object (one per process): the query dictionaries retain
    // their own references, so these only need to outlive each call.
    private val serviceRef = CFBridgingRetain(NSString.create(string = SERVICE)) as CFStringRef?
    private val accountRef = CFBridgingRetain(NSString.create(string = ACCOUNT)) as CFStringRef?

    fun unlock(reason: String): BiometricResult {
        if (defaults.stringForKey(DIGEST_KEY) == null && !enrol()) {
            return BiometricResult.Error("Could not create the app-lock key")
        }
        val (status, secret) = read(reason)
        return when (status) {
            errSecSuccess -> {
                verify(secret)
            }

            errSecUserCanceled -> {
                BiometricResult.Cancelled
            }

            errSecItemNotFound -> {
                // Enrolled before, gone now: iOS removed it because the biometrics changed.
                AppLogger.w(TAG, "App-lock key invalidated by a biometric change")
                reset()
                BiometricResult.KeyInvalidated
            }

            errSecAuthFailed -> {
                BiometricResult.Error("Authentication failed")
            }

            else -> {
                BiometricResult.Error("Keychain error $status")
            }
        }
    }

    fun reset() {
        withQuery(baseQuery()) { SecItemDelete(it) }
        defaults.removeObjectForKey(DIGEST_KEY)
    }

    private fun verify(secret: ByteArray?): BiometricResult {
        val expected = defaults.stringForKey(DIGEST_KEY)
        return if (secret != null && expected != null && sha256Base64(secret) == expected) {
            BiometricResult.Success
        } else {
            AppLogger.w(TAG, "App-lock secret did not verify")
            BiometricResult.Error("App-lock verification failed")
        }
    }

    // Guard clauses: each early return is a distinct reason enrolment cannot proceed.
    @Suppress("ReturnCount")
    private fun enrol(): Boolean {
        val secret = ByteArray(SECRET_BYTES)
        val randomStatus = secret.usePinned {
            SecRandomCopyBytes(kSecRandomDefault, SECRET_BYTES.convert(), it.addressOf(0))
        }
        if (randomStatus != 0) return false

        withQuery(baseQuery()) { SecItemDelete(it) }

        val access = SecAccessControlCreateWithFlags(
            kCFAllocatorDefault,
            kSecAttrAccessibleWhenPasscodeSetThisDeviceOnly,
            kSecAccessControlBiometryCurrentSet,
            null
        ) ?: return false
        val data = CFBridgingRetain(secret.toNSData())
        val status = try {
            val entries = baseQuery() + listOf(kSecValueData to data, kSecAttrAccessControl to access)
            withQuery(entries) { SecItemAdd(it, null) }
        } finally {
            CFRelease(data)
            CFRelease(access)
        }
        if (status != errSecSuccess) {
            AppLogger.e(TAG, "Could not store the app-lock key (OSStatus $status)")
            return false
        }
        defaults.setObject(sha256Base64(secret), forKey = DIGEST_KEY)
        return true
    }

    /** Prompts for Face ID / Touch ID (via [reason]) and returns the status and released bytes. */
    private fun read(reason: String): Pair<Int, ByteArray?> {
        val context = LAContext().apply { localizedReason = reason }
        val contextRef = CFBridgingRetain(context)
        try {
            return memScoped {
                val result = alloc<CFTypeRefVar>()
                val status = withQuery(
                    baseQuery() +
                        listOf(
                            kSecReturnData to kCFBooleanTrue,
                            kSecMatchLimit to kSecMatchLimitOne,
                            kSecUseAuthenticationContext to contextRef
                        )
                ) { SecItemCopyMatching(it, result.ptr) }
                val bytes =
                    if (status == errSecSuccess) {
                        (CFBridgingRelease(result.value) as? NSData)?.toByteArray()
                    } else {
                        null
                    }
                status to bytes
            }
        } finally {
            CFRelease(contextRef)
        }
    }

    private fun baseQuery(): List<Pair<CFStringRef?, CFTypeRef?>> =
        listOf(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to serviceRef,
            kSecAttrAccount to accountRef
        )

    private fun <T> withQuery(
        entries: List<Pair<CFStringRef?, CFTypeRef?>>,
        block: (CFMutableDictionaryRef?) -> T
    ): T {
        val dict = CFDictionaryCreateMutable(
            kCFAllocatorDefault,
            entries.size.convert(),
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr
        )
        entries.forEach { (key, value) -> CFDictionaryAddValue(dict, key, value) }
        return try {
            block(dict)
        } finally {
            CFRelease(dict)
        }
    }

    private companion object {
        const val TAG = "AppLock"
        const val SERVICE = "com.kmp.base.app_lock"
        const val ACCOUNT = "app_lock_secret_v1"
        const val DIGEST_KEY = "com.kmp.base.app_lock.digest.v1"
        const val SECRET_BYTES = 32
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData = usePinned { NSData.dataWithBytes(it.addressOf(0), size.convert()) }

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val bytes = ByteArray(length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), this.bytes, length) }
    return bytes
}

@OptIn(ExperimentalForeignApi::class)
private fun sha256Base64(bytes: ByteArray): String {
    val digest = ByteArray(CC_SHA256_DIGEST_LENGTH)
    bytes.usePinned { input ->
        digest.usePinned { out ->
            val data = if (bytes.isEmpty()) null else input.addressOf(0)
            CC_SHA256(data, bytes.size.convert(), out.addressOf(0).reinterpret())
        }
    }
    return digest.toNSData().base64EncodedStringWithOptions(0u)
}

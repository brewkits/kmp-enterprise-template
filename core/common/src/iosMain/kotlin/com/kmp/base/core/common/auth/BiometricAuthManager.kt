package com.kmp.base.core.common.auth

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAErrorPasscodeNotSet
import platform.LocalAuthentication.LAErrorUserCancel
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication as OWNER_POLICY
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthenticationWithBiometrics

/**
 * Face ID / Touch ID with the device passcode as fallback, so a user without enrolled
 * biometrics can still get past the app lock. Requires NSFaceIDUsageDescription in Info.plist.
 */
@OptIn(ExperimentalForeignApi::class)
class IosBiometricAuthManager : BiometricAuthManager {
    override suspend fun isAvailable(): Boolean = canAuthenticate(LAContext())

    private fun canAuthenticate(context: LAContext): Boolean = context.canEvaluatePolicy(OWNER_POLICY, error = null)

    override suspend fun authenticate(
        title: String,
        subtitle: String,
        cryptoObject: Any?
    ): BiometricResult {
        // An LAContext must not be reused: it caches a previous successful evaluation.
        val context = LAContext()
        if (!canAuthenticate(context)) {
            return BiometricResult.NotAvailable
        }
        return suspendCancellableCoroutine { continuation ->
            context.evaluatePolicy(OWNER_POLICY, localizedReason = subtitle) { success, error ->
                val result = when {
                    success -> BiometricResult.Success
                    error?.code == LAErrorUserCancel -> BiometricResult.Cancelled
                    error?.code == LAErrorPasscodeNotSet -> BiometricResult.NotAvailable
                    else -> BiometricResult.Error(error?.localizedDescription ?: "Authentication failed")
                }
                if (continuation.isActive) continuation.resume(result)
            }
            continuation.invokeOnCancellation { context.invalidate() }
        }
    }

    private val appLockKey = IosAppLockKey()

    /**
     * Reads a Keychain item protected by `biometryCurrentSet`: the Secure Enclave releases it
     * only after Face ID / Touch ID matches, and iOS invalidates it when the enrolled
     * biometrics change. Without enrolled biometrics (passcode only) this falls back to
     * [authenticate].
     */
    override suspend fun unlockWithDeviceKey(
        title: String,
        subtitle: String
    ): BiometricResult {
        if (!LAContext().canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error = null)) {
            return authenticate(title, subtitle)
        }
        // SecItemCopyMatching blocks while Face ID runs: never on the main thread.
        return withContext(Dispatchers.Default) { appLockKey.unlock(reason = subtitle) }
    }

    override fun resetDeviceKey() = appLockKey.reset()
}

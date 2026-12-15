package com.kmp.base.core.common.auth

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.LocalAuthentication.LAContext
import platform.LocalAuthentication.LAErrorPasscodeNotSet
import platform.LocalAuthentication.LAErrorUserCancel
import platform.LocalAuthentication.LAPolicyDeviceOwnerAuthentication as OWNER_POLICY
import kotlin.coroutines.resume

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

    // Keychain-bound key operations are not implemented on iOS yet.
    override suspend fun authenticateForEncryption(
        title: String,
        subtitle: String,
        keyName: String
    ): BiometricResult = BiometricResult.NotAvailable
}

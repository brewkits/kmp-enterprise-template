package com.kmp.base.core.common.auth

/**
 * Cross-platform biometric authentication manager with Hardware Security Module (HSM) binding.
 */
interface BiometricAuthManager {
    /**
     * Whether biometric hardware is present and at least one biometric is enrolled.
     */
    suspend fun isAvailable(): Boolean

    /**
     * Authenticates the user.
     *
     * @param title Title for the biometric dialog.
     * @param subtitle Subtitle/Description for the biometric dialog.
     * @param cryptoObject Android only: a `BiometricPrompt.CryptoObject` to authorise. Prefer
     *                     [unlockWithDeviceKey], which also checks the result of the operation.
     */
    suspend fun authenticate(
        title: String,
        subtitle: String,
        cryptoObject: Any? = null
    ): BiometricResult

    /**
     * Unlocks the app with a hardware-bound secret instead of a bare yes/no callback.
     *
     * A key held by secure hardware (Android Keystore / the iOS Keychain) is usable only after
     * the hardware itself has verified a strong biometric; success means that key decrypted
     * the secret enrolled the first time, so hooking the prompt's callback is not enough to get
     * in. The key is invalidated when a biometric is added or removed on the device, reported
     * as [BiometricResult.KeyInvalidated]: the caller must end the session.
     *
     * Devices with no strong biometric enrolled (PIN or pattern only) cannot hold such a key;
     * for them this falls back to [authenticate] with the device credential.
     */
    suspend fun unlockWithDeviceKey(
        title: String,
        subtitle: String
    ): BiometricResult = authenticate(title, subtitle)

    /** Deletes the hardware-bound unlock key and its enrolment, e.g. on sign-out. */
    fun resetDeviceKey() = Unit
}

sealed class BiometricResult {
    data object Success : BiometricResult()

    data object Cancelled : BiometricResult()

    /**
     * Authentication failed (wrong finger, etc.) or is temporarily locked.
     * Show fallback (PIN / password) instead.
     */
    data object NotAvailable : BiometricResult()

    /**
     * The hardware-bound unlock key no longer exists or no longer works, because the device's
     * biometrics changed (someone enrolled a new finger or face). Treat as a security event:
     * end the session and ask for a full sign-in.
     */
    data object KeyInvalidated : BiometricResult()

    /** Unrecoverable error during authentication. */
    data class Error(
        val message: String
    ) : BiometricResult()
}

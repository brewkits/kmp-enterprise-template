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
     * @param cryptoObject If provided, the biometric authentication will be tied to a
     *                     hardware-backed cryptographic key (required for high-security Banking).
     */
    suspend fun authenticate(
        title: String,
        subtitle: String,
        cryptoObject: Any? = null
    ): BiometricResult

    /**
     * Specialized authentication that returns a Cipher protected by the biometric.
     * Used for Decrypting session tokens only after a successful finger/face scan.
     */
    suspend fun authenticateForEncryption(
        title: String,
        subtitle: String,
        keyName: String
    ): BiometricResult
}

sealed class BiometricResult {
    data object Success : BiometricResult()

    data object Cancelled : BiometricResult()

    /**
     * Authentication failed (wrong finger, etc.) or is temporarily locked.
     * Show fallback (PIN / password) instead.
     */
    data object NotAvailable : BiometricResult()

    /** Unrecoverable error during authentication. */
    data class Error(
        val message: String
    ) : BiometricResult()
}

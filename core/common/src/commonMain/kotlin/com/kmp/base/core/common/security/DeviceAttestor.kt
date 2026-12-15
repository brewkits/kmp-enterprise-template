package com.kmp.base.core.common.security

/**
 * Platform-native device attestation — provides a cryptographic proof from the OS trust anchor
 * (Google Play Integrity on Android, App Attest on iOS) that the app binary has not been tampered
 * with and is running on an unmodified device.
 *
 * Unlike [SecurityChecker] (which does heuristic checks that can be bypassed), attestation tokens
 * are signed by Google / Apple servers and must be verified server-side.
 *
 * Usage:
 * ```kotlin
 * val attestor = DeviceAttestor()
 * when (val result = attestor.requestAttestation(serverNonce)) {
 *     is AttestationResult.Success -> sendTokenToBackend(result.token)
 *     is AttestationResult.Failure -> logWarning(result.reason)
 *     AttestationResult.Unavailable -> {} // Not supported on this device/build
 * }
 * ```
 *
 * The [nonce] should be a fresh server-provided challenge to prevent replay attacks.
 * In early rollout, a locally-generated UUID is acceptable.
 */
expect open class DeviceAttestor() {
    open suspend fun requestAttestation(nonce: String): AttestationResult
}

sealed class AttestationResult {
    data class Success(
        val token: String,
        /** App Attest key identifier (iOS only); the server needs it to verify the token. */
        val keyId: String? = null
    ) : AttestationResult()

    data class Failure(
        val reason: String
    ) : AttestationResult()

    data object Unavailable : AttestationResult()
}

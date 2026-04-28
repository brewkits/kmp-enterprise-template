package com.kmp.base.core.common.security

import kotlinx.coroutines.suspendCancellableCoroutine
import platform.DeviceCheck.DCAppAttestService
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.create
import platform.Foundation.base64EncodedStringWithOptions
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned

actual open class DeviceAttestor actual constructor() {
    @OptIn(ExperimentalForeignApi::class)
    actual open suspend fun requestAttestation(nonce: String): AttestationResult {
        val service = DCAppAttestService.sharedService
        if (!service.isSupported()) return AttestationResult.Unavailable

        return try {
            val keyId = suspendCancellableCoroutine<String?> { cont ->
                service.generateKeyWithCompletionHandler { keyId: String?, error: NSError? ->
                    cont.resume(if (error == null) keyId else null)
                }
            } ?: return AttestationResult.Failure("Key generation failed")

            val nonceData = nonce.encodeToByteArray().toNSData()

            val attestationToken = suspendCancellableCoroutine<NSData?> { cont ->
                service.attestKey(keyId, nonceData) { attestation: NSData?, error: NSError? ->
                    cont.resume(if (error == null) attestation else null)
                }
            } ?: return AttestationResult.Failure("Attestation failed")

            val tokenBase64 = attestationToken.base64EncodedStringWithOptions(0UL)

            AttestationResult.Success(tokenBase64)
        } catch (e: Exception) {
            AttestationResult.Failure(e.message ?: "Unknown error")
        }
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun ByteArray.toNSData(): NSData =
        usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = this.size.toULong())
        }
}

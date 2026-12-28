package com.kmp.base.core.common.security

import com.kmp.base.core.logger.catching
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.DeviceCheck.DCAppAttestService
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.create
import platform.Foundation.base64EncodedStringWithOptions
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import platform.CoreCrypto.CC_SHA256
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import kotlinx.cinterop.usePinned

actual open class DeviceAttestor actual constructor() {
    actual open suspend fun requestAttestation(nonce: String): AttestationResult {
        val service = DCAppAttestService.sharedService
        if (!service.isSupported()) return AttestationResult.Unavailable
        return catching {
            val keyId = generateKey(service)
            val attestation = keyId?.let { attest(service, it, nonce) }
            when {
                keyId == null -> AttestationResult.Failure("Key generation failed")
                attestation == null -> AttestationResult.Failure("Attestation failed")
                else -> AttestationResult.Success(attestation.base64EncodedStringWithOptions(0UL), keyId)
            }
        }.getOrElse { AttestationResult.Failure(it.message ?: "Unknown error") }
    }

    private suspend fun generateKey(service: DCAppAttestService): String? =
        suspendCancellableCoroutine { cont ->
            service.generateKeyWithCompletionHandler { keyId: String?, error: NSError? ->
                cont.resume(if (error == null) keyId else null)
            }
        }

    private suspend fun attest(
        service: DCAppAttestService,
        keyId: String,
        nonce: String,
    ): NSData? {
        // App Attest takes the SHA-256 of the client data, not the raw challenge.
        val nonceData = sha256(nonce.encodeToByteArray()).toNSData()
        return suspendCancellableCoroutine { cont ->
            service.attestKey(keyId, nonceData) { attestation: NSData?, error: NSError? ->
                cont.resume(if (error == null) attestation else null)
            }
        }
    }

    @OptIn(ExperimentalForeignApi::class, ExperimentalUnsignedTypes::class)
    private fun sha256(input: ByteArray): ByteArray {
        val digest = UByteArray(CC_SHA256_DIGEST_LENGTH)
        input.usePinned { data ->
            digest.usePinned { out -> CC_SHA256(data.addressOf(0), input.size.convert(), out.addressOf(0)) }
        }
        return digest.asByteArray()
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun ByteArray.toNSData(): NSData =
        usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = this.size.toULong())
        }
}

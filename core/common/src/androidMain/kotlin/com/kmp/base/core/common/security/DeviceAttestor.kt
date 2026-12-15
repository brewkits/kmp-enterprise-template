package com.kmp.base.core.common.security

import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.StandardIntegrityManager
import com.kmp.base.core.common.platform.AppContextProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Google Cloud project number for Play Integrity; the app sets it at start-up. 0 = not configured. */
object PlayIntegrityConfig {
    var cloudProjectNumber: Long = 0L
}

actual open class DeviceAttestor actual constructor() {
    actual open suspend fun requestAttestation(nonce: String): AttestationResult {
        val projectNumber = PlayIntegrityConfig.cloudProjectNumber
        return if (projectNumber == 0L) AttestationResult.Unavailable else attest(nonce, projectNumber)
    }

    private suspend fun attest(
        nonce: String,
        projectNumber: Long
    ): AttestationResult =
        try {
            val context = AppContextProvider.context
            val integrityManager = IntegrityManagerFactory.createStandard(context)

            val tokenProvider = suspendCancellableCoroutine<StandardIntegrityManager.StandardIntegrityTokenProvider?> { cont ->
                integrityManager
                    .prepareIntegrityToken(
                        StandardIntegrityManager.PrepareIntegrityTokenRequest
                            .builder()
                            .setCloudProjectNumber(projectNumber)
                            .build()
                    ).addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
            } ?: return AttestationResult.Unavailable

            val token = suspendCancellableCoroutine<String?> { cont ->
                tokenProvider
                    .request(
                        StandardIntegrityManager.StandardIntegrityTokenRequest
                            .builder()
                            .setRequestHash(nonce.take(500))
                            .build()
                    ).addOnSuccessListener { cont.resume(it.token()) }
                    .addOnFailureListener { cont.resume(null) }
            }

            if (token != null) {
                AttestationResult.Success(token)
            } else {
                AttestationResult.Failure("Play Integrity token request returned null")
            }
        } catch (e: Exception) {
            AttestationResult.Failure(e.message ?: "Unknown error")
        }
}

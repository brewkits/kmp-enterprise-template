package com.kmp.base.core.common.security

import com.kmp.base.core.logger.catching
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
        catching {
            val tokenProvider = tokenProvider(projectNumber)
            val token = tokenProvider?.let { requestToken(it, nonce) }
            when {
                tokenProvider == null -> AttestationResult.Unavailable
                token == null -> AttestationResult.Failure("Play Integrity token request returned null")
                else -> AttestationResult.Success(token)
            }
        }.getOrElse { AttestationResult.Failure(it.message ?: "Unknown error") }

    private suspend fun tokenProvider(projectNumber: Long): StandardIntegrityManager.StandardIntegrityTokenProvider? {
        val request = StandardIntegrityManager.PrepareIntegrityTokenRequest
            .builder()
            .setCloudProjectNumber(projectNumber)
            .build()
        return suspendCancellableCoroutine { cont ->
            IntegrityManagerFactory
                .createStandard(AppContextProvider.context)
                .prepareIntegrityToken(request)
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        }
    }

    private suspend fun requestToken(
        provider: StandardIntegrityManager.StandardIntegrityTokenProvider,
        nonce: String,
    ): String? {
        val request = StandardIntegrityManager.StandardIntegrityTokenRequest
            .builder()
            .setRequestHash(nonce.take(MAX_REQUEST_HASH))
            .build()
        return suspendCancellableCoroutine { cont ->
            provider
                .request(request)
                .addOnSuccessListener { cont.resume(it.token()) }
                .addOnFailureListener { cont.resume(null) }
        }
    }

    private companion object {
        /** Play Integrity's limit on the request hash. */
        const val MAX_REQUEST_HASH = 500
    }
}

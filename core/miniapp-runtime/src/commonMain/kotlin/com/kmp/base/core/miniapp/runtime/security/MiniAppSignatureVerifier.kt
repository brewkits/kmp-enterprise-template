package com.kmp.base.core.miniapp.runtime.security

import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.logger.AppLogger
import com.kmp.base.core.network.AppFlavor
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.RSA
import dev.whyoleg.cryptography.algorithms.SHA256
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Interface representing the signature verification engine for Mini-Apps.
 */
public interface MiniAppSignatureVerifier {
    /**
     * Verifies the cryptographic signature of the Mini-App manifest.
     * Returns true if signature is valid, false otherwise.
     */
    public suspend fun verify(manifest: MiniAppManifest): Boolean
}

/**
 * Implementation of [MiniAppSignatureVerifier] for the Super-App.
 * Ensures the bundle originates from a trusted publisher.
 */
@OptIn(ExperimentalEncodingApi::class)
public class MiniAppSignatureVerifierImpl(
    private val flavor: AppFlavor,
    private val publicKeyDerBase64: String = DEFAULT_PUBLIC_KEY,
    /**
     * Whether the test-signature bypass strings are honoured. Must be true only for debuggable
     * builds: keying this off [flavor] alone is not enough, because a *release* build can still be
     * assembled with `APP_ENV=demo`, which would leave the bypass live in a shipped binary.
     */
    private val allowDemoBypass: Boolean = false
) : MiniAppSignatureVerifier {
    public companion object {
        // 2048-bit RSA Public Key in DER format (Base64 encoded)
        // In production, this matches the publisher certificate key.
        public const val DEFAULT_PUBLIC_KEY: String =
            "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAz6lS2jKxlYI5vT7W6zUeBwYFkCfe" +
                "wOG2Jl7QU3hywNmDUHx1bKdrFFCNW5tEj0JNAi/AeN3+O3Y6FVGNLkdrB3tMbQBYceg4ejOh" +
                "5cO+0gP2B8qSCVeuMaBwape8J0zS5TkEb1n3GuZYEDl0h+cL9fvgOok39FzZx1hvpPaXHQ=="
    }

    override suspend fun verify(manifest: MiniAppManifest): Boolean {
        val appId = manifest.id
        val signature = manifest.signature

        if (signature.isEmpty()) {
            AppLogger.e("MiniAppSecurity", "Launch blocked: Mini-App $appId is unsigned.")
            return false
        }

        // ── DEMO BYPASS / BACKWARD COMPATIBILITY ──────────────────────────────────
        // Allows testing without generating new signatures for local development.
        // Only honored when [allowDemoBypass] (debug builds) and never in PRODUCTION/STAGING —
        // those bypass strings are extractable from the shipped binary and must not skip real
        // verification there.
        val bypassAllowed = allowDemoBypass && flavor != AppFlavor.PRODUCTION && flavor != AppFlavor.STAGING
        val isBypassSignature = signature == "valid_sig_$appId" || signature == "mock_production_signed"
        if (bypassAllowed && isBypassSignature) {
            AppLogger.i("MiniAppSecurity", "Mini-App $appId signature bypass verified (Demo Mode).")
            return true
        }

        // ── REAL RSA CRYPTOGRAPHIC SIGNATURE VERIFICATION ────────────────────────
        return try {
            val provider = CryptographyProvider.Default
            val rsa = provider.get(RSA.PSS)
            val derBytes = Base64.Default.decode(publicKeyDerBase64.trim())
            val key = rsa.publicKeyDecoder(SHA256).decodeFromByteArray(RSA.PublicKey.Format.DER, derBytes)
            val signatureBytes = Base64.Default.decode(signature)
            val payload = "${manifest.id}:${manifest.name}:${manifest.version}:${manifest.entryDeepLink}".encodeToByteArray()

            val isValid = key.signatureVerifier().tryVerifySignature(payload, signatureBytes)
            if (isValid) {
                AppLogger.i("MiniAppSecurity", "Mini-App $appId RSA signature verified successfully.")
                true
            } else {
                AppLogger.e("MiniAppSecurity", "Launch blocked: Mini-App $appId has an invalid RSA signature.")
                false
            }
        } catch (e: Exception) {
            AppLogger.e("MiniAppSecurity", "Asymmetric verification failed for Mini-App $appId: ${e.message}", e)
            false
        }
    }
}

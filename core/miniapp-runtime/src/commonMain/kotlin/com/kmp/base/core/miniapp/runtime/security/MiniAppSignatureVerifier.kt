package com.kmp.base.core.miniapp.runtime.security

import com.kmp.base.core.logger.catching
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
    private val publicKeyDerBase64: String? = null,
    /**
     * Whether the test-signature bypass strings are honoured. Must be true only for debuggable
     * builds: keying this off [flavor] alone is not enough, because a *release* build can still be
     * assembled with `APP_ENV=demo`, which would leave the bypass live in a shipped binary.
     */
    private val allowDemoBypass: Boolean = false
) : MiniAppSignatureVerifier {
    public companion object {
        /** First line of the signed payload; bumped whenever its layout changes. */
        public const val PAYLOAD_VERSION_LINE: String = "KMP-MINIAPP-MANIFEST-V2"

        /**
         * The bytes a publisher signs (RSA-PSS, SHA-256). Layout, UTF-8, every line ending in `\n`:
         * ```
         * KMP-MINIAPP-MANIFEST-V2
         * <len>:<id>
         * <len>:<name>
         * <len>:<version>
         * <len>:<iconUrl, "" when absent>
         * <len>:<entryDeepLink>
         * <number of permissions>
         * <len>:<permission>        (one line each, sorted)
         * ```
         * `<len>` is the UTF-8 byte length of the value, so no value can be confused with the
         * next one whatever characters it contains. Version 1 joined the fields with ":" and the
         * permissions with ",", so a name containing ":" or a permission containing "," could
         * shift the boundaries, and it did not cover the icon.
         *
         * The permissions are part of it, so a tampered manifest cannot grant itself more than
         * was signed. Contract: doc/backend/MINIAPP_SIGNING.md.
         */
        public fun signedPayload(manifest: MiniAppManifest): ByteArray {
            fun field(value: String) = "${value.encodeToByteArray().size}:$value\n"
            val permissions = manifest.requiredPermissions.sorted()
            return buildString {
                append(PAYLOAD_VERSION_LINE).append('\n')
                append(field(manifest.id))
                append(field(manifest.name))
                append(field(manifest.version))
                append(field(manifest.iconUrl.orEmpty()))
                append(field(manifest.entryDeepLink))
                append(permissions.size).append('\n')
                permissions.forEach { append(field(it)) }
            }.encodeToByteArray()
        }
    }

    override suspend fun verify(manifest: MiniAppManifest): Boolean {
        val appId = manifest.id
        val publicKey = publicKeyDerBase64
        return when {
            manifest.signature.isEmpty() -> {
                AppLogger.e("MiniAppSecurity", "Launch blocked: Mini-App $appId is unsigned.")
                false
            }

            isDemoBypass(manifest) -> {
                AppLogger.i("MiniAppSecurity", "Mini-App $appId signature bypass verified (Demo Mode).")
                true
            }

            publicKey.isNullOrBlank() -> {
                AppLogger.e("MiniAppSecurity", "Launch blocked: no publisher key is configured (miniapp.publicKey).")
                false
            }

            else -> {
                hasValidSignature(manifest, publicKey)
            }
        }
    }

    /**
     * Allows testing without generating new signatures for local development. Only honored when
     * [allowDemoBypass] (debug builds) and never in PRODUCTION/STAGING — those bypass strings are
     * extractable from the shipped binary and must not skip real verification there.
     */
    private fun isDemoBypass(manifest: MiniAppManifest): Boolean {
        val bypassAllowed = allowDemoBypass && flavor != AppFlavor.PRODUCTION && flavor != AppFlavor.STAGING
        return bypassAllowed && manifest.signature in setOf("valid_sig_${manifest.id}", "mock_production_signed")
    }

    /** Real RSA-PSS verification. Anything malformed (key, Base64, signature) means not valid. */
    private suspend fun hasValidSignature(
        manifest: MiniAppManifest,
        publicKey: String,
    ): Boolean {
        val verdict = catching {
            val der = Base64.Default.decode(publicKey.trim())
            val key = CryptographyProvider.Default
                .get(RSA.PSS)
                .publicKeyDecoder(SHA256)
                .decodeFromByteArray(RSA.PublicKey.Format.DER, der)
            val signature = Base64.Default.decode(manifest.signature)
            key.signatureVerifier().tryVerifySignature(signedPayload(manifest), signature)
        }
        verdict.onFailure { AppLogger.e("MiniAppSecurity", "Verification failed for Mini-App ${manifest.id}", it) }
        val isValid = verdict.getOrDefault(false)
        if (isValid) {
            AppLogger.i("MiniAppSecurity", "Mini-App ${manifest.id} RSA signature verified successfully.")
        } else {
            AppLogger.e("MiniAppSecurity", "Launch blocked: Mini-App ${manifest.id} has an invalid RSA signature.")
        }
        return isValid
    }
}

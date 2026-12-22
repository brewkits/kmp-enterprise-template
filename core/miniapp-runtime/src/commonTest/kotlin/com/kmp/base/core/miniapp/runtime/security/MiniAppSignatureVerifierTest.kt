package com.kmp.base.core.miniapp.runtime.security

import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.network.AppFlavor
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.RSA
import dev.whyoleg.cryptography.algorithms.SHA256
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalEncodingApi::class)
public class MiniAppSignatureVerifierTest {
    @Test
    public fun testDemoBypassSignature(): Unit =
        runTest {
            val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.DEMO, allowDemoBypass = true)

            val manifestBypass1 = MiniAppManifest(
                id = "test-app",
                name = "Test",
                version = "1.0",
                entryDeepLink = "kmpbase://miniapp/test",
                signature = "valid_sig_test-app"
            )
            assertTrue(verifier.verify(manifestBypass1))

            val manifestBypass2 = MiniAppManifest(
                id = "test-app",
                name = "Test",
                version = "1.0",
                entryDeepLink = "kmpbase://miniapp/test",
                signature = "mock_production_signed"
            )
            assertTrue(verifier.verify(manifestBypass2))
        }

    @Test
    public fun testBypassRejectedWhenNotDebugEvenInDemoFlavor(): Unit =
        runTest {
            // A release binary assembled with APP_ENV=demo must not honour the test signatures.
            val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.DEMO, allowDemoBypass = false)

            val manifest = MiniAppManifest(
                id = "test-app",
                name = "Test",
                version = "1.0",
                entryDeepLink = "kmpbase://miniapp/test",
                signature = "valid_sig_test-app"
            )
            assertFalse(verifier.verify(manifest))
        }

    @Test
    public fun testBypassSignatureRejectedInProduction(): Unit =
        runTest {
            val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.PRODUCTION)

            val manifestBypass = MiniAppManifest(
                id = "test-app",
                name = "Test",
                version = "1.0",
                entryDeepLink = "kmpbase://miniapp/test",
                signature = "mock_production_signed"
            )
            assertFalse(verifier.verify(manifestBypass))
        }

    @Test
    public fun testBypassSignatureRejectedInStaging(): Unit =
        runTest {
            val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.STAGING)

            val manifestBypass = MiniAppManifest(
                id = "test-app",
                name = "Test",
                version = "1.0",
                entryDeepLink = "kmpbase://miniapp/test",
                signature = "valid_sig_test-app"
            )
            assertFalse(verifier.verify(manifestBypass))
        }

    @Test
    public fun testEmptySignatureFails(): Unit =
        runTest {
            val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.PRODUCTION)
            val manifest = MiniAppManifest(
                id = "test-app",
                name = "Test",
                version = "1.0",
                entryDeepLink = "kmpbase://miniapp/test",
                signature = ""
            )
            assertFalse(verifier.verify(manifest))
        }

    @Test
    public fun testInvalidRsaSignatureFails(): Unit =
        runTest {
            val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.PRODUCTION)
            val manifest = MiniAppManifest(
                id = "test-app",
                name = "Test",
                version = "1.0",
                entryDeepLink = "kmpbase://miniapp/test",
                signature = "dGhpcyBpcyBhIGZha2Ugc2lnbmF0dXJl" // base64 for "this is a fake signature"
            )
            assertFalse(verifier.verify(manifest))
        }

    @Test
    public fun testRealRsaSignatureVerification(): Unit =
        runTest {
            val provider = CryptographyProvider.Default
            val rsa = provider.get(RSA.PSS)

            // Generate test keypair
            val keyPair = rsa.keyPairGenerator().generateKey()
            val publicKeyDer = keyPair.publicKey.encodeToByteArray(RSA.PublicKey.Format.DER)
            val publicKeyBase64 = Base64.Default.encode(publicKeyDer)

            val privateKeyDer = keyPair.privateKey.encodeToByteArray(RSA.PrivateKey.Format.DER)
            val privateKey = rsa.privateKeyDecoder(SHA256).decodeFromByteArray(RSA.PrivateKey.Format.DER, privateKeyDer)

            val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.PRODUCTION, publicKeyDerBase64 = publicKeyBase64)

            val manifest = MiniAppManifest(
                id = "crypto-test-app",
                name = "Crypto Test",
                version = "2.3.1",
                entryDeepLink = "kmpbase://miniapp/cryptotest",
                signature = ""
            )

            // Sign the payload
            val payload = MiniAppSignatureVerifierImpl.signedPayload(manifest)
            val signer = privateKey.signatureGenerator()
            val signatureBytes = signer.generateSignature(payload)
            val signatureBase64 = Base64.Default.encode(signatureBytes)

            // Verify with the signed manifest
            val signedManifest = manifest.copy(signature = signatureBase64)
            assertTrue(verifier.verify(signedManifest))

            // Tamper with name to verify integrity check fails
            val escalated = signedManifest.copy(requiredPermissions = listOf("android.permission.CAMERA"))
            assertFalse(verifier.verify(escalated), "permissions must be covered by the signature")
            val keyless = MiniAppSignatureVerifierImpl(flavor = AppFlavor.PRODUCTION)
            assertFalse(keyless.verify(signedManifest), "no configured key must fail closed")

            val tamperedManifest = signedManifest.copy(name = "Tampered Name")
            assertFalse(verifier.verify(tamperedManifest))
        }

    @Test
    public fun signedPayloadMatchesTheDocumentedLayout() {
        val manifest = MiniAppManifest(
            id = "booking",
            name = "Đặt chỗ",
            version = "1.2.0",
            entryDeepLink = "kmpbase://miniapp/booking",
            requiredPermissions = listOf("location", "camera")
        )

        val expected = "KMP-MINIAPP-MANIFEST-V2\n7:booking\n12:Đặt chỗ\n5:1.2.0\n0:\n" +
            "25:kmpbase://miniapp/booking\n2\n6:camera\n8:location\n"
        kotlin.test.assertEquals(expected, MiniAppSignatureVerifierImpl.signedPayload(manifest).decodeToString())
    }

    @Test
    public fun fieldBoundariesCannotShift() {
        val base = MiniAppManifest(id = "a", name = "b:c", version = "1", entryDeepLink = "x")
        val shifted = MiniAppManifest(id = "a:b", name = "c", version = "1", entryDeepLink = "x")
        val onePermission = base.copy(requiredPermissions = listOf("p,q"))
        val twoPermissions = base.copy(requiredPermissions = listOf("p", "q"))

        fun payload(m: MiniAppManifest) = MiniAppSignatureVerifierImpl.signedPayload(m)

        assertFalse(payload(base).contentEquals(payload(shifted)))
        assertFalse(payload(onePermission).contentEquals(payload(twoPermissions)))
    }

    @Test
    public fun iconUrlIsCovered() {
        val base = MiniAppManifest(
            id = "a",
            name = "b",
            version = "1",
            entryDeepLink = "x",
            iconUrl = "https://cdn/a.png"
        )
        val swapped = base.copy(iconUrl = "https://evil/a.png")

        val original = MiniAppSignatureVerifierImpl.signedPayload(base)
        assertFalse(original.contentEquals(MiniAppSignatureVerifierImpl.signedPayload(swapped)))
    }
}

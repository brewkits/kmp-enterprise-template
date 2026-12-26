package com.kmp.base.core.miniapp.runtime.security

import com.kmp.base.core.miniapp.api.MiniAppManifest
import com.kmp.base.core.network.AppFlavor
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals

/**
 * The signed payload is what a publisher's signature covers, so two different manifests must
 * never produce the same bytes (or a signature for one would validate the other), and no
 * signature a tamperer can type may pass in a release build.
 */
class ManifestSignatureFuzzTest {
    private val alphabet = ":,\n0123456789abc\u00e9\u4e2d "

    private fun field(random: Random): String {
        val length = random.nextInt(0, MAX_FIELD)
        return buildString { repeat(length) { append(alphabet[random.nextInt(alphabet.length)]) } }
    }

    private fun manifest(random: Random) =
        MiniAppManifest(
            id = field(random),
            name = field(random),
            version = field(random),
            iconUrl = field(random).ifEmpty { null },
            entryDeepLink = field(random),
            requiredPermissions = List(random.nextInt(0, 3)) { field(random) },
        )

    @Test
    fun differentManifestsNeverShareASignedPayload() {
        val random = Random(99)
        repeat(20_000) {
            val a = manifest(random)
            val b = manifest(random)

            if (signedIdentity(a) != signedIdentity(b)) {
                assertNotEquals(
                    MiniAppSignatureVerifierImpl.signedPayload(a).toList(),
                    MiniAppSignatureVerifierImpl.signedPayload(b).toList(),
                    "collision between $a and $b",
                )
            }
        }
    }

    @Test
    fun noTypedSignaturePassesInARelease() =
        runTest {
            val verifier = MiniAppSignatureVerifierImpl(flavor = AppFlavor.PRODUCTION, allowDemoBypass = false)
            val random = Random(5)
            val base = MiniAppManifest("booking", "Booking", "1.0.0", entryDeepLink = "kmpbase://miniapp/booking")
            val guesses = listOf("valid_sig_booking", "mock_production_signed", "", "AAAA", "====", "%%%") +
                List(2_000) { field(random) + random.nextLong().toString(RADIX) }
            for (signature in guesses) {
                assertFalse(verifier.verify(base.copy(signature = signature)), "accepted '$signature'")
            }
        }

    // What the signature covers: the icon as "" when absent, permissions in sorted order.
    private fun signedIdentity(manifest: MiniAppManifest): MiniAppManifest =
        manifest.copy(
            iconUrl = manifest.iconUrl.orEmpty(),
            requiredPermissions = manifest.requiredPermissions.sorted(),
        )

    private companion object {
        const val RADIX = 36
        const val MAX_FIELD = 8
    }
}

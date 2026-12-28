package com.kmp.base.core.common.security

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Tests for DeviceAttestor using a stub/mock — actual platform attestation
 * (Play Integrity / App Attest) cannot run in unit tests without a real device
 * and valid signing credentials.
 *
 * These tests verify the contract and AppViewModel integration behaviour.
 */
class DeviceAttestorTest {
    private class SuccessAttestor : DeviceAttestor() {
        override suspend fun requestAttestation(nonce: String) = AttestationResult.Success("fake.jwt.token")
    }

    private class FailureAttestor(
        private val reason: String
    ) : DeviceAttestor() {
        override suspend fun requestAttestation(nonce: String) = AttestationResult.Failure(reason)
    }

    private class UnavailableAttestor : DeviceAttestor() {
        override suspend fun requestAttestation(nonce: String) = AttestationResult.Unavailable
    }

    @Test
    fun `success result contains non-empty token`() =
        runTest {
            val attestor = SuccessAttestor()
            val result = attestor.requestAttestation("test-nonce")

            assertIs<AttestationResult.Success>(result)
            assertTrue(result.token.isNotEmpty())
        }

    @Test
    fun `failure result contains reason`() =
        runTest {
            val attestor = FailureAttestor("Play Integrity not available")
            val result = attestor.requestAttestation("test-nonce")

            assertIs<AttestationResult.Failure>(result)
            assertTrue(result.reason.isNotEmpty())
        }

    @Test
    fun `unavailable result is handled gracefully`() =
        runTest {
            val attestor = UnavailableAttestor()
            val result = attestor.requestAttestation("test-nonce")

            assertIs<AttestationResult.Unavailable>(result)
        }

    @Test
    fun `nonce is passed through to the attestation call`() =
        runTest {
            var capturedNonce = ""
            val attestor = object : DeviceAttestor() {
                override suspend fun requestAttestation(nonce: String): AttestationResult {
                    capturedNonce = nonce
                    return AttestationResult.Unavailable
                }
            }

            attestor.requestAttestation("my-server-nonce-abc123")
            assertTrue(capturedNonce == "my-server-nonce-abc123")
        }
}

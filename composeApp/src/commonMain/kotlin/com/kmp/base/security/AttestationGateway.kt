package com.kmp.base.security

/**
 * Server side of device attestation. A token is worthless until a server has checked it with
 * Google or Apple, against a challenge that server issued.
 */
interface AttestationGateway {
    /** A fresh single-use challenge, or null when the server cannot be reached. */
    suspend fun challenge(): String?

    /** @return true if the server accepted the token. */
    suspend fun verify(
        nonce: String,
        token: String,
        keyId: String?
    ): Boolean
}

package com.kmp.base.core.common.util

import kotlin.io.encoding.Base64

private const val NONCE_BYTES = 32

/** Generates a URL-safe Base64 nonce (32 random bytes → 43 chars, unpadded) for an attestation challenge. */
fun generateNonce(): String {
    val encoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
    return encoder.encode(generateSecureRandomBytes(NONCE_BYTES))
}

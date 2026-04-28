package com.kmp.base.core.common.util

/** Generates a URL-safe Base64 nonce (32 random bytes → 44 chars) for use as an attestation challenge. */
fun generateNonce(): String {
    val bytes = generateSecureRandomBytes(32)
    return bytes.encodeToBase64UrlSafe()
}

private fun ByteArray.encodeToBase64UrlSafe(): String {
    val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    val sb = StringBuilder()
    var i = 0
    while (i < size) {
        val b0 = get(i).toInt() and 0xFF
        val b1 = if (i + 1 < size) get(i + 1).toInt() and 0xFF else 0
        val b2 = if (i + 2 < size) get(i + 2).toInt() and 0xFF else 0
        sb.append(chars[(b0 shr 2)])
        sb.append(chars[((b0 and 0x3) shl 4) or (b1 shr 4)])
        if (i + 1 < size) sb.append(chars[((b1 and 0xF) shl 2) or (b2 shr 6)])
        if (i + 2 < size) sb.append(chars[b2 and 0x3F])
        i += 3
    }
    return sb.toString()
}

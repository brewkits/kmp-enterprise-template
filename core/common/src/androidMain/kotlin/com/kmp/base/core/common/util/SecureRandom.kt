package com.kmp.base.core.common.util

actual fun generateSecureRandomBytes(size: Int): ByteArray {
    val bytes = ByteArray(size)
    java.security.SecureRandom().nextBytes(bytes)
    return bytes
}

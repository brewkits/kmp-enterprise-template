package com.kmp.base.core.common.util

/**
 * Generates cryptographically secure random bytes using the platform's CSPRNG.
 * Android: java.security.SecureRandom
 * iOS: Security.SecRandomCopyBytes
 */
expect fun generateSecureRandomBytes(size: Int): ByteArray

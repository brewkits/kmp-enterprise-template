package com.kmp.base.core.common.util

actual fun generateSecureRandomBytes(size: Int): ByteArray = ByteArray(size).also { java.security.SecureRandom().nextBytes(it) }

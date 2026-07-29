package com.kmp.base.core.network.security

import java.security.SecureRandom

actual fun fillSecureRandom(bytes: ByteArray) {
    SecureRandom().nextBytes(bytes)
}

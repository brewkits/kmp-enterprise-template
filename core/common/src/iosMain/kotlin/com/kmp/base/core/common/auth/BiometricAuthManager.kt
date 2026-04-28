package com.kmp.base.core.common.auth

class IosBiometricAuthManager : BiometricAuthManager {
    override suspend fun isAvailable(): Boolean = false

    override suspend fun authenticate(
        title: String,
        subtitle: String,
        cryptoObject: Any?
    ): BiometricResult = BiometricResult.NotAvailable

    override suspend fun authenticateForEncryption(
        title: String,
        subtitle: String,
        keyName: String
    ): BiometricResult = BiometricResult.NotAvailable
}

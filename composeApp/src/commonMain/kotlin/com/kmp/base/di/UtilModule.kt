package com.kmp.base.di

import org.koin.dsl.module
import com.kmp.base.core.common.util.ValidateUtil
import kotlinx.serialization.json.Json

import com.kmp.base.core.common.security.EncryptionKeyProvider
import com.kmp.base.core.storage.SecureEncryptionKeyProvider
import com.kmp.base.core.storage.AesCrypto
import com.kmp.base.core.storage.getPlatformAesCrypto

val utilModule = module {
    single { ValidateUtil }

    // SEC: Use SecureEncryptionKeyProvider — generates a CSPRNG 256-bit key stored in
    // platform-native secure storage (Android Keystore / iOS Keychain).
    // Never use a hardcoded key in production.
    single<EncryptionKeyProvider> { SecureEncryptionKeyProvider(get()) }

    single<AesCrypto> { getPlatformAesCrypto(get()) }

    single {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            encodeDefaults = true
            prettyPrint = false
            coerceInputValues = true
            allowSpecialFloatingPointValues = true
            useArrayPolymorphism = false
        }
    }
}

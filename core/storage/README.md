# Core Storage & Security Module

## Overview
This module manages persistent data using two strategies:
1. **Local Storage**: For general settings and preferences (K-Vault).
2. **Encrypted Storage**: For sensitive data using platform-native AES-256 (CommonCrypto on iOS, Jetpack Security on Android).

## Secure Memo & AES Encryption
The `AesCrypto` interface provides a shared bridge to native hardware-backed encryption.

### Implementation Details:
- **Android**: Uses `EncryptedSharedPreferences` and `MasterKeys` for key management.
- **iOS**: Uses `CommonCrypto` with **AES-256-CBC** and PKCS7 padding.
- **Key Management**: Keys are handled via `EncryptionKeyProvider`, which should ideally fetch keys from the Secure Enclave or KeyStore.

### Usage:
```kotlin
val aes: AesCrypto = get() // Injected via Koin
val secret = "Super secret data"
val encrypted = aes.encrypt(secret) // Returns Base64 string
val decrypted = aes.decrypt(encrypted)
```

## Local Storage (K-Vault)
We use `KVault` for cross-platform Key-Value storage.
- **Location**: `LocalStorage.kt`
- **Standard Keys**: Defined in `StorageKeys.kt` to prevent hardcoded string errors.

## Room Database (Offline-First)
The module provides the foundation for Room KMP.
- Features should define their own DAOs and Entities.
- The `AppDatabase` should be instantiated at the `composeApp` level to link all feature tables.

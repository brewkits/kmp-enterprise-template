# Core Storage & Security Module

## Overview
This module exposes key-value storage through KVault and shared AES-GCM encryption through the
project's `AesCrypto` API. Verify platform-specific key handling in the current source before
using this module for a security-sensitive workload.

## Secure Memo & AES Encryption
The `AesCrypto` interface provides a shared encryption API. Do not assume that encryption keys
are hardware-backed merely because platform secure storage is used.

### Implementation Details:
- **Android and iOS**: Use the `dev.whyoleg.cryptography` provider for AES-GCM operations.
- **Key Management**: `EncryptionKeyProvider` persists and derives keys using platform secure
  storage. Review its implementation and platform limitations before making security claims.

### Usage:
```kotlin
val aes: AesCrypto = get() // Injected via Koin
val secret = "example secret"
val encrypted = aes.encrypt(secret) // Returns Base64 string
val decrypted = aes.decrypt(encrypted)
```

## Local Storage (K-Vault)
The module uses `KVault` for cross-platform key-value storage.
- **Location**: `LocalStorage.kt`
- **Standard Keys**: Defined in `StorageKeys.kt` to prevent hardcoded string errors.

## Room Database (Offline-First)
The module provides the foundation for Room KMP.
- Features should define their own DAOs and Entities.
- The `AppDatabase` should be instantiated at the `composeApp` level to link all feature tables.

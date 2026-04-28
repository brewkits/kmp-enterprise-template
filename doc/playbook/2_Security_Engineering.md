# Playbook 2: Native-Bridge Security (AES-256)

## Overview
Generic KMP security libraries often have overhead or weak implementations. Our approach uses **Platform-Native hardware-backed security**.

## Technical Strategy
- **Android**: Leverages **Jetpack Security (EncryptedSharedPreferences / KeyStore)**. 
- **iOS**: Integrates directly with **Apple CommonCrypto (AES-256-CBC)**.
- **The Bridge**: Using `expect/actual` pattern to abstract native implementations while providing a single `AesCrypto` interface.

## Why this is Alpha-Grade
1. **Compliance Ready**: Meets strict requirements for Data-at-Rest encryption.
2. **Performance**: Native implementation is significantly faster than any pure-Kotlin/JS crypto implementation.
3. **Hardened**: Keys are never exposed to plain-text logcat or shared between platform-specific implementations.

---
*Key implementation: `IosAesCrypto` & `AndroidAesCrypto` in `:core:storage`.*

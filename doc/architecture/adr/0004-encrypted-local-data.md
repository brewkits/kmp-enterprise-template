# 4. Local data is encrypted, keys live in platform keystores

Status: Accepted

## Context

A fintech app keeps sessions, profiles and money on the device. A stolen or backed-up device must not expose them.

## Decision

The Room database is SQLCipher-encrypted on both platforms with a 256-bit key held in the Android Keystore / iOS Keychain. Secrets use Keystore-backed AES-GCM on Android and Keychain items on iOS with `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`. Sign-out clears tokens, user data, the outbox, cache metadata and the wallet copy.

## Consequences

Background work can read the session while the screen is locked, and secrets never travel to another device through a backup. Losing the keystore entry makes the database unreadable; it is then recreated rather than left half-open.

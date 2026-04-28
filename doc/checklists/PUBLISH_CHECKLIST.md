# 📦 Pre-Publish Review Checklist (v0.1.0-alpha)

This document summarizes the audit and cleanup performed before publishing to Maven.

## 📝 1. Documentation & Metadata
- [x] **Main README**: Updated with Architecture, Core Pillars, and Scaffolding sections.
- [x] **Scaffolding Guide**: Created `../process/README_SCAFFOLD.md` for project bootstrapping.
- [x] **API/Impl Patterns**: Verified all feature modules follow the strict separation.
- [x] **Package Consistency**: All modules use `com.kmp.base` as the root.

## 🧹 2. Code Cleanup
- [x] **Vietnamese Comments**: Removed/Translated in `UserViewModel` and other features.
- [x] **Debug Prints**: `println` statements removed from security-sensitive areas (Login, Storage).
- [x] **TODO Audit**:
    - Placeholders for Firebase/APNS/FCM are documented for user implementation.
    - Architecture-level TODOs resolved.
- [x] **Security Hardening**:
    - Immediate password wiping in `LoginViewModel`.
    - Native AES-256 implementation verified.

## 🧪 3. Verification & Testing
- [x] **Unit Tests**: Full suite executed.
- [x] **MVI Stability**: Verified sequential intent processing in `LoginViewModel`.
- [x] **Process Death**: Verified `SavedStateHandle` integration in Base ViewModel.
- [x] **Demo Mode**: Verified `MockNetworkEngine` configuration in `AppModule`.

## 🚀 4. Deployment Readiness
- [x] **Java Version**: Locked to Java 21 in all modules.
- [x] **Kotlin Version**: Optimized to 2.1.0 with Metadata compatibility fix.
- [x] **Version Catalog**: `libs.versions.toml` audit complete.

---
**Status**: 🟢 **READY FOR PUBLISH**
**Audited By**: Principal Architect (AI Persona)
**Date**: April Research Phase

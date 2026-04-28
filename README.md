# KMP Beta Stabilization Base

[![Kotlin](https://img.shields.io/badge/kotlin-2.1.10-blue.svg?logo=kotlin)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.7.3-blue.svg)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![Status](https://img.shields.io/badge/Status-Beta-green.svg)]()

## 📝 Overview
This is a **Kotlin Multiplatform (KMP)** base currently in **Beta Phase**. It provides an industrial-grade foundation for modern mobile architecture, focusing on performance, modularization, and production-ready security patterns across Android and iOS.

> 🚀 **Note:** This project has completed its core research phase and is now stable (v0.5.0-beta). 

---

## 🏗 1. Core Architecture (Beta)

The project follows a **Feature-First Modularization** approach combined with a custom **Sequential MVI** pattern.

- **Strict API/Impl Separation**: Enforced clean boundaries for optimized build performance.
- **Industrial MVI**: State consistency via buffered intents with built-in watchdog and leak detection.
- **Mini-App Sandbox**: Support for modular, isolated mini-applications with secure resource management.

---

## 🛠 2. Technical Stack

- **UI**: Compose Multiplatform (1.7.3)
- **DI**: Koin (4.0.1)
- **Networking**: Ktor (3.0.3) with WebSocket support
- **Database**: Room KMP (2.7.0)
- **Security**: Google Play Integrity & Apple App Attest integrated
- **Performance**: Built-in real-time FPS monitoring and Leak Canary system

---

## 📂 3. Module Structure

- `:composeApp`: Main entry point (Android/iOS application logic).
- `:core`: Infrastructure research modules (Network, Storage, UI, Database).
- `:feature`: Domain-specific business logic research.

---

## 🚀 4. Development & Scaffolding

This project includes experimental scaffolding tools:
- **Feature Factory**: Generate API/Impl modules with full MVI, Repository, and DI boilerplate.

👉 See [README_SCAFFOLD.md](./doc/process/README_SCAFFOLD.md) for full documentation.

---

## 📱 iOS Integration (Beta)

Optimized Swift interop and platform excellence:
- **SKIE Integration**: Kotlin `suspend` functions conversion to Swift `Async/Await`.
- **Memory Safety**: Automated `NativeCancellable` tracking to prevent scope leaks.
- **Performance**: Native Skia warmup and Background Sync integration.

---

## 📚 Documentation Index

- [Architecture Research](./doc/architecture/ARCHITECTURE.md)
- [MVI Implementation Details](./doc/playbook/1_MVI_Architecture.md)
- [Advanced Hardening & Profiling](./doc/architecture/ADVANCED_HARDENING_AND_PROFILING.md)
- [Quick Reference](./doc/QUICK_REFERENCE.md)

---

**Status:** ✅ Beta | **Updated:** May 2026

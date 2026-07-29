# KMP Industrial Base (Gold)

[![Kotlin](https://img.shields.io/badge/kotlin-2.1.10-blue.svg?logo=kotlin)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.7.3-blue.svg)](https://www.jetbrains.com/lp/compose-multiplatform/)
[![Status](https://img.shields.io/badge/Status-Production%20Ready-green.svg)]()

## 📝 Overview
This is an **Industrial-Grade Kotlin Multiplatform (KMP)** base. It provides a gold-standard foundation for modern mobile architecture, focusing on performance, modularization, proactive observability, and production-ready security patterns across Android and iOS.

> 🚀 **Note:** This project is production-ready (v1.0.0-GOLD).

---

## 🏗 1. Core Architecture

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

---

## 📡 3. Proactive Observability & Telemetry (Industrial-Grade)

The base is built with "Prevention over Cure" in mind, featuring self-monitoring capabilities:

- **Jank Detection (Slow Intent Monitor)**: Automatically flags heavy state transitions exceeding the 16ms frame budget, guiding developers to use Isolates/compute().
- **Memory Bloat Prevention (State Size Reporter)**: Triggers warnings when UI states exceed safe serialization limits (e.g., 10KB), enforcing pagination for massive data.
- **Memory Leak Watchdog (LeakTracker)**: Uses modern Garbage Collection hooks (Finalizer & WeakReference) to definitively catch unused objects (like ViewModels/Cubits) that refuse to die.
- **Security-First Logging**: All logs are automatically sanitized, masking sensitive PII (JWTs, API Keys, Passwords) before they ever reach the console or crash reporters.
- **Absolute Traceability**: The `AppBlocObserver` turns every state and event into a trace timeline, cutting debugging time significantly.

---

## 📂 4. Module Structure

- `:composeApp`: Main entry point (Android/iOS application logic).
- `:core`: Infrastructure modules (Network, Storage, UI, Database, Telemetry).
- `:feature`: Domain-specific business logic.

---

## 🚀 5. Development & Scaffolding

This project includes advanced scaffolding tools:
- **Feature Factory**: Generate API/Impl modules with full MVI, Repository, and DI boilerplate.

👉 See [README_SCAFFOLD.md](./doc/process/README_SCAFFOLD.md) for full documentation.

---

## 📱 iOS Integration

Optimized Swift interop and platform excellence:
- **SKIE Integration**: Kotlin `suspend` functions conversion to Swift `Async/Await`.
- **Memory Safety**: Automated `NativeCancellable` tracking to prevent scope leaks.
- **Performance**: Native Skia warmup and Background Sync integration.

---

## 🎓 6. New Developer Onboarding Guide

To maintain our **Zero-copy** and **Industrial-grade** standards, all new engineers **MUST** complete the following before writing code:

1. **Read Core Memory Rules**: Review the [PROJECT_AUDIT_REPORT_2026_07.md](./doc/reviews/PROJECT_AUDIT_REPORT_2026_07.md) to understand strict rules regarding `CancellationException`, `@Volatile` vs `atomicfu`, and Mini-App scoping.
2. **Use the CLI Generator**: **NEVER** manually create modules. Always use the scaffolding script to generate standard API/Impl modules:
   ```bash
   ./scripts/make_feature.sh <feature_name>
   ```
   This automatically wires Gradle, Koin DI, and MVI templates.

---

## 📚 7. Documentation Index

- [Architecture Research](./doc/architecture/ARCHITECTURE.md)
- [MVI Implementation Details](./doc/playbook/1_MVI_Architecture.md)
- [Advanced Hardening & Profiling](./doc/architecture/ADVANCED_HARDENING_AND_PROFILING.md)
- [Quick Reference](./doc/QUICK_REFERENCE.md)
- [Project Audit Report](./doc/reviews/PROJECT_AUDIT_REPORT_2026_07.md)

---

**Status:** ✅ Production Ready (Gold) | **Updated:** May 2026

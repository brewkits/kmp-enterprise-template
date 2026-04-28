# Changelog

All notable changes to this project will be documented in this file.

---

## [1.0.0-GOLD] - Industrial Stable Release (May 2026)

### 🏆 Milestone: Gold Standard Stability
- **MVI Concurrency Hardening**: Introduced `@UnsafeMviApi` compile-time safety to prevent race conditions on state updates.
- **Enterprise Error Handling**: Integrated `GlobalErrorManager` with `AppCoroutineExceptionHandler` for seamless root-level error propagation.
- **Mini-App Sandbox 2.0**: Hardened sandboxing with Manifest-based permission whitelisting and dynamic `PublicPreferencesProvider`.
- **UI & Rendering Excellence**: 
    - **Draw-phase Shimmer**: Optimized animation to skip Layout/Composition phases, significantly reducing CPU usage.
    - **LazyColumn Keys**: Applied identity tracking to all dynamic lists for jank-free 60/120 FPS scrolling.
- **Security Hardening**: Elevated iOS storage protection to `NSFileProtectionComplete`.
- **Telemetry**: Fine-tuned `PerformanceMonitor` for high-precision FPS tracking and sliding window average calculation.

---

## [0.5.0-beta] - Beta Stabilization Phase (May 2026)

### 🚀 Feature Completion & Hardening
- **Mini-App Ecosystem**: Implemented scoped resource management and `PermissionProxy` for sandboxed mini-applications.
- **Industrial MVI**: Added `MVI Watchdog` to prevent main-thread jank and `Memory Leak Canary` to auto-detect ViewModel leaks.
- **Real-time Telemetry**: Integrated real-time FPS monitoring and automated performance reporting.
- **Platform Excellence**:
    - **iOS**: Hardened memory management, added Skia warmup for jank-free first-frame, and integrated native `BackgroundSyncManager`.
    - **Android**: Integrated Firebase FCM, Remote Config, and Play Integrity.
- **Persistence**: Enhanced `Room KMP` integration with `CacheMetadata` TTL management.
- **Security**: Implemented device attestation (Play Integrity / App Attest) and hardened `AES-GCM` storage.
- **Quality**: Achieved **80% Line / 70% Branch coverage** requirements and enforced via `Kover`.
- **i18n**: Completed full Vietnamese localization (399+ strings).

---

## [0.1.0-alpha] - Research Phase (April 2026)

### ✅ Initial Research & Architecture Setup
- **Core Infrastructure**: Established core modules for `network`, `database`, `storage`, and `logger`.
- **MVI Framework**: Implemented an experimental `BaseMviViewModel` with sequential intent processing and automated state watchdog.
- **Security Research**: Integrated `AES-GCM` encryption research and `SanitizedLogger` for PII protection.
- **Project Structure**: Set up a strict `API/Impl` modularization pattern.
- **Documentation**: Initial draft of architectural guidelines and technical blueprints.
- **Cleanup**: Removed redundant external library source files and optimized `.gitignore`.
- **Formatting**: Integrated `Spotless` with `ktlint` for project-wide code style enforcement.

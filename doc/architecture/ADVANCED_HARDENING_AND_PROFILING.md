# 🛡️ Advanced Hardening & Profiling Guide

This document covers the industrial-grade security and performance monitoring tools integrated into the `kmp_base` project during the transition from Alpha to Beta. It also serves as an **Onboarding Guide** for new members joining the team, explaining the advanced architectural concepts used in this project.

---

## 🏗️ 1. Architecture Complexity & Onboarding (Risk Management)

This project utilizes advanced architectural patterns designed for Tier-1 Fintech applications. **It is highly recommended that new developers familiarize themselves with the following concepts before contributing:**

### A. Sequential MVI (Model-View-Intent)
Unlike basic `StateFlow` updates which can suffer from race conditions, our `BaseMviViewModel` uses a `Channel(BUFFERED)` to process intents **sequentially**. 
- **Rule of thumb:** Never use blocking calls inside `execute { ... }`. Always dispatch side effects (navigation, toasts) via the `SideEffect` channel.
- Memory leak detection is built-in. If you don't properly clear references, the `LeakTracker` will trigger an alert.

### B. Mini-App Sandboxing & Auto-Close Koin Scope
Our Mini-App framework uses isolated Koin Scopes to sandbox dependencies (preventing memory leaks and cross-app interference).
- **CRITICAL:** A Mini-App's scope must be closed when it is no longer active. 
- **Auto-Close Mechanism:** We implemented a `DisposableEffect` inside `MiniAppContainer` that automatically hooks into the Compose UI lifecycle. When a Mini-App leaves the screen/composition, its `DisposableEffect` triggers `manager.closeCurrentApp()`, safely destroying the scope. **You do not need to manually close the scope in the UI layer**, but be mindful if you manage apps programmatically in background services.

### C. Testing Expectations (Strict Quality Gate)
- **Business Logic:** Must be covered in `commonTest` so iOS is equally protected.
- **Platform Specific:** `androidUnitTest` / `iosTest`.
- **UI Components:** We use **Roborazzi** for screenshot testing. Any new `core:ui` component requires a visual regression test.

---

## 📈 2. Real-time Performance Profiling

The system monitors UI performance in real-time across both Android and iOS using platform-native anchors.

### How it works
- **Android:** Uses `Choreographer.FrameCallback` to measure frame-to-frame duration.
- **iOS:** Uses `CADisplayLink` (native 60/120Hz display refresh) to track rendering latency.
- **Metrics:**
    - **Average FPS:** Calculated using a sliding window of 60 frames.
    - **Jank Detection:** Any frame taking `> 17ms` (at 60fps) is flagged as a "Jank".

### Usage
View real-time metrics on the **Debug Feature Dashboard**:
- Green indicator: `> 55 FPS` (Smooth)
- Red indicator: `< 55 FPS` (Stuttering detected)

### Telemetry integration
Every detected Jank is automatically reported as an `ui_jank` span via `AppTracer`.

---

## 🐤 3. Memory Leak Canary

A cross-platform, automated leak detection system inspired by *LeakCanary*.

### Automated Tracking
The `BaseMviViewModel` automatically registers itself with the `LeakTracker` when `onCleared()` is called. 

### Detection Lifecycle
1. **Grace Period (5s):** Waits for the screen transition and standard cleanup to finish.
2. **GC Hint:** Triggers a system Garbage Collection (`System.gc()` / `GC.collect()`).
3. **Validation:** Checks if the `WeakReference` to the ViewModel is still alive.
4. **Alert:** If alive, logs `🚩 POTENTIAL MEMORY LEAK DETECTED` to the console and reports a `memory_leak` event to Telemetry.

---

## 🔐 4. Device Attestation (Security Hardening)

Goes beyond simple heuristic "root/jailbreak" checks by providing cryptographic proof of device integrity.

### Integration Details
- **Android (Google Play Integrity):**
    - Requests an opaque integrity token signed by Google.
    - Checks for `MEETS_DEVICE_INTEGRITY` and `MEETS_APP_INTEGRITY`.
- **iOS (Apple App Attest):**
    - Generates a hardware-backed key pair in the Secure Enclave.
    - Attests the key and generates a token signed by Apple.

### Implementation
Access via `DeviceAttestor` in `core:common`.
```kotlin
val result = attestor.requestAttestation(nonce)
if (result is AttestationResult.Success) {
    // Send result.token to your backend for verification
}
```

---

## 🛠️ 5. Local Build & Quality Gate

Ensure the project remains stable by running the following before every PR:

- **Detekt (Lint):** `./gradlew detekt`
- **Unit Tests:** `./gradlew test`
- **iOS Compile:** `./gradlew :composeApp:compileKotlinIosSimulatorArm64`
- **Android Build:** `./gradlew :composeApp:assembleDebug`

---
**Status:** ✅ Industrial Grade (Beta v1.0.0) | **Last Updated:** April 2026

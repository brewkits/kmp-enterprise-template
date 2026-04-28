# Quick Reference (Beta v0.5.0)

Quick reference guide for KMP Beta Stabilization project (v0.5.0-beta).

- **Current Status:** ✅ Beta / Feature Complete
- **Build Status:** Passing (CI Quality Gate)
- **Local Check:** `./scripts/check.sh --full`

---

## 1. Core Achievements (Alpha → Beta)
The project has transitioned from research to a stable, industrial foundation.

- **Mini-App Sandbox:** Scoped Koin resources & secure `PermissionProxy`.
- **Industrial MVI:** 100ms Watchdog, State Persistence, and **Leak Canary**.
- **Real-time Monitoring:** Real-time FPS profiling and automated Jank reporting.
- **Hardware Security:** Integrated Google Play Integrity & Apple App Attest.
- **Platform Excellence:** Native Skia warmup (iOS) and WebSocket exponential backoff.

---

## 2. Module Structure

### Core Modules
```
core/
├── common/      # MVI, Relay, Security Attestation, Global Error Bus
├── telemetry/   # AppTracer, LeakTracker, FrameProfiler (Industrial Monitoring)
├── logger/      # AppLogger (Tree pattern), SanitizedLogger
├── network/     # Ktor 3.0.3, WebSockets, SSL Pinning, Interceptors
├── storage/     # SecureStorage (AES-GCM), SQLCipher
├── database/    # Encrypted Room DB, Cache TTL Metadata
├── navigation/  # Type-safe Compose Navigation wrapper
├── ui/          # Shared Resources, Design System, FPS Profiling UI
└── feature-toggles/ # AB Testing & Overridable Flags
```

---

## 3. Quality Gates (Industrial Standards)
- **Coverage:** 80% Line / 70% Branch (enforced via `Kover`).
- **Static Analysis:** `Detekt` (MVI rules) & `Spotless` (ktlint).
- **Security:** Hardware Attestation mandatory for Release.

---

## 4. Common Commands

### Build & Quality Check
```bash
# Full Quality Gate (Lint + Test + Coverage)
./scripts/check.sh --full

# Build specific module
./gradlew :core:network:build

# Run Kover report
./gradlew koverHtmlReport
```

---

## 5. Security & Stability Checklist

### Performance
- [ ] No jank detected in Debug Dashboard (FPS > 55).
- [ ] No `POTENTIAL MEMORY LEAK` warnings in logs.
- [ ] Large State objects slimmed down via `PartialSavableState`.

### Security
- [ ] Play Integrity / App Attest token verified on Backend.
- [ ] SSL Pins rotated for next release.
- [ ] `isDebug` checks confirmed for production logs.

---

## Reference Links

- [Advanced Hardening & Profiling](./architecture/ADVANCED_HARDENING_AND_PROFILING.md)
- [Architecture Design](./architecture/ARCHITECTURE.md)
- [MVI Implementation Details](./doc/playbook/1_MVI_Architecture.md)

---

**Status:** ✅ Beta Stabilization Phase
**Maintained by:** Senior Reviewer Team

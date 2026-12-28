<div align="center">

# KMP Enterprise Template

**A modular Kotlin Multiplatform foundation for Android and iOS apps, with shared Compose UI**

[![CI](https://img.shields.io/github/actions/workflow/status/brewkits/kmp-enterprise-template/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/brewkits/kmp-enterprise-template/actions/workflows/ci.yml)
[![OpenSSF Scorecard](https://img.shields.io/ossf-scorecard/github.com/brewkits/kmp-enterprise-template?style=flat-square&label=OpenSSF%20Scorecard)](https://scorecard.dev/viewer/?uri=github.com/brewkits/kmp-enterprise-template)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose_Multiplatform-1.13.0-4F46E5?style=flat-square)](https://www.jetbrains.com/compose-multiplatform/)
[![Platforms](https://img.shields.io/badge/Platforms-Android%20%7C%20iOS-1F2937?style=flat-square)](https://kotlinlang.org/docs/multiplatform.html)
[![License](https://img.shields.io/badge/License-Apache%202.0-2563EB?style=flat-square)](LICENSE)

[Overview](#overview) &nbsp;·&nbsp; [Quick start](#quick-start) &nbsp;·&nbsp; [Architecture](#architecture) &nbsp;·&nbsp; [Security](#security) &nbsp;·&nbsp; [Quality gates](#quality-gates) &nbsp;·&nbsp; [Configuration](#configuration) &nbsp;·&nbsp; [Scope and limits](#what-is-real-and-what-is-not) &nbsp;·&nbsp; [Documentation](doc/README.md)

</div>

---

## Overview

KMP Enterprise Template is a starting point for teams that build an Android and iOS app from one
Kotlin codebase and need module boundaries, security controls and release gates in place from the
first commit.

It is **a foundation, not a finished product**. The architecture, the build gates and the security
building blocks are implemented and tested. There is no backend, and some product features are
demos: see [What is real and what is not](#what-is-real-and-what-is-not) before you build on it.

| Area | What you get |
|---|---|
| Architecture | Features split into `api` and `impl`; the build fails when one `impl` depends on another |
| Presentation | Shared Compose UI, and a small MVI layer with a serial intent queue and its own detekt rules |
| Networking | Ktor with one shared token refresh, retries for idempotent calls, a circuit breaker and certificate pinning |
| Data | SQLCipher database, Keystore and Keychain storage, an offline outbox |
| Security | App lock bound to a hardware key, step-up authentication, request signing, privacy consent |
| Extensibility | Signed mini-apps with declared permissions, and white-label brands |
| Diagnostics | A chaos panel, a network inspector and an X-ray view, in demo builds only |
| Delivery | CI with static analysis, coverage floor, screenshot tests, E2E flows and a signed SBOM per release |

<div align="center">
<img src="docs/img/wallet-ember.jpg" width="220" alt="Wallet screen in the Ember Pay brand">
&nbsp;
<img src="docs/img/wallet-verdant-dark.jpg" width="220" alt="Wallet screen in the Verdant Bank brand, dark theme">
&nbsp;
<img src="docs/img/apps-verdant-dark.jpg" width="220" alt="Mini-apps screen, dark theme">
</div>

More on the [project page](https://brewkits.dev/kmp-enterprise-template/) and in the
[tour of the demo app](doc/guides/DEMO_TOUR.md).

### Technology

| | |
|---|---|
| Kotlin / Compose Multiplatform | 2.4.21 / 1.13.0 |
| Ktor / Koin / Room | 3.6.3 / 4.2.2 / 2.8.5 |
| AGP / Gradle | 9.5.3 / 9.6.1 |
| Android | minSdk 26, targetSdk 36, compileSdk 37.1 |
| iOS | 18.2 or later |
| Languages | English, Vietnamese, Japanese |

## Quick start

Requirements: JDK 21, the Android SDK, and Xcode for iOS.

```bash
git clone https://github.com/brewkits/kmp-enterprise-template.git
cd kmp-enterprise-template
./gradlew :androidApp:installDebug        # Android, on the built-in demo backend
open iosApp/iosApp.xcodeproj              # iOS
```

No backend or Firebase project is needed to try it. The demo accepts any password except
`WrongPass`. To run on an iPhone, set `DEVELOPMENT_TEAM=XXXXXXXXXX` in
`iosApp/Configuration/Local.xcconfig`, which is gitignored.

### Start your own project

```bash
./scripts/init_project.sh "My App" com.example.myapp   # package, folders, app name
./gradlew spotlessApply apiDump
./scripts/make_feature.sh payments                     # a new feature: api + impl modules
```

The first script ends with the list of what is still yours to change by hand.

## Architecture

```mermaid
flowchart TD
    A[":androidApp"] --> C[":composeApp<br/>shared UI, navigation, DI"]
    I["iosApp (Xcode)"] --> C
    C --> D[":feature:di-aggregator"]
    D --> F[":feature:*:impl"]
    D --> M[":mini_apps:*"]
    F --> P[":feature:*:api"]
    F --> K[":core:*"]
    M --> N[":core:miniapp-api"]
```

| Modules | Responsibility |
|---|---|
| `:androidApp`, `iosApp` | Platform entry points |
| `:composeApp` | Shared application, navigation and dependency injection; the iOS framework |
| `:feature:*:api` | Contracts other features may use |
| `:feature:*:impl` | Screens, view models and data of one feature |
| `:feature:di-aggregator` | The only module that knows every implementation |
| `:core:*` | Networking, storage, database, errors, navigation, UI, notifications, telemetry |
| `:mini_apps:*` | Signed mini-apps, which see only what the host grants |

Gradle checks these rules on every build. The reasons behind them are recorded as
[architecture decision records](doc/architecture/adr/README.md).

## Security

| Control | Implementation |
|---|---|
| Data at rest | SQLCipher database; AES-256-GCM entries under an Android Keystore key; iOS Keychain |
| App lock | Needs a hardware-bound key (Android Keystore, Secure Enclave), invalidated when biometrics change |
| Transport | HTTPS only; certificate pinning on `staging` and `prod`, which refuses to connect without pins |
| Session | Rotating refresh token, one refresh at a time, revoked on the server at sign-out |
| Sensitive actions | Transfers and account deletion ask for authentication again |
| Screen | `FLAG_SECURE` and overlay blocking on Android; app-switcher and capture covers on iOS |
| Privacy | Analytics and crash reports stay off until the user agrees; logs are redacted |
| Supply chain | Dependency baseline, OSV scan, CodeQL, pinned actions, signed SBOM |

The template was [reviewed against OWASP MASVS 2](doc/checklists/MASVS_REVIEW.md) by its own
maintainers. **It has had no independent audit or penetration test**; an app that handles real
money or personal data needs one. Report vulnerabilities as described in [SECURITY.md](SECURITY.md).

## Quality gates

Every pull request to `main` has to pass:

| Gate | Checks |
|---|---|
| Static analysis | Spotless, detekt with custom MVI rules, Android Lint, public API dumps, dependency baseline, OSV |
| Tests and coverage | Unit tests, an 80% line-coverage floor, Roborazzi screenshot comparison |
| Android build | Debug and minified release builds, with an APK size budget |
| iOS build | Framework, Kotlin/Native tests, the app and its Swift tests |
| End to end | Maestro flows and on-device tests on an emulator |
| Code scanning | CodeQL for Kotlin, Java and the workflows |

Run the main checks locally with `./scripts/check.sh`.

## Configuration

| Environment | Backend | What it needs |
|---|---|---|
| `demo` (default) | Built in | Nothing |
| `dev` | Yours | Your URL |
| `staging` | Yours | Your URL and TLS pins (`SSL_PIN_1`, `SSL_PIN_2`) |
| `prod` | Yours | As `staging`, plus `X_API_KEY` for request signing and `PRIVACY_POLICY_URL` |

- **Choose one** with `-Papp.env=...` on Android and `APP_ENV` in
  `iosApp/Configuration/Config.xcconfig` on iOS. URLs live in `core/network/.../Environment.kt`.
- **Request signing** can be turned off with `-Papp.requestSigning=off` if your backend does not
  verify signatures.
- **Version**: `app.version` in `gradle.properties`, for both platforms.
- **App id**: it cannot change once the app is in a store. Set `app.id` for Android
  (`-Papp.id=...` or `~/.gradle/gradle.properties`; `google-services.json` must list it) and
  `APP_BUNDLE_ID` in `Local.xcconfig` for iOS.
- **Optional**: [links from your domain](doc/guides/APP_LINKS.md) and
  [Firebase on iOS](doc/guides/IOS_FIREBASE.md).

## What is real and what is not

**Needs your backend.** Only the offline mock implements these. The contract is
[doc/backend/openapi.yaml](doc/backend/openapi.yaml); a test holds the app and the mock to it.

| Endpoint | Used for |
|---|---|
| `POST /v1/auth/login` | sign-in (`{"data": {"id", "accessToken", "refreshToken"}}`) |
| `POST /v1/auth/token/refresh` | token refresh |
| `POST /v1/auth/logout` | revoke the session on sign-out ([contract](doc/backend/SESSION_AND_CONFIG.md)) |
| `GET /v1/config` | remote config and forced update on iOS |
| `POST /v1/diagnostics/crashes` | crash reports from iOS |
| `GET /v1/wallet`, `/payees`, `/transactions`, `POST /v1/wallet/transfers` | the wallet ([contract](doc/backend/WALLET_API.md)) |
| `GET /v1/portfolio` | holdings; the demo server returns a fixed sample |
| `DELETE /v1/account` | delete account ([contract](doc/backend/SESSION_AND_CONFIG.md)) |
| `POST /v1/devices` | push token |
| `GET /v1/device/attestation/challenge`, `POST /v1/device/attestation` | device attestation |

**Demo data.** Market prices are simulated on `demo`/`dev`.

**Included but not wired into any screen**: OTP/TOTP, onboarding, the user profile screen,
biometric sign-in (biometric *unlock* does work), image resizing.

**Android only**: Firebase (crash reports, analytics, remote config). The iOS project does
not include the Firebase SDK: its remote config, forced update and crash reports use your backend,
and its analytics events are only logged. Push and crash reports through Firebase can be switched
on by adding the package: [doc/guides/IOS_FIREBASE.md](doc/guides/IOS_FIREBASE.md).

**Known limits**

- The HMAC request signature uses a key shipped inside the app. Treat it as abuse friction,
  not authentication. Backend contract: [doc/backend/REQUEST_SIGNING.md](doc/backend/REQUEST_SIGNING.md)
  (mini-app manifests: [doc/backend/MINIAPP_SIGNING.md](doc/backend/MINIAPP_SIGNING.md)).
- The login attempt limit is client-side and resets when the screen is recreated.
- Root/jailbreak detection is heuristic and only warns.
- Known compromises and placeholders are listed in [TECHNICAL_DEBT.md](TECHNICAL_DEBT.md).
- Attestation is off on Android until `PLAY_INTEGRITY_PROJECT_NUMBER` is set; iOS has no App
  Attest assertion flow.
- Mini-apps need your publisher key (Koin property `miniapp.publicKey`, base64 DER, RSA-PSS
  SHA-256). Without it only debug builds run the sample mini-app.
- One-time-password codes are not redacted from `dev`/`staging` network logs.
- Database corruption is recognised by the text of the error, except a wrong key, which has a type.
- iOS push needs the Push Notifications capability on your Apple account.

## Versioning and support

Releases follow [Semantic Versioning](https://semver.org) and are described in the
[changelog](CHANGELOG.md). Fixes go to `main` and the latest release. A project made from the
template is an independent copy: it receives no updates by itself.

Questions and bugs: [GitHub issues](https://github.com/brewkits/kmp-enterprise-template/issues).
The project is maintained on a best-effort basis, without a service-level agreement.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md).

## License

[Apache-2.0](LICENSE). Third-party notices are in [NOTICE](NOTICE).

---

<div align="center">

**[BrewKits](https://brewkits.dev)** &nbsp;·&nbsp; [Open-Source Libraries](https://brewkits.dev/libraries) &nbsp;·&nbsp; [Security](SECURITY.md) &nbsp;·&nbsp; [Issues](https://github.com/brewkits/kmp-enterprise-template/issues)

</div>

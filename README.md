<div align="center">

# KMP Enterprise Template

**Modular Kotlin Multiplatform starter architecture for Android & iOS with shared Compose UI**

*Enforced `api` / `impl` feature boundaries · Sequential MVI · Hardened Ktor · SQLCipher & hardware-backed biometric app lock · Chaos & X-ray diagnostics*

[![CI](https://img.shields.io/github/actions/workflow/status/brewkits/kmp-enterprise-template/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/brewkits/kmp-enterprise-template/actions/workflows/ci.yml)
[![OpenSSF Scorecard](https://img.shields.io/ossf-scorecard/github.com/brewkits/kmp-enterprise-template?style=flat-square&label=OpenSSF%20Scorecard)](https://scorecard.dev/viewer/?uri=github.com/brewkits/kmp-enterprise-template)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose Multiplatform](https://img.shields.io/badge/Compose_Multiplatform-1.11.1-4F46E5?style=flat-square)](https://www.jetbrains.com/compose-multiplatform/)
[![Platforms](https://img.shields.io/badge/Platforms-Android%20%7C%20iOS-1F2937?style=flat-square)](https://kotlinlang.org/docs/multiplatform.html)
[![License](https://img.shields.io/badge/License-Apache%202.0-2563EB?style=flat-square)](LICENSE)

[Quick Start](#quick-start) &nbsp;·&nbsp; [Chaos Panel](#break-it-on-purpose) &nbsp;·&nbsp; [X-Ray Inspector](#x-ray) &nbsp;·&nbsp; [Scaffolding](#make-it-yours) &nbsp;·&nbsp; [Architecture](#what-is-in-it) &nbsp;·&nbsp; [Boundaries & Scope](#what-is-real-and-what-is-not)

</div>

---

A Kotlin Multiplatform application template for Android and iOS, built on a shared Compose Multiplatform UI.

It is a **starting point, not a finished product**: the architecture, build gates and security
building blocks are here and tested; several product features are demos, and there is no backend.
Read [What is real and what is not](#what-is-real-and-what-is-not) before building on it.

| | |
|---|---|
| Kotlin | 2.3.20 |
| Compose Multiplatform | 1.11.1 |
| Ktor / Koin / Room | 3.6.0 / 4.2.2 / 2.8.5 |
| AGP / Gradle | 9.5.3 / 9.6.1 (KMP library plugin; the app is `:androidApp`) |
| Android | minSdk 26, compileSdk 36 |

**Overview with screenshots: [brewkits.dev/kmp-enterprise-template](https://brewkits.dev/kmp-enterprise-template/)**
(served by GitHub Pages from [`docs/`](docs/index.html)).

## Quick start

Requirements: JDK 21, the Android SDK, and Xcode for iOS.

```bash
git clone <this repository> && cd <folder>
./gradlew :androidApp:installDebug        # Android, on the offline demo backend
open iosApp/iosApp.xcodeproj              # iOS
```

No Firebase project is needed to try it: without `androidApp/google-services.json` the build
uses a placeholder. The demo backend accepts any password except `WrongPass`.

For a signed iOS build on a device, put your team in `iosApp/Configuration/Local.xcconfig`
(gitignored): `DEVELOPMENT_TEAM=XXXXXXXXXX`.

### The wallet

Signing in opens the **Wallet** tab of Tessly, a fictional fintech super-app. It shows your
balances, your portfolio's value (read through `:feature:portfolio:api`) and your recent
activity, and the full history pages in from the server. **Send** moves real (demo) money: the
in-process demo server keeps a ledger, so the balance drops and the transfer leads the history.
Money is integer cents end to end, never `Double`.

Each transfer carries one idempotency key for its whole life: a retry after a failure reuses
it, and the server answers a repeated key with the first result instead of charging again.
Editing the payee or amount starts a new transfer with a new key. Offline, the transfer is
refused before it leaves the device; it is never queued to go out later behind your back.

### Mini-apps

The **Apps** tab lists the mini-apps installed in the super-app, each with the signature
verifier's own verdict and the permissions its manifest asks for. Opening one goes through
`MiniAppManager.launchApp`, the same path a deep link takes, so the signature check always runs.
*Split the bill* (`:mini_apps:splitbill`) needs no permission and sees only the currency the host
shares; it splits to the cent, giving leftover cents to some payers so the shares always add
up. Demo builds also list *Lucky Coupons*, whose manifest carries a signature nobody made: the
host refuses to open it.

### White-label brands

Brand colours, name and logo come from one `Brand` (`core/ui/.../theme/Brand.kt`) handed to
`AppTheme`; screens read `AppTheme.colors` and `AppTheme.brand`, never a hard-coded colour. The
logo is drawn (`BrandMark`: the brand's gradient and monogram), so a new brand needs no assets.
Gains stay green and losses red in every brand.

The demo's showcase panel switches between three invented brands (Tessly, Verdant Bank, Ember
Pay) at runtime. That restyles the app's own screens only: the launcher name and icon, the
splash screen and iOS's display name come from build resources, so a real white-label build
picks its brand at build time. `scripts/init_project.sh` renames the default brand along with
the app.

### Break it on purpose

The demo build has a floating flask button (bottom right). It opens a **chaos panel** and a
**network inspector**:

| Switch on | What the production code does (watch the Network tab) |
|---|---|
| Device offline | The connectivity plugin refuses the call before any socket work |
| Server outage (503) | 3 retries with exponential backoff, then the circuit breaker opens and rejects calls locally |
| Expire the access token | 401, one token refresh, the request replayed with the new token |
| Slow network | Latency added by the demo server |

The faults are only answers from the in-process demo server; retry, breaker and refresh are the
same code that runs against a real backend. The inspector stores which headers were sent
(bearer, HMAC signature, idempotency key), never their values. `dev` builds get the inspector
only; `staging` and `prod` builds get neither.

### X-ray

The same panel looks inside the running app:

- **X-ray labels**: a switch that outlines every screen with the Gradle module that draws it
  (`:feature:market:impl`, `:feature:login:impl`, a mini-app's id).
- **MVI**: every view model's lifecycle as `GlobalMviObserver` sees it: created, state changes
  (grouped, so a price feed shows as one row with a count), side effects, errors, cleared. Type
  names only; state and effect contents are never recorded.
- **Security**: each protection as the platform reports it, with the call it was read from:
  where the session key lives (`KeyInfo.securityLevel` on Android, the item's
  `kSecAttrAccessible` on iOS), `PRAGMA cipher_version` and the database file's header,
  `FLAG_SECURE` on the window, the app lock, pinning and request signing. An emulator honestly
  shows a software Keystore; the demo build shows the screen shield, pinning and signing as off.

The MVI timeline is installed only in `demo` and `dev` builds; elsewhere the observer records
nothing.

## Make it yours

```bash
./scripts/init_project.sh "My App" com.example.myapp   # package, folders, app name
./gradlew spotlessApply apiDump
./scripts/make_feature.sh wallet                       # new feature: api + impl modules
```

## What is in it

- **Layout**: `:androidApp` (the Android application), `:composeApp` (shared Compose UI and the
  iOS framework), `:core:*` and `:feature:*` libraries on AGP 9's Kotlin Multiplatform plugin.
- **Feature modules split into `api` and `impl`**; the build fails if an `impl` depends on another.
- **A small MVI** (`BaseMviViewModel`) with custom detekt rules.
- **Networking**: Ktor with token refresh, retries for idempotent calls, redacted logging,
  certificate pinning on `staging`/`prod`.
- **Storage**: Android Keystore (AES-256-GCM entries, HMAC'd entry names) and the iOS Keychain,
  AES-GCM field encryption, SQLCipher database on both platforms.
- **App lock**: unlocking needs a hardware-bound key (Android Keystore / Secure Enclave), which
  is invalidated, and the session ended, when the device's biometrics change.
- **Screen protection**: `FLAG_SECURE` on Android; on iOS an app-switcher cover, a cover while
  the screen is recorded or mirrored, and screenshot-proof hosting (staging/prod).
- **Offline outbox** with backoff, used for push-token registration.
- **CI**: formatting, static analysis, API and dependency checks, vulnerability scan, unit and
  screenshot tests, coverage floor, release build, Maestro flows and iOS tests.

## Choosing a backend

`-Papp.env=demo|dev|staging|prod` on Android, `APP_ENV` in `Config.xcconfig` on iOS.
Only `demo` works out of the box. `staging` and `prod` need your own URLs
(`core/network/.../Environment.kt`) and SSL pins (`SSL_PIN_1`, `SSL_PIN_2`).

## What is real and what is not

**Needs your backend.** Only the offline mock implements these:

| Endpoint | Used for |
|---|---|
| `POST /v1/auth/login` | sign-in (`{"data": {"id", "accessToken", "refreshToken"}}`) |
| `POST /v1/auth/token/refresh` | token refresh |
| `POST /v1/devices` | push token |
| `GET /v1/device/attestation/challenge`, `POST /v1/device/attestation` | device attestation |

**Demo data.** Market prices are simulated on `demo`/`dev`; the portfolio is a fixed sample.

**Included but not wired into any screen**: OTP/TOTP, onboarding, the user profile screen,
biometric sign-in (biometric *unlock* does work), image resizing, the circuit breaker.

**Android only**: Firebase (crash reports, analytics, remote config, forced update).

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
- A database is treated as corrupt, and recreated, based on the text of the error.
- iOS push needs the Push Notifications capability on your Apple account.

## Contributing and security

See [CONTRIBUTING.md](CONTRIBUTING.md), [SECURITY.md](SECURITY.md) and the
[Code of Conduct](CODE_OF_CONDUCT.md). The decisions behind the architecture are recorded in
[doc/architecture/adr](doc/architecture/adr/README.md); the build gates are documented in the
project guides under `doc/` and in the Gradle build configuration.

## License

[Apache-2.0](LICENSE). Third-party notices are in [NOTICE](NOTICE).

---

<div align="center">

**[BrewKits](https://brewkits.dev)** &nbsp;·&nbsp; [Open-Source Libraries](https://brewkits.dev/libraries) &nbsp;·&nbsp; [Security](SECURITY.md) &nbsp;·&nbsp; [Issues](https://github.com/brewkits/kmp-enterprise-template/issues)

</div>

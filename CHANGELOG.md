# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.2] - 2026-12-30

### Fixed
- One-shot side effects, UI actions and global errors are no longer lost when the collector is
  cancelled just as it receives one (a screen going away). They now go through `EventQueue`
  instead of a `Channel` ([kotlinx.coroutines#2886](https://github.com/Kotlin/kotlinx.coroutines/issues/2886)).
  Thanks to u/0x1F601 on Reddit for pointing it out.
- UI actions such as `ShowError` raised while a screen is being recreated wait for it instead of
  being dropped.

## [1.0.1] - 2026-12-28

### Fixed
- The first CI run of a new copy no longer fails: Firebase App Distribution is skipped until it is
  configured, and the workflows that need GitHub's public-repository security features are skipped
  in a private one ([guide](doc/guides/CICD_DEPLOYMENT_GUIDE.md)).
- The test job fetches Robolectric's Android SDK jars before the tests, with retries, checksums and
  a cache, so one refused download no longer fails it.

### Changed
- Code comments state the rule and its reason instead of the history behind it.

## [1.0.0] - 2026-12-28

First public release of the Kotlin Multiplatform template for Android and iOS.

### Architecture
- Feature modules split into `api` and `impl`; the build fails if an `impl` depends on another.
- `BaseMviViewModel`: serial intent queue, one-shot side effects, optional state persistence, and
  custom detekt rules.
- Koin dependency injection, type-safe navigation with an authentication guard, deep-link router.
- Mini-apps with signed manifests (RSA-PSS), each running with only the services it was granted.
- White-label brands, and an app id that can be set without renaming packages.

### Networking
- Ktor client with one shared token refresh, retries for idempotent calls, idempotency keys,
  offline fail-fast, a circuit breaker and redacted logging.
- Certificate pinning on staging and production, on both platforms; Certificate Transparency on
  Android.
- HMAC request signing ([contract](doc/backend/REQUEST_SIGNING.md)).
- [OpenAPI contract](doc/backend/openapi.yaml), held by a test against the app and the demo server.

### Storage and security
- Android Keystore (AES-256-GCM) and iOS Keychain storage; SQLCipher database on both platforms.
- App lock bound to a hardware key, invalidated when the device's biometrics change.
- Step-up authentication for transfers and account deletion.
- Screen protection: `FLAG_SECURE` and overlay blocking on Android; app-switcher and capture covers
  on iOS.
- Analytics and crash reports are off until the user agrees.
- [Self-review against OWASP MASVS 2](doc/checklists/MASVS_REVIEW.md).

### Product
- Demo wallet: balances, history, reviewed transfers, and an offline queue that is off by default.
- Push notifications, with registration that follows sign-in and sign-out.
- Remote config, a kill switch for transfers and forced updates.
- Crash reports: Crashlytics on Android, your backend on iOS. Firebase on iOS is
  [optional](doc/guides/IOS_FIREBASE.md).
- Home-screen widgets on both platforms.
- English, Vietnamese and Japanese; accessibility checks for labels, contrast and large fonts.
- Demo builds only: chaos panel, network inspector and X-ray view
  ([tour](doc/guides/DEMO_TOUR.md)).

### Tooling
- CI: formatting, detekt, Android Lint, API and dependency guards, OSV scan, unit and screenshot
  tests, an 80% line-coverage floor, release build, Maestro flows and iOS tests.
- Signed SBOM for every release; actions pinned to commit SHAs.
- Release lanes for Google Play and TestFlight (fastlane).
- `init_project.sh` to rename the template and `make_feature.sh` to add a feature.

[1.0.2]: https://github.com/brewkits/kmp-enterprise-template/releases/tag/v1.0.2
[1.0.1]: https://github.com/brewkits/kmp-enterprise-template/releases/tag/v1.0.1
[1.0.0]: https://github.com/brewkits/kmp-enterprise-template/releases/tag/v1.0.0

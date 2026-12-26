# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses
[Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Push notifications on iOS: `LocalNotificationPushHandler` shows the pushes the app must
  display itself, and a `UNUserNotificationCenter` delegate shows banners in the foreground and
  sends a tap's `deepLink` through the shared router, as Android's tray handler does.
- Chaos panel: "Send a test push" delivers "Money received" through the same dispatcher a real
  push uses; tapping it opens the Wallet. Dropped while signed out.
- Remote config in the demo: the demo server serves `/v1/config` (signed and fetched through
  the app's own client, via the new `ServerRemoteConfigProvider`), and the chaos panel edits
  it. Two switches show what it is for: a **kill switch** for transfers (`transfers_enabled`;
  the Send button greys out with a notice, and the server refuses transfers with 423 either
  way) and a **force update** (`min_app_version_code` above this build). The app fetches again
  as soon as a value changes. Maestro flow `remote_config_kill_switch_flow.yaml`.
- `FeatureToggleService.revision`: a StateFlow bumped on every refresh, so UI that gates on a
  flag recomposes when it changes.
- Request signing in the demo: the demo app signs every request (HMAC-SHA256 v2) with a
  public demo key, and the in-process demo server verifies each one as a real backend would:
  signature, a five-minute timestamp window, and single-use nonces. A new chaos action,
  "Tamper with the next request", alters one signed request in transit; the server answers
  403 (not retried, not counted by the circuit breaker). Covered by `DemoRequestVerifierTest`
  and the Maestro flow `request_tampering_flow.yaml`.

### Fixed
- Android: the common `StaticRemoteConfigProvider` silently replaced the Firebase one, so
  Firebase Remote Config never applied. `androidModule` was loaded before the common modules;
  it now loads after them, as on iOS.

## [1.1.0] - 2026-12-26

### Added
- Offline-first payments: a transfer confirmed with no network is kept in the encrypted
  database's outbox (with its idempotency key), shown under "Waiting to send", and sent once
  the network is back: on "Send now", on the next successful refresh, or by the outbox's own
  backoff. It survives the app being killed, is sent exactly once, and is dropped on sign-out
  with the rest of the outbox. A Maestro flow (`wallet_offline_queue_flow.yaml`) runs it in CI.
- Showcase layer for DEMO builds: a floating button opens a chaos panel (offline device,
  server outage, expired token, slow network) whose faults are served by the demo backend
  and handled by the production client: connectivity fail-fast, retries with backoff, a
  circuit breaker and the token refresh. A network inspector lists every attempt with its
  status, retry number and which headers were sent, never their values. DEV builds get the
  inspector only; staging and production get neither.
- The demo uses an invented brand (Tessly) and fictional instruments, so screenshots and
  white-label builds carry no third-party trademark.
- X-ray view in the showcase panel: module labels on every screen, an MVI timeline fed by
  `GlobalMviObserver` (type names only, demo and dev builds only), and a Security tab that reads
  each protection from the running app: Keystore security level or Keychain accessibility,
  SQLCipher version and file header, `FLAG_SECURE`, app lock, pinning and request signing.
- Wallet tab (`:feature:wallet`), now the home screen: balances, portfolio value, recent
  activity, a paged transaction history and transfers. Each transfer keeps one idempotency key
  across retries and the demo server answers a repeated key without charging again; offline
  transfers are refused, not queued. `kmpbase://wallet` opens it.
- Apps tab (`:feature:store`): installed mini-apps with their signature verdict and requested
  permissions, opened through `MiniAppManager` so the signature check always runs. New
  `:mini_apps:splitbill` mini-app; demo builds also list a tampered one that is refused.
  Mini-apps now register as `single<MiniApp>(named(id))`. `kmpbase://apps` opens the tab.
- White-label brands: a `Brand` (colours, name, monogram) passed to `AppTheme`, a drawn
  `BrandMark` logo, and a switcher between three invented brands in the demo's showcase panel
  (restyles in-app UI only). Screens use theme tokens instead of hard-coded colours, gains and
  losses keep their meaning in every brand, and each brand has a lighter primary for dark mode.
  `init_project.sh` now also renames the default brand and iOS's `CFBundleDisplayName`.
- Stress lab (the star on Home, formerly a scripted "401 Avalanche" page): a real token-refresh
  storm (the demo server revokes the session, ten parallel calls get 401, the client refreshes
  once and replays all ten, counted from the network inspector), a server-driven UI tree loaded
  from the demo server, and a 10,000-item JSON decode off the main thread with the frames the
  UI drew meanwhile.
- Motion: the balance counts to its new value (always ending on the exact amount), list rows
  animate into place, and Home tabs crossfade.
- iOS home-screen widget (WidgetKit extension `QuickActionsWidget`, small and medium) with
  the same quick actions as Android, through `kmpbase://` links; it shows no balance either.
- Android home-screen widget with quick actions (Wallet, Apps, Split a bill) through ordinary
  deep links. It deliberately shows no balance. No new dependency (RemoteViews).
- A landing page in `docs/` (static HTML, real screenshots), ready for GitHub Pages from
  `main` → `/docs`.
- Offline wallet: balances and recent activity are kept in the encrypted Room database
  (schema v5, migration 4→5 with a test). The Wallet tab shows the saved copy at once, refreshes
  it from the server, and says so when it is showing saved data offline. Sign-out clears it.
- First-run privacy question: once signed in, Home asks once whether analytics and crash
  reports may be sent (Allow / No thanks, equally easy); Settings → Privacy changes the answer.
- Privacy consent: usage analytics and crash reports are off until the user opts in
  (Settings → Privacy). Firebase collection is disabled in the manifest and switched on only
  from the stored choice; revoking analytics also deletes data collected but not yet sent.
  Every analytics call goes through a consent gate on both platforms.
- On-device tests for secure storage (real Keystore, legacy migration) and the app-lock key,
  run in CI on an emulator; `doc/guides/DEVICE_TESTING_GUIDE.md` with the manual release
  checks a device still needs.

### Changed
- Coverage floor raised from 62% to 67% (measured 69.1%): tests for the mini-app lifecycle
  and sandbox, the user repository's cache/remote paths and money formatting.
- Build moved to AGP 9.5 and Gradle 9.6: library modules use the
  `com.android.kotlin.multiplatform.library` plugin through one convention, the Android app is
  its own `:androidApp` module, test source sets are `androidHostTest` / `androidDeviceTest`,
  and the Gradle distribution is checksum-verified.
- API contract dumps are now klib dumps (`api/*.klib.api`): binary-compatibility-validator
  cannot read the AGP 9 Android target, so the old JVM dumps were no longer checked.

### Fixed
- Demo review: the Wallet's "Investments" card and the Portfolio tab showed different totals
  (reference prices vs live ones). Both now read `LivePortfolioRepository`, which values the
  holdings at live prices once.
- The "KMP Compose / Native UI" switch at the top of Home is gone: its native side was a
  placeholder card, and production builds showed a lone, inert "KMP Compose" pill. Demo and
  dev builds get a labelled "Stress lab" entry instead; production has no top bar.
- The showcase bubble sat over every list's amount column; it now sits at the top end.
- The mini-app store names permissions in words ("your location") instead of
  `ACCESS_FINE_LOCATION`.
- iOS: screens run edge to edge, as on Android. SwiftUI's safe area was applied on top of
  Compose's own insets, leaving white bands above and below every screen.
- The transaction history's back button had no content description, so screen readers
  announced an unlabeled button. Found by the new accessibility check.
- `core:ui` did not apply the kotlinx.serialization plugin, so `@Serializable` `SduiComponent`
  had no serializer: a server-driven UI tree from the network could never be decoded.
- E2E flows retry the clean launch when the emulator kills the freshly started app.
- `formatPercent` printed `+-0.00%` for negative zero and tiny negative values.
- Both hand-written baseline profiles were malformed (AGP 8 never parsed them); replaced with
  valid rules.

### Security
- Supply chain: Gradle wrapper validation, dependency-graph submission, OpenSSF Scorecard,
  an SBOM attached to every release and SLSA build-provenance attestations for store bundles.
- iOS: the secure store's Keychain items now use `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`
  as documented. The vault was created without a class, so KVault's default (`WhenUnlocked`)
  applied: the session could not be read while the phone was locked, and the tokens could be
  restored onto another device from a backup. Items stored by earlier builds are moved once,
  in place, at launch.

## [1.0.0] - 2026-12-23

First public release of the Kotlin Multiplatform template for Android and iOS.

### Architecture
- Feature modules split into `api` and `impl`; the build fails if an `impl` depends on another.
- `BaseMviViewModel`: serial intent queue, one-shot side effects, effects with failure
  handling, optional state persistence, custom detekt rules.
- Koin DI, type-safe navigation with an authentication guard, deep-link router.
- Sandboxed mini-app runtime with signed manifests (RSA-PSS).

### Networking
- Ktor client with bearer-token refresh (rotation-aware), retries for idempotent calls,
  per-request idempotency keys, offline fail-fast, circuit breaker and redacted logging.
- Certificate pinning on staging and production (same policy on Android and iOS) and
  Certificate Transparency on Android.
- HMAC request signing, version 2 (contract in `doc/backend/REQUEST_SIGNING.md`).

### Storage and security
- Android: secure storage on Android Keystore (AES-256-GCM, HMAC'd entry names), migrating
  data from the previous EncryptedSharedPreferences store. iOS: Keychain.
- SQLCipher-encrypted Room database on both platforms, with validated migrations.
- App lock bound to a hardware key (Android Keystore / Secure Enclave), invalidated when the
  device's biometrics change.
- Screen protection: `FLAG_SECURE` on Android; app-switcher cover, capture cover and
  screenshot-proof hosting on iOS.
- Server-sent links limited to https; in-app deep links routed internally.
- Root/jailbreak heuristics and device attestation hooks (Play Integrity / App Attest).

### Platform and product
- Offline outbox with exponential backoff, used for push-token registration; background sync
  through kmpworkmanager (Android) and BGTaskScheduler (iOS).
- Firebase Cloud Messaging, Crashlytics and Remote Config on Android; forced update driven by
  Remote Config.
- English, Vietnamese and Japanese resources, including iOS permission prompts.
- Accessibility: touch-target sizes, roles and screen-reader announcements in shared
  components.

### Tooling
- CI: formatting, detekt, Android lint, API and dependency guards, OSV vulnerability scan,
  unit and screenshot tests, a 60% line-coverage floor, release build, Maestro flows on an
  emulator and iOS tests. Actions pinned to commit SHAs.
- Release lanes for Google Play and TestFlight (fastlane).

[Unreleased]: https://github.com/brewkits/kmp-enterprise-template/compare/v1.1.0...HEAD
[1.1.0]: https://github.com/brewkits/kmp-enterprise-template/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/brewkits/kmp-enterprise-template/releases/tag/v1.0.0

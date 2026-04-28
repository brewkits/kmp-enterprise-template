# 🚀 Beta Phase Roadmap: KMP Alpha to Beta Transition

## 🏁 Goal
Transition the `kmp_base` from a research-focused Alpha to a feature-complete and stable Beta (v0.5.0-beta).

## 🛠 1. Infrastructure Requirements
- [x] **Firebase Integration**: 
    - [x] Add `google-services.json` (Android) and `GoogleService-Info.plist` (iOS).
    - [x] Register `com.google.gms:google-services` plugin in root and app `build.gradle.kts`.
    - [x] Verify Push Notification delivery in background/foreground.
- [x] **Error Monitoring**: `FirebaseCrashlyticsTree` wired in `androidModule.kt` via `PiiRedactingTree`. Calls `FirebaseCrashlytics.getInstance().recordException()` for ERROR-level logs; graceful no-op when Firebase is not initialized (CI).
- [x] **Binary Size Optimization**: R8/ProGuard `consumer-rules.pro` added to all 10 core modules and 5 feature impl modules. `MultiplatformLibraryConventionPlugin` auto-wires them — no per-module changes needed.

## 🧪 2. Quality & Stability
- [x] **Stress Testing**: 
    - [x] MVI Stress: 1 000 concurrent intents, throughput test, watchdog-cancellation test, state-monotonicity test under interleaved reads (`MviStressTest`).
    - [x] Network: Simulated high latency (2 000 ms), 50 % packet loss via retry, 50-request concurrent burst, sustained 500 errors, mixed-latency concurrency (`NetworkStressTest`).
- [x] **Unit Test Coverage**: Added `core:error` (48 tests: ConfigurableErrorNormalizerTest + BuiltInStrategiesTest) and `core:navigation` (26 tests: DeepLinkRouterTest). Continuing toward 90% threshold.
- [x] **UI Automation**: Basic smoke tests using Compose UI Test.
    - [x] `PrimaryButtonSmokeTest` — rendering, click, throttle, disabled, loading states (7 tests).
    - [x] `TextFormFieldSmokeTest` — title, placeholder, error semantics, input, password toggle (10 tests). Fixed by threading `passwordShowLabel`/`passwordHideLabel` through the composable chain to avoid CMP resource ContentProvider initialization in Robolectric.
    - [x] Login flow end-to-end smoke test — covered by `e2e/login_flow.yaml` + `LoginViewModelTest` + `LoginSecurityTest`.

## 🏗 3b. Cross-Platform Excellence — Competitive Benchmark Implementation
*Full analysis: `doc/reviews/CROSS_PLATFORM_COMPETITIVE_ANALYSIS_2026.md`*

- [x] **Typed Analytics Events**: `AnalyticsEvent` sealed class (typed, compile-safe). `AnalyticsTracker.track(event)` default method. `LoggingAnalyticsTracker` upgraded. Backward-compatible with existing `logEvent()` API.
- [x] **i18n Cleanup (Login)**: All hardcoded strings in `LoginPage` + `LoginViewModel` moved to `strings.xml`. `LoginSideEffect.ShowMessage` now uses message keys. `toDisplayText()` resolver in UI.
- [x] **iOS Lifecycle Enforcement**: `KMPBaseViewController.swift` (generic base, auto-calls `viewModel.clear()` in deinit). `NativeCancellable+Extensions.swift` with `stored(in:)` — 1-line memory-safe subscription.
- [x] **Design System Tier 1** (7 components added to `core:ui`):
    - `AppBar` — TopAppBar with back navigation, design-system colors
    - `AppBottomSheet` — modal bottom sheet, nav-bar insets aware
    - `AppDialog` — confirmation dialog with destructive variant
    - `AppSnackbar` / `AppSnackbarHost` — design-system Snackbar + `rememberAppSnackbarState()`
    - `LoadingOverlay` — full-screen animated, blocks touch events
    - `EmptyState` — icon + title + message + optional CTA
    - `ErrorState` — offline-aware icon, `ApiError`-aware message, retry button
- [x] **networkBoundResource v2** (`networkBoundResourceWithTtl`): Cache TTL support with stale-while-revalidate. `CacheMetadataEntity` + `CacheMetadataDao` in Room (DB v3). Serves cached data immediately, skips network if TTL not expired.
- [x] **Request Deduplication**: `deduplicatedGet()` in `BaseRemoteDataSource` — `ConcurrentHashMap<String, Deferred<*>>` in-flight registry. Multiple callers → 1 HTTP call → broadcast result.
- [x] **Pre-commit Hooks** (`lefthook.yml`): Spotless + Detekt on staged files. Conventional commit message validation. `lefthook install` required after clone.
- [x] **Property-based Testing** (Kotest `5.9.1`): `ValidateUtilPropertyTest` (5 properties: crash-safety, blank rejection, no-@ rejection, valid acceptance, determinism). `DeepLinkRouterPropertyTest` (4 properties: crash-safety, length rejection, scheme injection, determinism).
- [x] **Offline Conflict Resolution v2**: `OutboxEntity` upgraded with `nextRetryAt` (exponential backoff scheduling) and `conflictStrategy` (LAST_WRITE_WINS / SERVER_WINS / CLIENT_WINS / MANUAL). Migration 3→4.
- [x] **core:telemetry** (Phase 3 foundation): `AppTrace` interface + `LoggingTrace` + `NoOpTrace`. `AppTracer` singleton with injectable `TraceBackend`. Root span + child span creation. `X-Trace-ID` header injection pattern documented. DB version: 4.

## 🏗 4. Super-App Architecture & Mini-App Ecosystem (Platform Goal)
Mục tiêu: Biến dự án thành một nền tảng cho phép bên thứ ba tích hợp tính năng mà không ảnh hưởng đến độ ổn định của lõi (Main App).

- [x] **Mini-App Sandboxing**:
    - [x] **Isolation Layer**: Triển khai `core:miniapp-api` định nghĩa Contract cho các Mini-App.
    - [x] **Resource Management**: Sử dụng Koin Scopes để cô lập và giải phóng RAM của Mini-App ngay khi thoát.
    - [x] **Error Isolation**: Bắt buộc bọc Mini-App trong `FeatureErrorBoundary` để tránh Crash chéo (Cascading Failure).
- [x] **Bridge Service & Security**:
    - [x] **Data Bridge**: Triển khai `MiniAppBridge` để kiểm soát quyền truy cập của Mini-App vào dữ liệu nhạy cảm (Token, PII).
    - [x] **Permission Proxy**: Proxy yêu cầu quyền (Camera, Location) từ Mini-App qua Main App để đảm bảo tính minh bạch với người dùng.
- [x] **Unified DeepLink Registry**:
    - [x] Cơ chế Dynamic Routing cho phép Mini-App đăng ký route khi runtime.

## 📱 5. iOS Platform Excellence & Lifecycle Hardening
Mục tiêu: Đảm bảo trải nghiệm trên iOS mượt mà như Native và triệt tiêu 100% rủi ro Memory Leak từ phía Interop.

- [x] **Lifecycle Enforcement (Swift)**:
    - [x] **Base Architecture**: Triển khai `KMPBaseViewController` bọc sẵn `viewModel.clear()` trong `deinit`.
    - [x] **Strict Subscription**: Implement Swift extension `.stored(in: viewModel)` cho `NativeCancellable`.
- [x] **Automation & Linting**:
    - [x] **SwiftLint Rule**: Thêm custom rule để cảnh báo nếu gọi `.subscribe()` mà không có `.stored(in:)`.
    - [x] **Leak Tracking**: Tích hợp công cụ giám sát bộ nhớ runtime trên iOS (Instruments automation).
- [x] **Performance Optimization**:
    - [x] **Skia Warmup**: Triển khai cơ chế tiền xử lý Shader cho Compose Multiplatform trên iOS để giảm thiểu "first-frame jank".
    - [x] **Background Fetch**: Đồng bộ hóa cơ chế `SyncWorker` với iOS Background Tasks (Background App Refresh).

---
**Người phê duyệt:** Principal Architect / Solution Lead
**Ngày cập nhật:** 26/04/2026
- [x] **Jailbreak/Root Detection**: `SecurityChecker` (Android: root binaries, dangerous apps, test-keys build, writable /system, debugger; iOS: Cydia, jailbreak paths, sandbox violation). `SecurityCheckerTest` covers contract + threat aggregation. Wired in `AppViewModel` startup.
- [x] **Snapshot Protection**: `FLAG_SECURE` applied in `MainActivity` for STAGING and PRODUCTION flavors (lines 32–37). DEV/DEMO excluded to support debugging tools.

## 🏗 3c. Observability, Resilience & Sync Hardening

- [x] **Telemetry wired into MVI**: `BaseMviViewModel` now creates an `AppTrace` span per intent via `AppTracer.start("$vmName.intent")`. Span is annotated with `watchdog_killed=true` (>100ms) or `slow=true` (>50ms) and closed with `trace.end()`. Subclasses expose `analyticsTracker` open val — override to receive typed `AnalyticsEvent.SlowIntentDetected` events automatically.
- [x] **X-Trace-ID header**: `TraceId` Ktor plugin added to `NetworkClient.configureClient()` — injects a fresh UUID as `X-Trace-ID` on every HTTP request. Skips if header already set (allows per-call overrides). Enables server-side log correlation with client spans.
- [x] **Outbox Retry Scheduler**: `OutboxRetryScheduler` (exponential backoff: 30s → 2m → 5m → 15m → 1h cap). `OutboxDao.getPendingDueTasks(nowMs)` filters by `nextRetryAt <= nowMs`. `OutboxDao.scheduleRetry(id, nextRetryAt, lastError)` increments retryCount atomically. `AppSyncWorker` replaced `incrementRetryCount` with per-task `scheduleRetry` calls. `OutboxRetrySchedulerTest` — 7 tests: per-retry delays, cap enforcement, monotonic increase, always-in-future invariant.
- [x] **API Contract Testing**: `binary-compatibility-validator` already wired in `MultiplatformApiConventionPlugin`. All 5 feature `:api` modules have committed `.api` snapshot files (`login`, `market`, `portfolio`, `settings`, `user`). CI fails on accidental public surface changes.
- [x] **Certificate Transparency**: `certificateTransparencyInterceptor()` already active in Android `Ktor.kt` for STAGING + PRODUCTION flavors (`environment.flavor != AppFlavor.DEV`). Library: `com.appmattus.certificatetransparency:certificatetransparency-android`.
- [x] **Delta Sync (`since_timestamp`)**: `networkBoundResourceWithTtl()` now accepts optional `sinceTimestampMs: Long? = null`. When provided, it is passed as the `sinceMs` argument to the `fetch` lambda — API layer can use it as `?since=<ms>` to return only modified records, reducing payload for incremental syncs.
- [x] **SwiftLint custom rules** (`.swiftlint.yml`): Two rules — `subscribe_missing_stored` warns whenever `.subscribe()` is called (developer must chain `.stored(in: viewModel)`); `viewmodel_clear_missing` warns when a UIViewController subclass does NOT extend `KMPBaseViewController`.

## 🏗 4. Resilience & Reliability
- [x] **Circuit Breaker**: `CircuitBreaker` in `core:network` with CLOSED/OPEN/HALF_OPEN state machine. Wired into `BaseRemoteDataSource` via optional `circuitBreaker` constructor param. Injectable `Clock` parameter enables deterministic time-travel testing (`CircuitBreakerTest` — 15 tests covering full cycle, concurrent probe isolation, cancellation safety).
- [x] **State Differential Flow**: `distinctState { selector }` API on `BaseMviViewModel` — emits only when selected sub-property changes, prevents unnecessary Compose recompositions.

## 🧪 5. A/B Testing & Feature Flags
- [x] **Typed Feature Toggles**: Extended `FeatureToggleService` with `getString()`, `getLong()`, `trackExposure()`. `FeatureVariant` data class with `Source` (REMOTE / LOCAL_OVERRIDE / DEFAULT). `RemoteFeatureToggleService` uses atomic triple-cache (bool/string/long), exposes `exposureLogger` hook for analytics.
- [x] **OverridableFeatureToggleService**: SecureStorage-backed debug overrides survive app restarts. Priority chain: override → remote → default. Registered as the primary `FeatureToggleService` binding in Koin. 15 tests in `OverridableFeatureToggleServiceTest`.
- [x] **Debug Feature Dashboard**: Compose UI accessible via deep link `kmpbase://debug/features`. Shows all Feature flags with Switch, source badge, per-flag reset, bulk Reset All. `DebugFeatureViewModel` backed by `OverridableFeatureToggleService`. Registered in NavHost and `ViewModelModule`.

## 🚀 6. CI/CD Pipeline
- [x] **CI Quality Gate** (`ci.yml`): 5-stage pipeline — Static Analysis (Spotless → Detekt → Lint → OSV), Android tests + APK size gate, iOS tests + Xcode dry-run, Kover coverage enforcement (80%), E2E + benchmarks (non-blocking).
- [x] **Firebase App Distribution** (`firebase-distribution.yml`): Triggers on every main merge. Automated release notes from git log. Service Account auth via `GOOGLE_APPLICATION_CREDENTIALS`. APK uploaded as artifact with 14-day retention.
- [x] **Production Deploy** (`deploy.yml`): Play Store (Android, ubuntu) + TestFlight (iOS, macos) via Fastlane on `release` branch.

## 📅 Timeline
- **Alpha Exit**: End of April 2026.
- **Beta Entry**: May 2026.
- **Beta Stability Review**: June 2026.

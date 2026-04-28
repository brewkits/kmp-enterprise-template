# Code Coverage Guide — KMP Base

## Tổng quan kiến trúc đo coverage

Đây là điểm khác biệt quan trọng nhất so với Android-only project:
**Không có một tool nào đo được toàn bộ KMP codebase cùng lúc.**
Phải dùng hai công cụ riêng biệt, mỗi cái đo một tầng khác nhau.

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                     KMP Coverage Architecture                               │
├──────────────────────────────────┬──────────────────────────────────────────┤
│         TẦNG 1: Kotlin Logic     │         TẦNG 2: iOS Swift Layer          │
│         Tool: JetBrains Kover    │         Tool: Xcode Code Coverage        │
├──────────────────────────────────┼──────────────────────────────────────────┤
│ ✅ commonMain (shared logic)     │ ✅ Swift glue code (KMPBaseViewController)│
│ ✅ androidMain                   │ ✅ BackgroundSyncManager                  │
│ ✅ MVI ViewModels                │ ✅ NativeCancellable extensions           │
│ ✅ Repositories                  │ ❌ ComposeApp.framework (Kotlin/Native)  │
│ ✅ Network layer                 │    → đo ở Tầng 1                         │
│ ❌ iosMain expect/actual         │                                           │
│    (instrumentation chưa có)     │                                           │
├──────────────────────────────────┼──────────────────────────────────────────┤
│ Threshold: Line ≥ 80%            │ Threshold: Line ≥ 70%                    │
│           Branch ≥ 70%           │ (Swift layer nhỏ hơn, được gate mềm hơn) │
│ CI gate: BLOCKING                │ CI gate: non-blocking (continue-on-error) │
├──────────────────────────────────┼──────────────────────────────────────────┤
│ ./gradlew koverVerify            │ ./scripts/ios_coverage_check.sh          │
│ ./gradlew koverHtmlReport        │ open build/ios-coverage/xcresult         │
└──────────────────────────────────┴──────────────────────────────────────────┘
```

---

## Tầng 1: Kover (Kotlin / Android / CommonMain)

### Cách hoạt động

Kover inject bytecode instrumentation vào **JVM compilation** của các module.
Khi `./gradlew testDebugUnitTest` chạy, Kover đếm từng dòng/branch được thực thi.
`commonMain` được đo **qua Android target** vì Kotlin/Multiplatform compile `commonMain`
thành cả JVM bytecode (Android) lẫn Kotlin/Native (iOS) — Kover chỉ hook được vào JVM.

```
commonMain ─┬─→ JVM bytecode (Android) ──→ [Kover instruments] ──→ Coverage data ✅
            └─→ Kotlin/Native (iOS)    ──→ [No instrumentation]  ──→ No data ❌
```

### Chạy locally

```bash
# Kiểm tra threshold (fail nếu < 80% line hoặc < 70% branch)
./gradlew koverVerify

# Tạo HTML report để xem chi tiết từng file
./gradlew koverHtmlReport
open build/reports/kover/html/index.html

# Tạo XML report (dùng cho SonarQube / Codecov)
./gradlew koverXmlReport

# Chạy tất cả trong một lệnh (khuyên dùng khi review PR)
./scripts/check.sh --full
```

### Cấu hình threshold

Threshold được cấu hình ở `build.gradle.kts` (root):

```kotlin
kover {
    reports {
        verify {
            rule("Line coverage must be ≥ 80%") {
                bound {
                    minValue = 80
                    metric = MetricType.LINE
                    aggregation = AggregationType.COVERED_PERCENTAGE
                }
            }
            rule("Branch coverage must be ≥ 70%") {
                bound {
                    minValue = 70
                    metric = MetricType.BRANCH
                    aggregation = AggregationType.COVERED_PERCENTAGE
                }
            }
        }
    }
}
```

### Code bị exclude khỏi coverage

Các loại code sau không được tính vào coverage vì không có business logic:

| Pattern | Lý do |
|---------|-------|
| `*.di.*Module*` | DI wiring — chỉ là kết nối, không có logic |
| `*Page*`, `*Screen*` | Compose UI — đo bằng screenshot test |
| `*_Impl*`, `*Dao_Impl*` | Room auto-generated |
| `*.model.*`, `*.entity.*` | Data classes — không có logic |
| `@Composable` annotated | Tương tự Compose UI |

Nếu một class bị exclude nhầm, xóa pattern tương ứng trong `build.gradle.kts`.

### Tại sao Branch Coverage quan trọng hơn Line Coverage

```kotlin
// Ví dụ: AppLockManager.onForeground()
fun onForeground() {
    val backgroundTime = lastBackgroundTime ?: return  // Branch A: null → return; B: non-null
    if (backgroundTime.elapsedNow() >= lockTimeoutSeconds.seconds) {  // Branch C: >=; D: <
        _isLocked.value = true
    }
    lastBackgroundTime = null
}
```

**Line coverage = 100%** nếu test gọi `onForeground()` một lần với `lastBackgroundTime != null`
và `elapsed >= timeout`. Trông như covered hoàn toàn.

**Branch coverage = 50%** vì chưa test:
- `lastBackgroundTime == null` → early return (Branch A)
- `elapsed < timeout` → không lock (Branch D)

**Rule:** Với mọi `if`, `when`, `?: return`, `?.let` — cần test cả 2 nhánh.

---

## Tầng 2: Xcode Code Coverage (Swift Layer)

### Tại sao cần Xcode Coverage riêng?

Xcode compile Swift → LLVM IR → machine code. Instrument coverage ở tầng LLVM
bằng `llvm-cov`. Đây là tầng hoàn toàn khác với JVM — Kover không chạm được vào đây.

Swift files trong project này cần được cover:
- `KMPBaseViewController.swift` — lifecycle management, `clear()` on deinit
- `BackgroundSyncManager.swift` — BGTask registration, retry scheduling
- `NativeCancellable+Extensions.swift` — subscription tracking
- `ContentView.swift` — entry point (excluded từ coverage vì là UI glue)

### Setup một lần trong Xcode (bắt buộc trước khi chạy)

Hiện tại project chưa có iOS test target. Thực hiện một lần:

**Bước 1: Thêm test target trong Xcode**
```
File → New → Target → iOS Unit Testing Bundle
  Name: iosAppTests
  Team: (your team)
  Bundle Identifier: com.kmp.base.iosAppTests
  Target to be tested: iosApp
```

**Bước 2: Thêm test files vào target**
```
Trong Xcode Project Navigator:
  Chọn iosAppTests → Build Phases → Compile Sources
  Nhấn + → thêm:
    iosApp/iosAppTests/KMPBaseViewControllerTests.swift
    iosApp/iosAppTests/BackgroundSyncManagerTests.swift
```

**Bước 3: Verify shared scheme có coverage**
```
Product → Scheme → Edit Scheme → Test
  Nhìn vào "Code Coverage" tab:
  ✅ "Gather coverage for" phải được tick
  ✅ Target "iosApp" phải được chọn
```
File scheme đã được cấu hình tự động tại:
`iosApp/iosApp.xcodeproj/xcshareddata/xcschemes/iosApp.xcscheme`

**Bước 4: Chạy test để verify**
```bash
# Trong Xcode: Cmd + U
# Hoặc terminal:
./scripts/ios_coverage_check.sh --report-only
```

### Chạy locally

```bash
# Chạy với threshold mặc định 70%
./scripts/ios_coverage_check.sh

# Custom threshold
./scripts/ios_coverage_check.sh --threshold 80

# Chỉ xem report, không enforce gate
./scripts/ios_coverage_check.sh --report-only

# Mở interactive report trong Xcode
open build/ios-coverage/TestResults.xcresult
```

### Xem coverage trong Xcode GUI

Sau khi chạy test (Cmd + U):
1. `Report Navigator` (Cmd + 9)
2. Chọn test run mới nhất
3. Tab `Coverage`
4. Mở từng file để xem dòng nào chưa được cover (màu đỏ)

---

## Tầng 3: iosMain Kotlin/Native (Chưa đo được)

### Vấn đề

`iosMain` chứa `expect/actual` implementations chạy trực tiếp trên iOS:
- `BiometricAuthManager.kt` (iOS implementation)
- `AesCrypto.kt` (AES-GCM iOS, memory pinning)
- `KVault` integration
- `generateSecureRandomBytes()` (iOS CSPRNG)

Những file này **compile thành Kotlin/Native** (LLVM IR) và không có JVM bytecode.
Kover không thể instrument. Xcode coverage đo Swift, không đo Kotlin/Native.

### Workaround hiện tại

1. **`./gradlew iosSimulatorArm64Test`**: Chạy `commonTest` + `iosMain` trên simulator.
   Tests PASS/FAIL được báo cáo, nhưng **không có coverage data**.
   CI job `ios-check` chạy điều này để đảm bảo logic đúng.

2. **Manual review**: Code `iosMain` được review kỹ hơn trong PR vì không có tự động coverage.
   Mọi `expect/actual` function đều phải có test trong `commonTest` cover path chính.

3. **Future**: JetBrains đang phát triển Kover support cho Kotlin/Native
   (tracking: [KT-56037](https://youtrack.jetbrains.com/issue/KT-56037)).
   Khi available, sẽ thêm vào pipeline tự động.

---

## CI Pipeline

```
┌──────────────────┐    ┌──────────────────┐
│  lint-and-security│    │                  │
│  (ubuntu)         │    │                  │
└────────┬─────────┘    │                  │
         │               │                  │
    ┌────▼────┐    ┌─────▼────┐            │
    │android- │    │ios-check │            │
    │check    │    │(macos)   │            │
    │(ubuntu) │    │· KN test │            │
    └────┬────┘    └────┬─────┘            │
         │              │                  │
    ┌────▼──────────────▼──────┐  ┌───────▼───────┐
    │ coverage (ubuntu)         │  │ ios-coverage  │
    │ · koverVerify (BLOCKING)  │  │ (macos)       │
    │ · Line ≥ 80%              │  │ · xcodebuild  │
    │ · Branch ≥ 70%            │  │ · xcrun xccov │
    │ · HTML + XML upload       │  │ · Line ≥ 70%  │
    └───────────────────────────┘  │ · non-blocking│
                                   └───────────────┘
```

### Artifacts được upload mỗi PR

| Artifact | Nội dung | Download |
|----------|----------|---------|
| `android-kmp-coverage-html` | HTML report Kover | GitHub Actions → run → Artifacts |
| `android-kmp-coverage-xml` | XML cho SonarQube | |
| `ios-coverage-xcresult` | Xcode xcresult bundle | Mở bằng `open *.xcresult` |
| `ios-coverage-report` | Text per-file table | |

---

## Hướng dẫn viết test để tăng coverage

### Pattern 1: FakeTimeSource cho time-based logic

```kotlin
// Thay vì sleep(300_000) trong test — sử dụng injectable TimeSource
private class FakeTimeSource : TimeSource {
    var currentMs: Long = 0L

    override fun markNow() = FakeTimeMark(currentMs, this)

    private class FakeTimeMark(val markedAt: Long, val source: FakeTimeSource) : TimeMark() {
        override fun elapsedNow() = (source.currentMs - markedAt).milliseconds
    }
}

// Test
fun `locks when background exceeds 5 minutes`() = runTest {
    val time = FakeTimeSource()
    val manager = AppLockManager(lockTimeoutSeconds = 300L, timeSource = time)
    manager.onBackground()
    time.currentMs += 301_000L  // fast-forward 5 min 1 sec
    manager.onForeground()
    assertTrue(manager.isLocked.value)
}
```

### Pattern 2: Test cả hai nhánh của sealed class / when

```kotlin
// BAD: chỉ test success path
fun `repository returns data`() = runTest {
    coEvery { api.getData() } returns Response.success(data)
    val result = repository.fetch()
    assertTrue(result is DataResult.Success)
}

// GOOD: test failure path cũng
fun `repository maps 401 to Unauthorized`() = runTest {
    coEvery { api.getData() } throws HttpException(Response.error<Any>(401, ...))
    val result = repository.fetch()
    assertTrue(result is DataResult.Error)
    assertEquals(ErrorSeverity.CRITICAL, (result as DataResult.Error).error.severity)
}
```

### Pattern 3: Turbine cho Flow coverage

```kotlin
// Đảm bảo mọi emission path được cover
fun `connection state transitions through full lifecycle`() = runTest {
    val repo = FakeMarketRepository()
    val vm = MarketViewModel(repo, testDispatcher, sampleIntervalMs = 0L)

    vm.state.test {
        assertEquals(WebSocketConnectionState.Disconnected, awaitItem().connectionState)

        repo.setConnectionState(WebSocketConnectionState.Connecting)
        assertEquals(WebSocketConnectionState.Connecting, awaitItem().connectionState)

        repo.setConnectionState(WebSocketConnectionState.Connected)
        assertEquals(WebSocketConnectionState.Connected, awaitItem().connectionState)

        cancelAndIgnoreRemainingEvents()
    }
}
```

### Pattern 4: iOS — test deinit lifecycle

```swift
// Đây là pattern quan trọng nhất cho iOS KMP layer
func test_clear_isCalledOnDeinit() {
    let viewModel = FakeViewModel()
    var vc: KMPBaseViewController<FakeViewModel>? = KMPBaseViewController(viewModel: viewModel)

    XCTAssertEqual(viewModel.clearCallCount, 0)

    vc = nil  // trigger deinit

    XCTAssertEqual(viewModel.clearCallCount, 1, "Memory leak: clear() not called")
}
```

---

## FAQ

**Q: Kover báo 75% nhưng tôi thấy code của mình đã được test rồi?**

A: Kiểm tra xem class đó có bị exclude bởi filter pattern không.
Mở `build/reports/kover/html/index.html` → tìm file → xem dòng nào màu đỏ.

**Q: `koverVerify` fail nhưng tôi không muốn viết test cho generated code?**

A: Thêm class pattern vào `excludes.classes(...)` trong `build.gradle.kts`.
Chỉ exclude code thật sự không có logic (generated, UI-only, config).

**Q: iOS coverage script báo "No test target" và exit 0 — có đúng không?**

A: Đúng — `continue-on-error: true` nên CI không fail. Nhưng hãy setup test target
(xem hướng dẫn "Setup một lần trong Xcode") để gate này có tác dụng thực sự.

**Q: `iosMain` BiometricAuthManager có được cover không?**

A: Không — đây là Kotlin/Native code, chưa có tool đo được.
Compensate bằng cách viết integration test thủ công trên device thật,
và đảm bảo `commonMain` interface được cover 100% bởi commonTest.

**Q: Khi nào flip `ios-coverage: continue-on-error` thành `false`?**

A: Sau khi:
1. iosAppTests target đã được thêm vào project.pbxproj
2. `./scripts/ios_coverage_check.sh` chạy thành công locally
3. CI ios-coverage job đã pass ít nhất 3 consecutive runs

Sau đó đổi `continue-on-error: true` → `false` trong `.github/workflows/ci.yml`.

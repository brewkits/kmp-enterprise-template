# Review: core:telemetry — Memory Leak Canary & Performance Monitor

**Ngày review:** 2026-04-28
**Scope:** `core/telemetry` — `LeakTracker`, `LeakCanaryBridge`, `PerformanceMonitor`, `IosFrameProfiler`

---

## Kết quả tổng quan

| Hạng mục | Trạng thái |
|---|---|
| Bug iOS runtime crash (`@ObjCAction`) | FIXED |
| Bug coroutine leak (`PerformanceMonitor`) | FIXED |
| Bug double-start không guard | FIXED |
| Test coverage `LeakTracker` | FIXED — `LeakTrackerTest.kt` |
| Test coverage `PerformanceMonitor` | FIXED — `PerformanceMonitorTest.kt` |
| **Action items thủ công** | **PENDING — xem bên dưới** |

---

## Bugs đã fix

### Bug 1 — `IosFrameProfiler`: Silent crash ở iOS runtime

**File:** `core/telemetry/src/iosMain/.../FrameProfiler.kt`

**Vấn đề 1 — `@ObjCAction` thiếu:**
`CADisplayLink` dispatch selector qua ObjC runtime. Method Kotlin phải được đăng ký trong ObjC runtime dưới đúng selector name `"onFrame:"`. Không có `@ObjCAction` → selector không tồn tại → callback không bao giờ được gọi (hoặc EXC_BAD_ACCESS).

```kotlin
// Trước (sai — method không visible với ObjC runtime)
fun onFrame(link: CADisplayLink) { callback(link.duration) }

// Sau (đúng)
@OptIn(BetaInteropApi::class)
@ObjCAction
fun onFrame(link: CADisplayLink) { callback(link.duration) }
```

**Vấn đề 2 — Strong reference bị thiếu:**
`DisplayLinkTarget` chỉ được giữ bởi biến local trong `start()`. Khi function return, Kotlin GC có thể thu hồi object. `CADisplayLink` dùng ARC (hệ thống GC riêng biệt của Apple) — nó giữ ObjC reference nhưng không ngăn được Kotlin GC. Kết quả: target bị collect, callback trỏ vào dangling pointer.

```kotlin
// Thêm field-level reference để giữ object sống
private var displayLinkTarget: DisplayLinkTarget? = null

override fun start() {
    val target = DisplayLinkTarget { ... }
    displayLinkTarget = target  // strong ref — ngăn K/N GC
    displayLink = CADisplayLink.displayLinkWithTarget(target = target, ...)
}

override fun stop() {
    displayLink?.invalidate()
    displayLink = null
    displayLinkTarget = null  // release khi không cần nữa
}
```

---

### Bug 2+4 — `PerformanceMonitor`: Coroutine leak + missing idempotency guard

**File:** `core/telemetry/src/commonMain/.../PerformanceMonitor.kt`

**Vấn đề:** Mỗi lần `start()` được gọi, 2 collector coroutines được launch vào `appScope` mà không có cách cancel. `stop()` không có reference đến chúng. Sau N lần start/stop cycle: 2N orphaned coroutines.

**Fix:**
- Track tất cả coroutines trong một `private var monitorJob: Job?` (parent job với 2 child launches)
- Idempotency guard: `if (monitorJob?.isActive == true) return`
- `stop()` gọi `monitorJob?.cancel(); monitorJob = null`

---

### Bug 3 — Missing tests

Đã viết test đầy đủ:

**`LeakTrackerTest.kt`** (5 tests):
- `FakeLeakTracker` stub
- `LeakCanaryBridgeTest`: delegate đúng tracker, swap tracker
- `RealLeakTrackerTest`: timing gate 6999ms, leak report khi strong ref còn, name đúng

**`PerformanceMonitorTest.kt`** (9 tests):
- `FakeFrameProfiler` stub với `emit(ms)` helper
- `start()` gọi profiler.start()
- `stop()` gọi profiler.stop() và cancel collectors
- Idempotent start (double call = no-op)
- Double-stop không crash
- Restart sau stop hoạt động đúng
- `averageFps` khởi tạo = 60.0
- `averageFps` ~60fps sau 60 frames × 16.67ms
- `averageFps` ~30fps sau 60 frames × 33.33ms

---

## Phần implementation tốt (không cần sửa)

- `RealLeakTracker` injectable `reporter` lambda — pattern đúng, testable mà không cần subclassing
- `expect/actual` WeakReference split: Android dùng `java.lang.ref.WeakReference`, iOS dùng `kotlin.native.ref.WeakReference` với `@OptIn(ExperimentalNativeApi::class)` — đúng cả hai platform
- `LeakCanaryBridge` singleton decoupling — cho phép `core:common` watch objects mà không phụ thuộc `core:telemetry`
- `gracePeriodMs` + `postGcCheckMs` configurable — cho phép tests dùng `advanceTimeBy` trực tiếp thay vì sleep thật

---

## ACTION ITEMS — Cần làm thủ công

> Các mục này KHÔNG thể được tự động hóa bởi script — cần thao tác tay.

### 1. Dependency Guard Baseline (BLOCKING cho CI)

**Khi nào:** Sau khi thêm `ktor-client-websockets` vào `core:network/build.gradle.kts`
**Triệu chứng CI sẽ fail:** `Dependency Guard check failed`

```bash
./gradlew :composeApp:dependencyGuardBaseline
git add composeApp/dependencies/releaseRuntimeClasspath.txt
git commit -m "chore: update dependency guard baseline after adding ktor-websockets"
```

### 2. iOS Test Target — Xcode setup (một lần duy nhất)

**Tại sao chưa làm:** `iosAppTests/` Swift test files đã được tạo nhưng chưa được đăng ký vào `project.pbxproj`.

**Các bước:**
1. Mở `iosApp/iosApp.xcodeproj` trong Xcode
2. `File → New → Target → iOS Unit Testing Bundle`
3. Đặt tên target: `iosAppTests`
4. Kéo 2 file vào target:
   - `iosApp/iosAppTests/KMPBaseViewControllerTests.swift`
   - `iosApp/iosAppTests/BackgroundSyncManagerTests.swift`
5. Verify scheme: `Product → Scheme → iosApp` → Test tab → `iosAppTests` phải xuất hiện

**Sau khi làm xong**, đổi CI flag trong workflow:
```yaml
# Trước
- name: iOS Coverage Check
  continue-on-error: true   # ← tạm thời vì test target chưa register

# Sau (khi đã setup xong)
- name: iOS Coverage Check
  continue-on-error: false  # ← enforce threshold
```

### 3. Kover Filter Tuning (RECOMMENDED sau khi chạy lần đầu)

**Mục tiêu:** Xác nhận filter patterns không exclude nhầm business logic.

```bash
./gradlew koverHtmlReport
open build/reports/kover/html/index.html
```

Kiểm tra: các class trong `commonMain` có business logic (ViewModels, Repositories, UseCases) phải xuất hiện trong report với coverage > 0. Nếu một class bị thiếu hoàn toàn, kiểm tra lại filter pattern trong root `build.gradle.kts`:

```kotlin
kover {
    reports {
        filters {
            excludes {
                // Kiểm tra các pattern này không "nuốt" class thật
                classes("*.di.*Module*", "*Page*", "*_Impl*", ...)
            }
        }
    }
}
```

---

## Tham khảo

- `core/telemetry/src/iosMain/.../FrameProfiler.kt` — CADisplayLink + @ObjCAction
- `core/telemetry/src/commonMain/.../PerformanceMonitor.kt` — monitorJob lifecycle
- `core/telemetry/src/commonMain/.../LeakTracker.kt` — injectable reporter
- `core/telemetry/src/commonTest/.../LeakTrackerTest.kt` — test suite
- `core/telemetry/src/commonTest/.../PerformanceMonitorTest.kt` — test suite
- `doc/guides/CODE_COVERAGE_GUIDE.md` — kiến trúc 3-tier coverage tổng thể
- `scripts/ios_coverage_check.sh` — script chạy Xcode coverage

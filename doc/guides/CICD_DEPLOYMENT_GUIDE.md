# CI/CD & Deployment Guide

Hướng dẫn đầy đủ về pipeline CI/CD trong `kmp_base`: từ code review đến tay người dùng.

---

## 1. Tổng quan 3 pipeline

| File | Trigger | Mục đích |
|---|---|---|
| `ci.yml` | Push/PR vào `main` | Quality Gate — chặn code xấu trước khi merge |
| `firebase-distribution.yml` | Push vào `main` | Internal distribution — QA nhận APK tự động |
| `deploy.yml` | Push vào `release` | Production — Play Store (Android) + TestFlight (iOS) |

---

## 2. CI Quality Gate (`ci.yml`)

### Stage 1 — Static Analysis (Fast Fail, ~2 phút)

Chạy trên `ubuntu-latest`. Mục tiêu: **dừng sớm nếu code không đạt chuẩn cơ bản**.

```
Spotless → Detekt → Android Lint → OSV Dependency Scan
```

**Tại sao Spotless đứng đầu?** Chi phí tăng dần: format check (~10s) < detekt (~30s) < lint (~2min) < tests (~10min). Nếu developer quên chạy `spotlessApply`, CI báo lỗi ở giây thứ 10 thay vì tốn 10 phút.

Chạy local trước khi push:
```bash
./gradlew spotlessApply       # tự fix format
./gradlew detekt              # kiểm tra MVI rules, naming conventions
./gradlew lintDebug           # Android specific checks
```

### Stage 2 — Verification (Parallel, ~10 phút mỗi job)

Hai job chạy song song sau Stage 1:

**`android-check` (ubuntu-latest)**
- SSL pin validation (block placeholder pins trên staging/prod)
- `testDebugUnitTest` — tất cả Android unit tests
- `assembleDebug` — đảm bảo không lỗi linking
- APK size gate: fail nếu > 30 MB

**`ios-check` (macos-latest)**
- `allTests` — common + iOS tests
- Xcode dry-run build (không sign, chỉ kiểm tra compile)

### Stage 3 — Coverage Gate (sau khi cả 2 Stage 2 pass)

```bash
./gradlew koverVerify koverXmlReport koverHtmlReport
```

Threshold hiện tại: **80%** (cấu hình trong root `build.gradle.kts`).

Pipeline **fail** nếu coverage dưới ngưỡng. HTML report được upload như artifact — download và mở `index.html` để xem từng dòng code nào chưa được cover.

```bash
# Kiểm tra coverage local:
./gradlew koverVerify       # fail nếu dưới 80%
./gradlew koverHtmlReport   # mở build/reports/kover/html/index.html
```

### Stage 4-5 — Non-blocking (continue-on-error: true)

E2E tests (Maestro) và Performance benchmarks — không block merge, chỉ ghi nhận kết quả.

---

## 3. Firebase App Distribution (`firebase-distribution.yml`)

Chạy tự động sau mỗi merge vào `main`. QA và stakeholders nhận email với download link, không cần hỏi developer.

### Luồng thực thi

```
1. Inject secrets (Service Account + google-services.json)
2. Generate release notes từ git log kể từ tag cuối
3. assembleDebug + appDistributionUploadDebug
4. APK size warning (non-blocking, cảnh báo nếu > 50 MB)
5. Upload APK làm artifact (lưu 14 ngày)
6. Cleanup service account key
```

### GitHub Secrets cần cấu hình

| Secret | Giá trị |
|---|---|
| `FIREBASE_APP_ID` | App ID từ Firebase Console → Project Settings → Your Apps (dạng `1:xxx:android:xxx`) |
| `FIREBASE_SERVICE_ACCOUNT_BASE64` | Service Account JSON encode base64 |
| `GOOGLE_SERVICES_BASE64` | `google-services.json` encode base64 |

Encode file thành base64:
```bash
base64 -i firebase-auth.json | pbcopy         # macOS — copy vào clipboard
base64 -w 0 firebase-auth.json | xclip        # Linux
[Convert]::ToBase64String([IO.File]::ReadAllBytes("firebase-auth.json")) | clip  # Windows
```

### Tạo Service Account

1. Firebase Console → Project Settings → Service Accounts
2. Manage service account permissions → Tạo Service Account mới
3. Cấp role: **Firebase App Distribution Admin**
4. Tạo JSON Key, download về
5. Base64 encode và lưu vào GitHub Secret `FIREBASE_SERVICE_ACCOUNT_BASE64`

### Release Notes tự động

```yaml
LAST_TAG=$(git describe --tags --abbrev=0 2>/dev/null || echo "")
if [ -n "$LAST_TAG" ]; then
    git log "${LAST_TAG}..HEAD" --oneline --no-merges > changelog.txt
else
    git log -10 --oneline --no-merges > changelog.txt
fi
```

QA nhận được danh sách commit trong email notification. Nếu muốn custom format, sửa bước này.

### Gradle config (trong `composeApp/build.gradle.kts`)

```kotlin
getByName("debug") {
    configure<com.google.firebase.appdistribution.gradle.AppDistributionExtension> {
        artifactType = "APK"
        groups = "internal-qa"     // Tester group tạo trong Firebase Console
        releaseNotesFile = "changelog.txt"
        val appId = System.getenv("FIREBASE_APP_ID")
            ?: (project.findProperty("firebase.app.id") as? String)
        if (appId != null) this.appId = appId
    }
}
```

Thêm `firebase.app.id=1:xxx:android:xxx` vào `local.properties` để test distribution local.

---

## 4. Production Deploy (`deploy.yml`)

Trigger: push vào `release` branch. Dùng Fastlane.

**Android** (ubuntu-latest):
- Decode Keystore từ `KEYSTORE_BASE64` secret
- `fastlane android beta` → upload lên Play Store internal testing track

**iOS** (macos-latest, bắt buộc — chỉ macOS mới build được iOS):
- `fastlane match appstore --readonly` → install certificates từ Match repo
- `fastlane ios beta` → upload lên TestFlight

---

## 5. Luồng làm việc đầy đủ

```
Developer → tạo PR
    ↓
CI Quality Gate chạy (lint + tests + coverage)
    ↓
Code review + approved
    ↓
Merge vào main
    ↓
Firebase Distribution chạy (~8 phút)
    ↓
QA nhận email với APK download link
    ↓
QA test, feedback
    ↓
(Khi stable) merge main → release
    ↓
Play Store + TestFlight deploy chạy
    ↓
Users nhận bản cập nhật
```

---

## 6. Troubleshooting

**`spotlessCheck` fail**: Chạy `./gradlew spotlessApply` local trước khi push.

**`koverVerify` fail**: Xem HTML report (`build/reports/kover/html/index.html`) để tìm class nào thiếu test. Thêm test hoặc exclude class nếu là generated code.

**`appDistributionUploadDebug` fail với auth error**: Kiểm tra `FIREBASE_SERVICE_ACCOUNT_BASE64` secret có đúng format base64 không. Kiểm tra Service Account có role `Firebase App Distribution Admin`.

**APK size gate fail**: Kiểm tra asset nào được thêm gần đây. Dùng Android Studio → Build → Analyze APK để xem breakdown.

**iOS Xcode build fail**: Kiểm tra Xcode version trên `macos-latest` có match với project requirements không. Thêm `- uses: maxim-lobanov/setup-xcode@v1` nếu cần pin version.

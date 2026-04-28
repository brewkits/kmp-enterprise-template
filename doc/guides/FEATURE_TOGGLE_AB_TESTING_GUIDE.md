# Feature Toggle & A/B Testing Guide

Hướng dẫn sử dụng hệ thống Feature Flag và A/B Testing trong `kmp_base`.

---

## 1. Kiến trúc tổng quan

Hệ thống sử dụng **Chain of Responsibility** với 3 lớp ưu tiên:

```
OverridableFeatureToggleService   ← lớp ngoài cùng, debug overrides
  └─> RemoteFeatureToggleService  ← đọc từ Firebase Remote Config
        └─> LocalFeatureToggleService ← giá trị mặc định (default)
```

Mỗi lớp chỉ trả lời khi lớp trên không có giá trị. Toàn bộ được inject qua Koin; feature consumer chỉ biết `FeatureToggleService`.

### Các class chính

| Class | Vai trò |
|---|---|
| `FeatureToggleService` | Interface chung — tất cả consumer inject type này |
| `Feature` | Enum khai báo tất cả flag: key, defaultBool/String/Long |
| `FeatureVariant` | Snapshot của một flag tại thời điểm cụ thể, bao gồm source |
| `RemoteFeatureToggleService` | Đọc từ `RemoteConfigProvider`, cache atomic, A/B exposure hook |
| `OverridableFeatureToggleService` | Debug overrides lưu vào `SecureStorage`, survive app restart |
| `LocalFeatureToggleService` | In-memory defaults dùng atomicfu |

---

## 2. Khai báo Feature Flag mới

Thêm vào enum `Feature` trong `FeatureToggleService.kt`:

```kotlin
enum class Feature(
    val key: String,
    val defaultBool: Boolean = false,
    val defaultString: String? = null,
    val defaultLong: Long? = null,
) {
    DARK_MODE("dark_mode", defaultBool = false),
    CHAT_MODULE("chat_module", defaultBool = false),
    PROMO_BANNER_COLOR("variant_promo_color", defaultString = "blue"),
    MAX_RETRY_COUNT("config_max_retry", defaultLong = 3L),

    // Thêm flag mới tại đây — default nên là "tắt" (false / null)
    NEW_CHECKOUT_FLOW("new_checkout_flow", defaultBool = false),
}
```

Quy tắc đặt tên key:
- Boolean feature: `feature_name` (ví dụ `chat_module`)
- A/B variant string: `variant_xxx` (ví dụ `variant_promo_color`)
- Config value: `config_xxx` (ví dụ `config_max_retry`)

---

## 3. Đọc flag trong ViewModel / Repository

```kotlin
class CheckoutViewModel(
    private val featureToggleService: FeatureToggleService,
) : BaseMviViewModel<...>(...) {

    fun onCheckoutOpened() = execute {
        val useNewFlow = featureToggleService.isEnabled(Feature.NEW_CHECKOUT_FLOW)

        if (useNewFlow) {
            // Track A/B exposure — gọi khi UI THỰC SỰ hiển thị variant,
            // không phải khi flag được đọc.
            featureToggleService.trackExposure(Feature.NEW_CHECKOUT_FLOW)
            reduce { copy(showNewCheckout = true) }
        } else {
            reduce { copy(showNewCheckout = false) }
        }
    }
}
```

**Quan trọng**: Gọi `trackExposure()` khi UI element của variant thực sự hiển thị, không phải khi `isEnabled()` được gọi. Nếu user không bao giờ thấy variant (màn hình chưa mở), không được tính vào phân tích A/B.

---

## 4. A/B Testing — Typed Variants

Với A/B test phức tạp hơn boolean, dùng `getString()` hoặc `getLong()`:

```kotlin
// Remote Config trả về: "blue" | "red" | "green"
val bannerColor = featureToggleService.getString(Feature.PROMO_BANNER_COLOR)

// Remote Config trả về số lần retry
val maxRetry = featureToggleService.getLong(Feature.MAX_RETRY_COUNT)
```

Trên Firebase Console, set giá trị theo key tương ứng (`variant_promo_color`, `config_max_retry`). `RemoteFeatureToggleService` tự populate 3 cache (bool/string/long) khi `refresh()`.

---

## 5. Exposure Logger — Gửi dữ liệu lên Analytics

Khi gọi `trackExposure()`, service sẽ tạo một `FeatureVariant` snapshot và gọi `exposureLogger`:

```kotlin
// Wire trong androidModule.kt (khi Firebase Analytics được cấu hình đầy đủ):
RemoteFeatureToggleService(
    remote = get(),
    local = LocalFeatureToggleService(),
    exposureLogger = { feature, variant ->
        analytics.logEvent("feature_exposure") {
            param("feature_key", feature.key)
            param("bool_value", variant.boolValue.toString())
            param("source", variant.source.name)  // REMOTE | LOCAL_OVERRIDE | DEFAULT
            variant.stringValue?.let { param("string_value", it) }
        }
    }
)
```

`FeatureVariant.Source` cho biết giá trị đến từ đâu, hữu ích khi debug tại sao một user thấy variant sai.

---

## 6. Debug Feature Dashboard

Trong bản Debug, mở dashboard bằng deep link:

```
adb shell am start -W -a android.intent.action.VIEW \
  -d "kmpbase://debug/features" com.kmp.base
```

Dashboard hiển thị tất cả flags với:
- Switch để toggle boolean override
- Hiển thị giá trị đang resolve (từ source nào)
- Badge **OVERRIDDEN** khi có local override đang active
- Reset button từng flag hoặc "Reset All"

Override được lưu vào `SecureStorage` (Android Keystore / iOS Keychain) — tồn tại qua app restart cho đến khi bị xóa thủ công.

### Override priority trong Debug

```
Local override (SecureStorage)
  → Remote config (Firebase)
    → Default trong Feature enum
```

Override không ảnh hưởng đến Production vì `OverridableFeatureToggleService.setBoolOverride()` chỉ ghi vào `SecureStorage` của device đó.

---

## 7. Refresh lifecycle

`FeatureToggleService.refresh()` được gọi tự động:
- Lần đầu khi app khởi động (`AppLifecycleHandler.LaunchedEffect`)
- Mỗi khi app từ background lên foreground (`AppViewModel.onAppForeground()`)

`loadOverrides()` (chỉ `OverridableFeatureToggleService`) được gọi một lần duy nhất khi `AppViewModel` khởi tạo, load tất cả override từ SecureStorage vào memory.

---

## 8. Testing

Dùng `LocalFeatureToggleService` hoặc tạo `Fake` implement `FeatureToggleService`:

```kotlin
class FakeFeatureToggleService(
    private val overrides: Map<Feature, Boolean> = emptyMap()
) : FeatureToggleService {
    override fun isEnabled(feature: Feature) = overrides[feature] ?: false
}

// Trong test:
val viewModel = CheckoutViewModel(
    featureToggleService = FakeFeatureToggleService(
        mapOf(Feature.NEW_CHECKOUT_FLOW to true)
    )
)
```

Xem `OverridableFeatureToggleServiceTest.kt` cho ví dụ test đầy đủ với `FakeSecureStorage`.

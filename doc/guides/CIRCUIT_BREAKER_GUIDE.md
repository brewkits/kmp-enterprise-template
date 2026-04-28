# Circuit Breaker Guide

Hướng dẫn sử dụng `CircuitBreaker` trong `core:network` để bảo vệ API calls khỏi lỗi dây chuyền (cascading failures).

---

## 1. Tại sao cần Circuit Breaker?

Khi một server bị quá tải hoặc down, mỗi request sẽ timeout sau vài giây. Nếu app tiếp tục gửi request bình thường:

- 100 user gửi 100 request → mỗi request đợi 30s → 100 threads/coroutines bị block
- Server nhận thêm tải → càng chậm hơn → lỗi dây chuyền

Circuit Breaker giải quyết bằng cách **fail fast** ngay lập tức khi biết server đang gặp vấn đề, thay vì đợi timeout.

---

## 2. State machine

```
        failure × N          resetTimeout elapsed
  CLOSED ──────────> OPEN ──────────────────────> HALF_OPEN
    ^                                                  |
    |          probe success                           |
    └──────────────────────────────────────────────────┘
                        probe failure
                   HALF_OPEN ──────> OPEN
```

| State | Ý nghĩa | Hành vi |
|---|---|---|
| **CLOSED** | Bình thường | Request đi qua, đếm failure liên tiếp |
| **OPEN** | Server đang lỗi | Reject ngay bằng `CircuitOpenException`, không hit network |
| **HALF_OPEN** | Đang probe recovery | Cho phép **đúng 1** request thăm dò; các request khác bị block |

---

## 3. Sử dụng trong DataSource

```kotlin
class PaymentRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
) : BaseRemoteDataSource(
    networkClient,
    errorNormalizer,
    // Chỉ truyền circuitBreaker cho endpoint quan trọng.
    // Pass null (default) cho endpoint đọc không quan trọng.
    circuitBreaker = CircuitBreaker(
        name = "payment",
        failureThreshold = 3,      // Mở sau 3 lỗi liên tiếp
        resetTimeoutMs = 30_000L,  // Thử lại sau 30 giây
    )
)
```

`BaseRemoteDataSource` tự động wrap mọi call trong circuit breaker khi được cung cấp. Khi circuit OPEN, nó trả về `NetworkResult.Error(code = 503)` mà không hit network.

---

## 4. Koin injection cho shared breaker

Nếu nhiều DataSource bảo vệ cùng một server, dùng chung một `CircuitBreaker` instance:

```kotlin
// Trong networkModule hoặc featureModule:
single<CircuitBreaker>(named("payment_breaker")) {
    CircuitBreaker(name = "payment", failureThreshold = 3, resetTimeoutMs = 30_000)
}

// DataSource:
class PaymentRemoteDataSource(
    networkClient: NetworkClient,
    errorNormalizer: ErrorNormalizer,
    @Named("payment_breaker") circuitBreaker: CircuitBreaker,
) : BaseRemoteDataSource(networkClient, errorNormalizer, circuitBreaker = circuitBreaker)
```

Sharing instance đảm bảo 1 DataSource trip sẽ bảo vệ cả DataSource khác cùng server.

---

## 5. Xử lý CircuitOpenException trong UI

```kotlin
// Trong ViewModel:
launchEffect {
    when (val result = paymentRepository.processPayment(request)) {
        is NetworkResult.Success -> { /* ... */ }
        is NetworkResult.Error -> {
            if (result.code == 503) {
                // CircuitBreaker đang OPEN — server đang gặp vấn đề
                postSideEffect(SideEffect.ShowRetryLater)
            } else {
                postSideEffect(SideEffect.ShowError(result.message))
            }
        }
    }
}
```

---

## 6. HALF_OPEN — Bảo vệ concurrent probe

Khi nhiều coroutine cùng thử trong HALF_OPEN:

```
Coroutine 1: currentState() = HALF_OPEN → probeInFlight = true → chạy block
Coroutine 2: currentState() = HALF_OPEN → probeInFlight = true → CircuitOpenException
Coroutine 3: currentState() = HALF_OPEN → probeInFlight = true → CircuitOpenException
```

Chỉ duy nhất 1 request được "thăm dò". Điều này ngăn server bị tấn công thêm khi vừa hồi phục.

---

## 7. CancellationException — Không được tính là failure

```kotlin
// User bấm Back giữa chừng → request bị cancel
// CircuitBreaker KHÔNG tăng failureCount
// probeInFlight được reset → lần sau vẫn có thể probe
```

Nếu tính cancellation là failure, user chỉ cần bấm Back vài lần là trip circuit — đây là hành vi sai.

---

## 8. Testing với FakeClock (Time Travel)

Inject `Clock` để test time-sensitive transitions mà không cần `delay()` thực:

```kotlin
private class FakeClock : Clock {
    var currentMillis = 0L
    override fun now() = Instant.fromEpochMilliseconds(currentMillis)
}

@Test
fun `opens after failureThreshold`() = runTest {
    val clock = FakeClock()
    val cb = CircuitBreaker("test", failureThreshold = 2, resetTimeoutMs = 1_000, clock = clock)

    repeat(2) { runCatching { cb.execute<Unit> { throw RuntimeException() } } }
    assertEquals(CircuitBreaker.State.OPEN, cb.currentState())

    clock.currentMillis += 1_000  // "nhảy" 1 giây — không cần delay()
    assertEquals(CircuitBreaker.State.HALF_OPEN, cb.currentState())
}
```

Xem `CircuitBreakerTest.kt` cho full test suite: CLOSED→OPEN, OPEN→HALF_OPEN, HALF_OPEN→CLOSED/OPEN, concurrent probe isolation, cancellation safety, full cycle.

---

## 9. Khi nào nên dùng Circuit Breaker?

| Endpoint | Dùng? | Lý do |
|---|---|---|
| Thanh toán, Auth | **Bắt buộc** | Critical path, không được gây cascade |
| Search, Recommendation | Nên | Degradation graceful tốt hơn timeout |
| Static config | Không cần | Có cache, failure ít quan trọng |
| Health check / Ping | Không | Tự nó là endpoint kiểm tra health |

Rule of thumb: bất kỳ endpoint nào mà failure liên tiếp sẽ làm app unusable → dùng Circuit Breaker.

---

## 10. Manual reset

```kotlin
// Dùng trong debug console hoặc admin panel:
circuitBreaker.reset()
// → CLOSED ngay lập tức, không cần đợi resetTimeout
```

# 🤝 Tài liệu Đồng bộ Tinh hoa Kiến trúc: Flutter -> KMP (Review & Advanced Insights)

Tài liệu này tổng hợp các cải tiến quan trọng được chuyển giao từ dự án **Flutter Base (Industrial)** sang **KMP Base**, kèm theo các phân tích kỹ thuật chuyên sâu (Advanced Insights) dựa trên mã nguồn thực tế.

---

## 1. Tầng UseCase (Domain Layer) & Business Isolation 🏗️
*   **Thực tế mã nguồn (`LoginUseCase.kt`):** 
    *   Sử dụng `operator fun invoke` để cho phép gọi UseCase như một hàm (`useCase(...)`), giúp code ở ViewModel cực kỳ gọn gàng.
    *   Kết hợp `Flow.transform` để thực hiện side-effects (lưu token) ngay sau khi có kết quả Success từ Repository.
*   **Kỹ thuật liên quan (Advanced Insights):**
    *   **Single Responsibility Principle (SRP):** Bằng cách đưa logic `tokenProvider.updateAccessToken` vào UseCase, Repository giờ đây hoàn toàn "ngây thơ" (stateless). Nó không cần biết token được lưu ở đâu, chỉ cần biết gọi API.
    *   **Domain Validation:** Validation (kiểm tra email) thực hiện ngay tại UseCase sử dụng `flow { emit(...) }`. Điều này ngăn chặn việc tiêu tốn tài nguyên mạng cho các request chắc chắn thất bại.

## 2. Chiến lược Zero-Jank UI & Background Operations ⚡
*   **Thực tế mã nguồn (`BaseMviViewModel.kt` & `BaseRemoteDataSource.kt`):**
    *   Mọi Intent trong MVI được kiểm soát bởi một **Watchdog** (mặc định 500ms). Nếu một thao tác trong `execute { }` làm treo Queue quá lâu, hệ thống sẽ log một Fatal Error kèm Stacktrace.
    *   Tự động hóa việc encode/decode JSON trên `Dispatchers.Default` (Thread chuyên dụng cho tính toán CPU) thay vì `Dispatchers.Main`.
*   **Kỹ thuật liên quan (Advanced Insights):**
    *   **Sequential Intent Processing:** MVI sử dụng `Channel(BUFFERED)` để xử lý Intent theo thứ tự. Điều này loại bỏ hoàn toàn **Race Condition** trên State UI - một lỗi cực kỳ phổ biến trong lập trình mobile.
    *   **Serialization Debouncing:** Cơ chế `saveState` trong ViewModel sử dụng delay (300ms) để tránh việc ghi file (Disk IO) liên tục mỗi khi State thay đổi nhỏ, giúp tiết kiệm pin và tài nguyên.

## 3. LRU HttpClient Cache & Multi-platform Compatibility 🚀
*   **Thực tế mã nguồn (`NetworkClient.kt`):**
    *   Triển khai `customClientCache` bằng `LinkedHashMap` thủ công.
    *   **Lưu ý quan trọng:** Không dùng các hàm Java-specific (`removeEldestEntry`) để đảm bảo code biên dịch được trên cả iOS (Kotlin Native).
*   **Kỹ thuật liên quan (Advanced Insights):**
    *   **Memory Management:** Mỗi `HttpClient` của Ktor tiêu tốn tài nguyên cho thread pool và bộ đệm. Giới hạn 10 instances (LRU) là "con số vàng" để cân bằng giữa hiệu suất và RAM.
    *   **Thread-Safety:** Sử dụng `Mutex.withLock` để bảo vệ Cache. Trong môi trường đa luồng của mobile, việc hai luồng cùng tạo Client cho một URL có thể gây rò rỉ bộ nhớ nếu không được khóa (lock) cẩn thận.

## 4. Resilience & Race Condition Guards (Network Layer) 🛡️
*   **Thực tế mã nguồn (`NetworkClient.kt`):**
    *   Sử dụng `logoutMutex` và `isLoggingOut` flag để bảo vệ luồng 401 (Unauthorized).
*   **Kỹ thuật liên quan (Advanced Insights):**
    *   **The 401 Avalanche:** Khi Token hết hạn, 10 request song song sẽ cùng nhận về lỗi 401. Nếu không có Mutex Guard, app sẽ hiện 10 thông báo lỗi hoặc trigger 10 luồng Logout đồng thời. Cơ chế này đảm bảo chỉ request đầu tiên "chiến thắng" mới được xử lý Logout.
    *   **Idempotency & Retries:** Tài liệu thực tế cho thấy hệ thống chỉ tự động retry với các phương thức `GET/HEAD` (idempotent). Các phương thức `POST/PUT` tuyệt đối không tự retry để tránh việc người dùng bị trừ tiền 2 lần do timeout mạng.

## 5. Global MviObserver & Observability 🌍
*   **Thực tế mã nguồn (`MviObserver.kt`):**
    *   Hook trực tiếp vào 5 điểm chạm: `Created`, `Cleared`, `Intent`, `StateChange`, `SideEffect`, `Error`.
*   **Kỹ thuật liên quan (Advanced Insights):**
    *   **Time-Travel Debugging:** Nhờ logging State Change (`prev` vs `next`), dev có thể tái hiện chính xác bước đi của người dùng dẫn đến crash.
    *   **Leak Canary Integration:** ViewModel tự động đăng ký với `LeakCanaryBridge` khi bị xóa (`onCleared`). Nếu ViewModel không bị giải phóng sau 7 giây, hệ thống sẽ cảnh báo rò rỉ bộ nhớ.

## 6. Server Driven UI (SDUI) Engine 🎨
*   **Thực tế mã nguồn (`SduiComponentRegistry.kt`):**
    *   Sử dụng mô hình Registry linh hoạt, cho phép các Feature module "đăng ký" thêm component mới mà không cần sửa lõi `:core:ui`.
*   **Kỹ thuật liên quan (Advanced Insights):**
    *   **Recursive Rendering:** `SduiRenderer` gọi lại chính nó để vẽ các component lồng nhau (Column chứa Row, Row chứa Text). Đây là kỹ thuật đệ quy Composable mạnh mẽ trong Jetpack Compose.

---
**Cam kết:** Nội dung trên được trích xuất trực tiếp từ mã nguồn hiện tại của dự án `kmp_base` sau đợt refactor "Synergy" tháng 05/2026.

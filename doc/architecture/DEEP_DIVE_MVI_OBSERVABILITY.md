# 🧠 Deep-Dive: Industrial MVI & Global Observability
## Level: Senior / Principal Engineer

Tài liệu này phân tích kiến trúc quản lý trạng thái (State Management) trong KMP Base, tập trung vào tính ổn định, khả năng dự đoán và khả năng giám sát (Observability).

---

## 1. Bản chất của Unidirectional Data Flow (UDF)
Trong các hệ thống Super-App, việc quản lý trạng thái UI là nguồn gốc của 80% bugs. MVI giải quyết vấn đề này bằng cách ép buộc một luồng dữ liệu duy nhất:
`Intent (User) -> Model (Processing) -> State (UI) -> View (Rendering)`.

### 🚨 Thử thách thực tế: Race Conditions trong State Updates
Khi nhiều Intent cùng sửa đổi một `StateFlow` (ví dụ: người dùng nhấn nút liên tục), nếu không có cơ chế bảo vệ, trạng thái cuối cùng có thể bị sai lệch (Lost Update problem).

**Giải pháp trong KMP Base:**
*   **Sequential Intent Processing:** Sử dụng `Channel<Intent>(BUFFERED)` và một vòng lặp xử lý tuần tự (for-loop). Chỉ một Intent được phép chạy tại một thời điểm.
*   **Atomic Reducers:** Sử dụng `MutableStateFlow.update { ... }`. Đây là hàm thread-safe sử dụng cơ chế **Compare-And-Swap (CAS)** của máy ảo, đảm bảo tính nguyên tử (Atomicity).

---

## 2. MVI Watchdog: Chống đóng băng giao diện (Zero-Jank)
Một sai lầm phổ biến của Senior Engineer là thực hiện các tác vụ nặng (Network/DB) trực tiếp trong luồng xử lý chính của MVI.

**Cơ chế bảo vệ (Watchdog):**
*   Hệ thống cài đặt một timer (ví dụ 500ms) cho mỗi Intent.
*   Nếu Intent không hoàn thành (vì đang block bởi một tác vụ đồng bộ), Watchdog sẽ trigger **Fatal Logging**.
*   **Nguyên tắc vàng:** `execute { }` chỉ dành cho logic nhanh (<16ms), mọi tác vụ treo (suspend) phải nằm trong `launchEffect { }`.

---

## 3. Global MviObserver: Time-Travel & Debugging 🌍
Học hỏi từ `AppBlocObserver` của Flutter, chúng ta xây dựng hệ thống giám sát toàn cục.

### Tại sao Principal Engineer cần cái này?
Khi app gặp crash ở máy người dùng, log thông thường chỉ cho biết "Crash ở đâu". `MviObserver` cho biết **"Tại sao dẫn đến crash"** bằng cách ghi lại toàn bộ hành trình:
1.  `[INTENT]` Người dùng nhấn "Thanh toán".
2.  `[CHANGE]` State chuyển từ `Idle` sang `Loading`.
3.  `[EFFECT]` Trigger navigation sang cổng thanh toán.
4.  `[ERROR]` Backend trả về 401.

**Kỹ thuật liên quan:**
*   **Lifecycle Awareness:** Tự động bắt sự kiện `onCreate` và `onCleared` của ViewModel để phát hiện **Memory Leaks** sớm thông qua `LeakCanary`.
*   **Analytics Integration:** Tự động đẩy các State Change quan trọng lên Firebase Analytics mà không cần rải code tracking khắp các màn hình.

---

## 4. Câu hỏi phỏng vấn Senior/Principal 🎯

1.  **Q: Sự khác biệt giữa `SharedFlow` và `StateFlow` trong MVI là gì?**
    *   *A:* `StateFlow` bắt buộc có giá trị khởi tạo và luôn lưu giữ trạng thái cuối cùng (cực kỳ phù hợp cho UI State). `SharedFlow` (SideEffect) không lưu giữ trạng thái, nó phát đi sự kiện và biến mất, phù hợp cho các hành động một lần như Toast hoặc Navigation.
2.  **Q: Tại sao phải xử lý Intent tuần tự (Sequential) thay vì song song (Parallel)?**
    *   *A:* Để đảm bảo tính nhất quán (Consistency). Nếu xử lý song song, hai Intent cùng sửa đổi một List trong State có thể gây ra `ConcurrentModificationException` hoặc dữ liệu bị ghi đè lẫn nhau.
3.  **Q: Làm thế nào để xử lý State restoration khi App bị Kill bởi hệ điều hành (Process Death)?**
    *   *A:* Sử dụng `SavedStateHandle` kết hợp với `kotlinx-serialization`. ViewModel trong Base này tự động lưu State JSON vào bộ nhớ hệ thống sau mỗi 300ms (Debounced).

---
*Mã nguồn tham khảo: `BaseMviViewModel.kt`, `MviObserver.kt`*

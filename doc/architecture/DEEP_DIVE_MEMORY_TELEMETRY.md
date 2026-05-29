# 🧠 Deep-Dive: Memory Management & Industrial Telemetry
## Level: Senior / Principal Engineer

Tài liệu này phân tích cơ chế quản lý tài nguyên và giám sát hiệu năng trong KMP Base, tập trung vào việc duy trì sự ổn định của ứng dụng trong thời gian dài (Industrial-Grade Stability).

---

## 1. Automated Memory Leak Detection (LeakCanary Integration)
Rò rỉ bộ nhớ (Memory Leak) là "kẻ giết người thầm lặng" làm app chậm dần và crash (OOM).

### 🚨 Thử thách thực tế: ViewModel & Context Leaks
Trong ứng dụng phức tạp, việc vô tình giữ lại tham chiếu (Reference) tới ViewModel hoặc Activity/Fragment sau khi chúng đã bị đóng là rất phổ biến (ví dụ: qua một singleton callback hoặc một coroutine không được hủy).

**Giải pháp trong KMP Base:**
*   **LeakCanary Bridge:** Tích hợp `LeakCanary` để tự động giám sát bộ nhớ.
*   **Automated Watching:** Trong `BaseMviViewModel.kt`, tại hàm `onCleared()`, ViewModel tự động đăng ký chính nó với `LeakCanaryBridge.watch(this)`. 
*   **Cơ chế:** Nếu sau 7 giây kể từ khi `onCleared()` chạy mà bộ nhớ của ViewModel chưa được giải phóng, LeakCanary sẽ chụp log (Heap Dump) và thông báo chính xác "đường dẫn tham chiếu" (Leak Trace) đang gây ra lỗi.

---

## 2. Industrial Telemetry với AppTracer 📊
Làm thế nào để biết màn hình Home đang load chậm ở máy khách hàng? Câu trả lời là Telemetry (Giám sát từ xa).

### Kỹ thuật Distributed Tracing (Dựa trên OpenTelemetry)
Chúng ta không chỉ log đơn thuần, chúng ta sử dụng **Traces** và **Spans**.
*   **Span:** Một đơn vị công việc (ví dụ: "Fetch User Profile").
*   **Trace:** Một hành trình xuyên suốt (ví dụ: "User Login Flow" gồm 3 Spans: Validate -> API Call -> DB Save).

**Thực thi trong Base:**
*   **X-Trace-ID:** Mọi request Ktor tự động đính kèm một ID duy nhất. ID này được đồng bộ giữa Client và Server. Khi app lỗi, Principal Engineer chỉ cần lấy ID này để tra cứu log xuyên suốt từ Mobile xuống tận Database của Backend.
*   **Performance Spans:** Sử dụng `AppTracer.start("home_load")` để đo đếm thời gian thực thi của từng hàm trong production.

---

## 3. Quản lý tài nguyên đa nền tảng (KMP Specifics) 🍎🤖
Kiến trúc bộ nhớ của Android (JVM) và iOS (Native/ARC) rất khác nhau.

### 🚨 Vấn đề: Coroutine Leaks & iOS Deinit
Nếu bạn start một Coroutine trong global scope, nó sẽ chạy mãi mãi dù màn hình đã đóng.

**Giải pháp:**
*   **viewModelScope Awareness:** Mọi tác vụ trong KMP Base đều phải gắn với `viewModelScope`. Khi ViewModel `onCleared`, toàn bộ Coroutines đang chạy ngầm sẽ bị hủy (Cancel) lập tức.
*   **SubscriptionTracker:** Chúng ta cung cấp `trackSubscription(cancellable)` cho iOS. Khi phía Swift (iOS) subscribe vào State của KMP, tham chiếu đó được lưu lại và tự động xóa bỏ khi ViewModel hủy, tránh lỗi treo app trên iOS (Invalid pointer access).

---

## 4. Câu hỏi phỏng vấn Senior/Principal 🎯

1.  **Q: Làm thế nào để phát hiện Memory Leak mà không cần tool như LeakCanary?**
    *   *A:* Có thể sử dụng **WeakReference**. Gắn đối tượng cần theo dõi vào một `WeakReference`, sau khi đối tượng đó lý thuyết đã bị hủy, gọi `System.gc()` và kiểm tra xem `weakRef.get()` có trả về `null` hay không. Nếu không null, nghĩa là có leak.
2.  **Q: Sự khác biệt giữa Logging và Telemetry là gì?**
    *   *A:* Logging là ghi lại sự kiện (Event). Telemetry là thu thập các chỉ số (Metrics) và hành trình (Traces) một cách có cấu trúc để phân tích xu hướng hiệu năng trên quy mô lớn (Aggregated data).
3.  **Q: Tại sao phải tránh sử dụng `GlobalScope` trong ứng dụng Enterprise?**
    *   *A:* `GlobalScope` không tuân thủ **Structured Concurrency**. Nó tạo ra các coroutines không có cha quản lý, dẫn đến việc khó kiểm soát vòng đời, dễ gây rò rỉ bộ nhớ và không thể propagate (lan truyền) lỗi một cách chính xác.

---
*Mã nguồn tham khảo: `:core:telemetry`, `LeakCanaryBridge.kt`, `AppTracer.kt`*

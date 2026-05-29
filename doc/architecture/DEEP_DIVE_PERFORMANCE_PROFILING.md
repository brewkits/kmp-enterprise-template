# ⚡ Deep-Dive: Advanced Performance Profiling & Jank Detection
## Level: Senior / Principal Engineer

Tài liệu này phân tích chiến lược tối ưu hóa hiệu năng đỉnh cao trong KMP Base, tập trung vào việc duy trì sự mượt mà tuyệt đối (Zero-Jank) và khả năng phản hồi tức thì.

---

## 1. Frame Profiling: Phát hiện UI Jank trong Production 📉
Hầu hết các team chỉ đo hiệu năng khi debug. Principal Engineer xây dựng hệ thống đo hiệu năng ngay tại máy người dùng.

### 🚨 Thử thách: Micro-stutters (Lag siêu nhỏ)
Các khung hình (Frames) bị trễ (drop) thường không gây crash nhưng làm app cảm giác "rẻ tiền". Trong Compose Multiplatform, các tác vụ nặng trên Main Thread sẽ làm giảm FPS xuống dưới 60.

**Giải pháp trong KMP Base:**
*   **FrameProfiler Engine:** Tích hợp một listener vào hệ thống vẽ (Choreographer trên Android / DisplayLink trên iOS).
*   **Threshold Monitoring:** Nếu một frame mất hơn 16ms (60fps) hoặc 8ms (120fps) để vẽ, nó được đánh dấu là "Jank".
*   **Production Aggregation:** Khi số lượng Jank frame vượt quá một tỷ lệ nhất định (ví dụ 5%), hệ thống tự động gửi một Telemetry Span về Server kèm theo trạng thái State hiện tại của MVI để phân tích nguyên nhân (có thể do State quá phức tạp gây Recomposition liên tục).

---

## 2. Baseline Profiles: Đánh bại lỗi "Cold Start Lag" ❄️🚀
Android sử dụng JIT (Just-In-Time) compilation, điều này làm app chạy chậm và giật trong vài phút đầu tiên sau khi cài đặt.

**Kỹ thuật Principal:**
*   **Baseline Profiles:** Chúng ta tạo ra một file "bản đồ nhiệt" mô tả các class và phương thức được dùng nhiều nhất lúc khởi động app.
*   **AOT Compilation:** Khi người dùng tải app từ Play Store, hệ điều hành sẽ dùng file này để biên dịch trước (Ahead-Of-Time) các phần quan trọng sang mã máy.
*   **Kết quả:** Giảm 30% thời gian khởi động app và loại bỏ hiện tượng giật lag ở phiên làm việc đầu tiên.

---

## 3. Recomposition Optimization (Compose Multiplatform)
Trong Compose, việc vẽ lại (recompose) quá nhiều là nguyên nhân hàng đầu gây hao pin và nóng máy.

**Chiến lược tối ưu:**
*   **Strong Skipping Mode:** Bật tính năng compiler để Compose tự động bỏ qua các Composable có tham số ổn định (Stable).
*   **MVI DistinctState:** Tại lớp `BaseMviViewModel`, chúng ta cung cấp hàm `distinctState { ... }`. UI chỉ lắng nghe những thay đổi của chính xác thuộc tính nó cần hiển thị, thay vì lắng nghe toàn bộ State lớn. Điều này giúp giảm 80% số lần re-render không cần thiết.

---

## 4. Câu hỏi phỏng vấn Senior/Principal 🎯

1.  **Q: Làm thế nào bạn phát hiện được Recomposition quá mức mà không dùng Tool?**
    *   *A:* Có thể sử dụng biến đếm phụ hoặc `SideEffect` để in log mỗi khi Composable chạy lại. Nhưng cách chuyên nghiệp nhất là sử dụng **Layout Inspector** trong Android Studio để xem số lượng "Recomposition Count".
2.  **Q: Bạn xử lý thế nào nếu app tiêu tốn quá nhiều RAM trên iOS khi dùng KMP?**
    *   *A:* Thử thách lớn nhất là cơ chế **Kotlin/Native GC**. Tôi sẽ kiểm tra việc sử dụng `Large Blobs` (như ảnh hoặc JSON lớn). Tôi sẽ chuyển việc parse các bản tin lớn vào Background Thread (Dispatchers.Default) và đảm bảo không giữ tham chiếu tới các biến local lớn sau khi đã map sang Domain Model.
3.  **Q: Tại sao "App Start Time" lại là chỉ số quan trọng nhất của Principal?**
    *   *A:* Vì nó ảnh hưởng trực tiếp đến tỷ lệ chuyển đổi (Conversion Rate). Cứ mỗi 1 giây app load chậm, doanh nghiệp sẽ mất đi X% khách hàng tiềm năng. Tôi sử dụng **Macrobenchmark** để đo đếm chỉ số này một cách tự động trong mỗi bản build.

---
*Mã nguồn tham khảo: `:core:ui:profiler`, `BaseMviViewModel.distinctState`*

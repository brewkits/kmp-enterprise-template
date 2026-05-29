# 🛡️ Deep-Dive: Resilient Networking & Security
## Level: Senior / Principal Engineer

Tài liệu này phân tích lớp Network trong KMP Base, tập trung vào khả năng chịu tải, bảo mật ngân hàng (Banking-grade) và tối ưu hóa tài nguyên.

---

## 1. The 401 Avalanche Mutex (Phòng thủ đa luồng)
Đây là kỹ thuật phân biệt giữa một dev thông thường và một Senior.

### 🚨 Vấn đề: Trận lở tuyết 401
Khi Token hết hạn, tất cả các request song song (ví dụ: lấy Profile, lấy Balance, lấy Notifications) sẽ đồng thời nhận về lỗi 401. Nếu không xử lý tốt, app sẽ trigger 10 lần luồng Logout hoặc mở 10 màn hình Login chồng lên nhau.

**Giải pháp trong NetworkClient:**
*   Sử dụng một `Mutex` (Mutual Exclusion) kết hợp với flag `isLoggingOut`.
*   **Cơ chế:** Chỉ request đầu tiên nhận 401 được phép "thắng" khóa Mutex để thực hiện Refresh Token hoặc Logout. Tất cả các request sau đó sẽ bị chặn lại hoặc bỏ qua luồng Logout nếu flag đã bật.

---

## 2. LRU HttpClient Cache: Tối ưu hóa tài nguyên 🚀
Trong KMP, việc tạo một `HttpClient` mới cực kỳ tốn kém (setup engine, thread pool, plugins).

**Kỹ thuật thiết kế:**
*   Sử dụng `LinkedHashMap` để lưu trữ tối đa 10 instances của HttpClient.
*   **LRU Logic:** Khi cache đầy, instance ít được sử dụng nhất sẽ bị `close()` và xóa bỏ để nhường chỗ cho URL mới.
*   **KMP Multiplatform Note:** Tuyệt đối không dùng thư viện Java (`java.util.*`) trong `commonMain` để đảm bảo code chạy được trên iOS Native.

---

## 3. Idempotency & Retry Strategy: Chống trừ tiền 2 lần 💸
Trong hệ thống tài chính, "mất mạng" trong khi đang POST dữ liệu là cực kỳ nguy hiểm.

**Chiến lược trong Base:**
*   **Idempotency Key:** Mọi request POST/PUT tự động đính kèm `X-Idempotency-Key` (UUID). Nếu Server nhận 2 request cùng Key, nó chỉ thực hiện giao dịch 1 lần.
*   **Selective Retries:** Chỉ tự động retry (`HttpRequestRetry`) cho các phương thức **Idempotent** (`GET`, `HEAD`). **Tuyệt đối không tự động retry POST** vì có nguy cơ trùng lặp giao dịch ở phía Backend.

---

## 4. SSL Pinning & Log Sanitization (Security & Privacy)
*   **SSL Pinning:** Bảo vệ chống lại tấn công Man-in-the-Middle (MITM) bằng cách so sánh Public Key của Server với Key cứng trong App.
*   **SanitizedLogger:** Sử dụng Regex để tự động "che" (Redact) các nhạy cảm thông tin trong Log (như `Bearer token`, `password`, `cardNumber`) trước khi in ra Console hoặc lưu file. Điều này giúp app tuân thủ các tiêu chuẩn bảo mật như PCI-DSS.

---

## 5. Câu hỏi phỏng vấn Senior/Principal 🎯

1.  **Q: Tại sao bạn dùng Mutex thay vì synchronized cho luồng Refresh Token?**
    *   *A:* Trong Kotlin Coroutines, `synchronized` sẽ block toàn bộ thread của hệ thống, gây lag UI. `Mutex` là cơ chế khóa không gây block (non-blocking), nó chỉ suspend coroutine đó, giúp UI vẫn mượt mà.
2.  **Q: Làm thế nào để tối ưu hóa việc gọi API khi thiết bị đang ở chế độ Offline?**
    *   *A:* Sử dụng một `ConnectivityPlugin` để kiểm tra trạng thái mạng **trước** khi gửi request. Nếu offline, throw `NoConnectivityException` ngay lập tức để UI phản hồi trong 0ms thay vì đợi 30s TCP Timeout.
3.  **Q: Ktor 3.0 có ưu điểm gì so với OkHttp/Retrofit truyền thống?**
    *   *A:* Ktor là thuần Kotlin, hỗ trợ Multiplatform nguyên bản (không cần wrapper). Nó sử dụng cơ chế Plugin linh hoạt và tận dụng tối đa sức mạnh của Coroutines/Flow.

---
*Mã nguồn tham khảo: `NetworkClient.kt`, `BaseRemoteDataSource.kt`*

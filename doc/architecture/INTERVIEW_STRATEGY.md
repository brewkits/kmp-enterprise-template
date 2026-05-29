# 🚀 Senior/Principal Engineer Interview Strategy: Industrial KMP & Flutter Synergy
## 🎯 Mục tiêu: Trở thành ứng viên Top 1% bằng tư duy Hệ thống (System Design)

Tài liệu này không chỉ cung cấp câu trả lời, mà cung cấp **"Chiến lược tư duy"** để bạn thể hiện năng lực của một kiến trúc sư hệ thống (Architect) thay vì một lập trình viên thuần túy.

---

## 🏗️ CHỦ ĐỀ 1: ARCHITECTURE & MODULARIZATION (QUY MÔ LỚN)

### 💡 Tư duy Senior:
Khi nói về chia module, đừng chỉ nói về việc tách code. Hãy nói về **Build Graph Optimization** và **Team Scaling**.

**Câu hỏi:** Tại sao bạn chọn chia module theo Feature thay vì theo Layer?
*   **Trả lời (Standard):** Giúp code gọn gàng, dễ tìm file, tuân thủ Clean Architecture.
*   **Trả lời (Principal Level):** 
    *   **Encapsulation:** Feature-First giúp cô lập lỗi. Nếu module `Payment` bị lỗi build, các module khác vẫn hoạt động bình thường. 
    *   **Parallel Compilation:** Gradle có thể biên dịch các module feature song song, giảm Build Time đáng kể. 
    *   **Strict API/Impl separation:** Tôi áp dụng mô hình tách module thành `:api` và `:impl`. Module `:api` chỉ chứa interface và domain model, cực kỳ ít thay đổi. Khi dev thay đổi UI hoặc logic trong `:impl`, Gradle không cần re-compile các module phụ thuộc vào `:api`. Đây là cách chúng tôi duy trì Build Time dưới 2 phút cho dự án hàng trăm module.
    *   **Mason Scaffolding:** Để đảm bảo 100% team tuân thủ kiến trúc, tôi xây dựng bộ template tự động sinh module. Điều này loại bỏ Human Error và giảm thời gian setup từ 15 phút xuống 3 giây.

---

## 🔄 CHỦ ĐỀ 2: STATE MANAGEMENT & MVI (BẢO MẬT & HIỆU NĂNG)

### 💡 Tư duy Senior:
Đừng chỉ nói về "luồng 1 chiều". Hãy nói về **Consistency** và **Threading Safety**.

**Câu hỏi:** Thách thức lớn nhất bạn gặp phải khi dùng MVI là gì?
*   **Trả lời (Principal Level):** Đó là bài toán **Race Condition** và **UI Stalling**.
    *   **Race Condition:** Trong môi trường đa luồng, nếu 2 Intent cùng `reduce` State đồng thời, dữ liệu sẽ bị sai lệch. Tôi giải quyết bằng cách sử dụng `Channel(BUFFERED)` để ép buộc **Sequential Intent Processing**. Mọi Intent được xếp hàng và xử lý tuần tự.
    *   **UI Stalling:** Vì xử lý tuần tự, nếu 1 Intent bị block (do gọi mạng hay DB sai cách), toàn bộ UI sẽ "đóng băng". Tôi đã thiết lập một **MVI Watchdog** (500ms). Nếu bất kỳ intent nào block hàng đợi quá lâu, hệ thống sẽ trigger Fatal Error và tôi yêu cầu team phải dùng `launchEffect` cho mọi tác vụ suspend.
    *   **State Persistence:** Tôi giải quyết lỗi `TransactionTooLargeException` bằng cách giới hạn State serialization ở 50KB và sử dụng cơ chế **Debounced Saving** (300ms) để không gây lag Main Thread khi ghi file.

---

## 🛡️ CHỦ ĐỀ 3: NETWORK RESILIENCE (PHÒNG THỦ ĐA TẦNG)

### 💡 Tư duy Senior:
Hãy nói về việc app của bạn "tự bảo vệ mình" và "bảo vệ server".

**Câu hỏi:** Bạn xử lý lỗi Token Expired như thế nào trong ứng dụng ngân hàng?
*   **Trả lời (Principal Level):** Tôi thiết kế lớp Network theo triết lý **Defensive Networking**.
    *   **401 Avalanche Mutex:** Trong Super-App, khi token hết hạn, 10 request song song sẽ cùng lỗi 401. Thay vì hiện 10 popup logout, tôi dùng `Mutex` trong Ktor Auth plugin. Chỉ request đầu tiên thắng khóa mới được phép trigger Refresh Token, 9 request còn lại sẽ bị suspend và chờ token mới hoặc bị chặn luồng logout trùng lặp.
    *   **Circuit Breaker:** Khi Server gặp sự cố và trả về 5xx liên tục, app của tôi sẽ tự "ngắt cầu chì". Tôi không cho phép app tiếp tục spam request lên server, giúp tiết kiệm pin người dùng và cho server thời gian hồi phục.
    *   **Idempotency:** Để chống lỗi trừ tiền 2 lần khi mạng chập chờn, mọi request mutation đều có `X-Idempotency-Key`. Đây là cam kết về tính toàn vẹn dữ liệu giữa Mobile và Backend.

---

## 📊 CHỦ ĐỀ 4: OBSERVABILITY & MEMORY MANAGEMENT (GIÁM SÁT)

### 💡 Tư duy Senior:
Đừng đợi người dùng báo lỗi. Hãy nói về cách bạn "nhìn thấy" lỗi trước cả người dùng.

**Câu hỏi:** Làm sao bạn đảm bảo app không bị chậm (Jank) hoặc rò rỉ bộ nhớ (Leak)?
*   **Trả lời (Principal Level):** Tôi xây dựng hệ thống **Industrial Telemetry**.
    *   **Global MviObserver:** Tương tự BLoC Observer, tôi hook vào lõi ViewModel để tự động log hành trình người dùng: `Intent -> State -> SideEffect`. Khi có crash, tôi có thể thực hiện **Time-Travel Debugging** để biết chính xác người dùng đã làm gì trước đó.
    *   **Automated Leak Detection:** Tôi tích hợp `LeakCanary` sâu vào `BaseMviViewModel`. Ngay khi màn hình đóng, hệ thống tự động "watch" tham chiếu. Nếu sau 7s bộ nhớ chưa giải phóng, tôi sẽ nhận được Leak Trace chi tiết.
    *   **Distributed Tracing:** Sử dụng `X-Trace-ID` để đồng bộ log giữa Mobile và Backend. Khi có lỗi API, tôi có thể truy vết ngược từ Mobile xuống tận câu query database của Server.

---

## 🔐 CHỦ ĐỀ 6: SECURITY & BIOMETRICS (BẢO MẬT PHẦN CỨNG)

**Câu hỏi:** Tại sao bạn chọn Biometric gắn với CryptoObject thay vì chỉ kiểm tra Login thành công?
*   **Trả lời (Principal Level):** 
    *   **Hardware-backed Security:** Tôi sử dụng cơ chế ràng buộc sinh trắc học với **HSM (Hardware Security Module)**. Thay vì tin tưởng vào kết quả `boolean` từ OS (dễ bị bypass trên máy root/jailbreak), tôi sử dụng vân tay để mở khóa một cặp Key bảo mật nằm trong Chip. 
    *   **Zero-Trust Logic:** Nếu không có vân tay thật, Chip bảo mật sẽ không giải mã được Session Token. Điều này đảm bảo dữ liệu nhạy cảm chỉ tồn tại khi có sự xác nhận vật lý từ người dùng.
    *   **Enrollment Protection:** Tôi sử dụng flag `invalidatedByBiometricEnrollment`. Nếu kẻ trộm thêm vân tay mới vào máy, toàn bộ khóa cũ sẽ tự hủy, bảo vệ tuyệt đối tài sản người dùng.

---

## 🔄 CHỦ ĐỀ 7: DATA SYNC & OFFLINE-FIRST (TRẢI NGHIỆM LIỀN MẠCH)

**Câu hỏi:** Bạn giải quyết bài toán "Mất mạng khi đang thực hiện giao dịch" như thế nào?
*   **Trả lời (Principal Level):** Tôi áp dụng kiến trúc **Offline-first** kết hợp với **Outbox Pattern**.
    *   **Seamless Persistence:** Thay vì gọi API trực tiếp, hành động của người dùng được lưu vào bảng `Outbox` trong Room DB. Một **Background Sync Worker** sẽ chịu trách nhiệm gửi dữ liệu này lên Server với cơ chế **Exponential Backoff**.
    *   **Stale-While-Revalidate:** UI luôn lấy dữ liệu từ DB (Source of Truth). Repository thực hiện Fetch mạng ngầm và update DB. Điều này giúp app "instant" (0ms loading) cho người dùng.
    *   **Delta Sync:** Để tối ưu băng thông, tôi gửi kèm timestamp `sinceMs`. Server chỉ trả về các bản ghi thay đổi thay vì hàng MB dữ liệu thô, giúp hệ thống chịu tải tốt hơn ở quy mô triệu người dùng.

---

## 📊 CHỦ ĐỀ 8: PERFORMANCE & OPTIMIZATION (HIỆU NĂNG ĐỈNH CAO)

**Câu hỏi:** Làm thế nào bạn đảm bảo trải nghiệm mượt mà (60fps) trên một ứng dụng phức tạp?
*   **Trả lời (Principal Level):** Tôi áp dụng chiến lược **Zero-Jank Policy** dựa trên 3 trụ cột:
    *   **Baseline Profiles:** Tôi sử dụng kỹ thuật AOT (Ahead-of-Time) compilation để biên dịch trước các code path quan trọng, giúp giảm 30% thời gian khởi động app và loại bỏ giật lag (stutter) ở phiên làm việc đầu tiên.
    *   **In-Production Frame Profiling:** Tôi không chỉ đo hiệu năng ở lab. Tôi xây dựng listener đo frame-time ngay trên máy người dùng. Nếu tỷ lệ jank frame > 5%, hệ thống sẽ tự động báo cáo Telemetry kèm theo ngữ cảnh State để chúng tôi tối ưu lại Recomposition.
    *   **Grainy State Updates:** Trong Compose, tôi sử dụng hàm `distinctState` để đảm bảo mỗi Composable chỉ vẽ lại khi dữ liệu nhỏ nhất mà nó cần thay đổi, tránh lãng phí CPU và Pin.

---

## 🤖 CHỦ ĐỀ 9: CI/CD & ENGINEERING EXCELLENCE (TỰ ĐỘNG HÓA)

**Câu hỏi:** Bạn làm gì để duy trì chất lượng code khi team mở rộng quy mô lớn?
*   **Trả lời (Principal Level):** Tôi xây dựng một **Industrial Pipeline** với các **Quality Gates** không thể thương lượng:
    *   **Static & Security Guard:** CI tự động chặn mọi PR nếu vi phạm luật kiến trúc (Detekt) hoặc chứa thư viện có lỗ hổng bảo mật (OSV-Scanner).
    *   **Dependency Monitoring:** Tôi sử dụng Dependency Guard để kiểm soát size của app. Bất kỳ thư viện mới nào được thêm vào đều phải qua sự phê duyệt của Architect để tránh "bloated app".
    *   **Zero-Human Release:** Toàn bộ quy trình từ tăng version, ký số, đến phân phối lên TestFlight/Firebase đều tự động 100% qua GitHub Actions. Điều này giúp loại bỏ hoàn toàn sai sót con người và giúp team tập trung 100% vào việc tạo ra giá trị nghiệp vụ.

---

## 📈 TỔNG KẾT TỪ KHÓA ĂN ĐIỂM (CHEAT SHEET)

| Từ khóa | Ý nghĩa (Hãy dùng trong câu trả lời) |
| :--- | :--- |
| **Race Condition Guard** | Sử dụng Mutex hoặc Sequential Processing để bảo vệ dữ liệu. |
| **Zero-Jank Policy** | Ưu tiên tuyệt đối sự mượt mà của UI (60/120 FPS). |
| **Idempotency** | Đảm bảo giao dịch chỉ thực hiện 1 lần duy nhất. |
| **Observability** | Khả năng "quan sát" và tra cứu lỗi từ xa thông qua Telemetry. |
| **Quality Gates** | Các chốt chặn tự động trên CI/CD để đảm bảo tiêu chuẩn sản phẩm. |
| **AOT Compilation** | Kỹ thuật biên dịch trước (Baseline Profiles) để tối ưu App Start. |
| **Eventual Consistency** | Đảm bảo tính nhất quán dữ liệu cuối cùng trong hệ thống đồng bộ. |



---
**Lời khuyên cuối:** Khi phỏng vấn Principal, hãy luôn nói về **Trade-offs** (Sự đánh đổi). Không có kiến trúc nào là hoàn hảo, chỉ có kiến trúc phù hợp nhất với bài toán kinh doanh. Việc bạn chỉ ra được nhược điểm của giải pháp mình chọn sẽ chứng minh độ chín chắn trong tư duy của bạn.

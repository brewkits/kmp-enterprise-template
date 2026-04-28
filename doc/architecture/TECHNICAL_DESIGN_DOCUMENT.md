# TECHNICAL DESIGN DOCUMENT (TDD)
## Project: KMP Enterprise Base Platform (Alpha Research)
**Role:** Solution Architect / Principal Engineer
**Status:** Architecture Baseline v1.0

---

## 1. Tầm nhìn Kiến trúc (Architectural Vision)
Dự án được thiết kế theo triết lý **"Stability by Design"** (Ổn định ngay từ khâu thiết kế) và **"Resilience-First"** (Ưu tiên khả năng phục hồi). Mục tiêu là tạo ra một bộ khung (Framework) cho các ứng dụng đa nền tảng (Android/iOS) có khả năng chịu tải cao, dễ mở rộng và bảo mật tuyệt đối.

### 1.1 Nguyên tắc cốt lõi
*   **Feature-First Modularization:** Chia nhỏ module theo tính năng, tách biệt hoàn toàn API và Implementation.
*   **Unidirectional Data Flow (MVI):** Luồng dữ liệu một chiều, đảm bảo trạng thái UI (State) luôn nhất quán và có thể dự đoán.
*   **Defensive Networking:** Hệ thống mạng có khả năng tự bảo vệ trước sự cố của Server.

---

## 2. Thiết kế Module (Module Strategy)
Dự án áp dụng mô hình **Strict API/Impl Pattern** để tối ưu hóa thời gian build và cô lập phụ thuộc.

| Layer | Module Path | Trách nhiệm chính |
| :--- | :--- | :--- |
| **Feature** | `:feature:*:api` | Chứa Interface, Model công khai. Các module khác chỉ phụ thuộc vào đây. |
| **Feature** | `:feature:*:impl` | Chứa logic nghiệp vụ, UI, DI. Không module nào được phụ thuộc trực tiếp vào đây. |
| **Core** | `:core:network` | Ktor Client, Circuit Breaker, SSL Pinning, Idempotency. |
| **Core** | `:core:common` | Base MVI, Analytics, Auth Manager, Threading strategy. |
| **Core** | `:core:error` | Hệ thống chuẩn hóa lỗi (Normalization) và Global Error Bus. |

---

## 3. Khung quản lý trạng thái: Enhanced MVI
Kiến trúc MVI trong dự án được nâng cấp để giải quyết bài toán **Race Condition** và **UI Stalling**.

### 3.1 Sequential Intent Processing (Xử lý tuần tự)
Sử dụng `Channel(BUFFERED)` để đảm bảo các Intent từ người dùng được xử lý theo đúng thứ tự (First-in, First-out).
*   **Lợi ích:** Loại bỏ hoàn toàn xung đột trạng thái (State overlap) khi người dùng thao tác quá nhanh.

### 3.2 MVI Watchdog (Cơ chế giám sát)
Một Timer 100ms được cài đặt cho mỗi Intent.
*   **Logic:** Nếu một Intent block main thread > 100ms, hệ thống sẽ cảnh báo hoặc hủy bỏ.
*   **Mục tiêu:** Ép buộc lập trình viên phải chuyển các tác vụ nặng (Network, DB) vào `launchEffect` thay vì làm nghẽn hàng đợi Intent.

### 3.3 State Persistence & Memory Safety
*   **Transaction Limit:** Giới hạn State ở 50KB trước khi lưu vào `SavedStateHandle`.
*   **Mục tiêu:** Chống lỗi `TransactionTooLargeException` kinh điển trên Android khi ứng dụng chạy lâu hoặc dữ liệu lớn.

---

## 4. Hệ thống Mạng & Khả năng chịu đựng (Networking & Resilience)
Hệ thống mạng không chỉ là việc gọi API, mà là một lớp phòng thủ (Defensive Layer).

### 4.1 Circuit Breaker (Cầu chì hệ thống)
Áp dụng mô hình State Machine: `CLOSED` -> `OPEN` -> `HALF_OPEN`.
*   **Cơ chế:** Nếu API lỗi liên tục (ví dụ 5 lần), cầu chì nhảy (`OPEN`). Mọi request sau đó sẽ bị từ chối ngay lập tức mà không cần gọi mạng. Sau một khoảng thời gian (Reset Timeout), hệ thống sẽ thử lại (`HALF_OPEN`).
*   **Giá trị SA:** Bảo vệ tài nguyên thiết bị (pin, băng thông) và giúp Server có thời gian hồi phục khi đang bị quá tải.

### 4.2 Idempotency Strategy
Tự động đính kèm `X-Idempotency-Key` (UUID) cho mọi request biến đổi dữ liệu (POST/PUT/PATCH).
*   **Giá trị SA:** Đảm bảo tính toàn vẹn dữ liệu. Nếu người dùng nhấn "Thanh toán" 2 lần do mạng lag, Server sẽ nhận diện được thông qua Key và chỉ xử lý 1 lần duy nhất.

### 4.3 SSL Pinning & Sanitize Logging
*   **Security:** Chống tấn công Man-in-the-Middle (MITM).
*   **Privacy:** `SanitizedLogger` tự động che giấu các thông tin nhạy cảm (Token, Password, Credit Card) trong log file, tuân thủ tiêu chuẩn PCI-DSS/GDPR.

---

## 5. Hệ thống xử lý lỗi (Unified Error Handling)
Chuyển đổi từ mô hình "Bắt lỗi tại chỗ" sang "Hệ thống quản lý lỗi tập trung".

1.  **Normalization:** Mọi Exception (SocketTimeout, Ktor Error, Backend Error) đều đi qua `ErrorNormalizer` để chuyển về một Model `ApiError` duy nhất.
2.  **Global Error Bus:** Một SharedFlow toàn cục cho phép các Service ngầm có thể đẩy lỗi lên UI mà không cần biết UI đang ở đâu.
3.  **UI Mapping:** Lớp UI sử dụng `ErrorTranslator` để chuyển `messageKey` thành ngôn ngữ hiển thị tương ứng (i18n).

---

## 6. Quy trình phát triển cho Team (Training Guidelines)
Với tư cách là SA, bạn yêu cầu team tuân thủ:
1.  **Không bao giờ** gọi Repository trực tiếp trong `execute { ... }`. Luôn dùng `launchEffect { ... }`.
2.  **Mọi API mới** phải định nghĩa trong `feature:*:api` trước khi code implementation.
3.  **State** chỉ chứa các giá trị nguyên bản hoặc IDs, không chứa các Object lớn hoặc List dữ liệu thô (Dùng Cursor/Pagination).
4.  **Test bắt buộc:** Mọi Logic mới phải có ít nhất 1 Unit Test cho "Happy Path" và 1 Unit Test cho "Failure Path" (Sử dụng `MockNetworkEngine`).

---

## 7. Đánh giá tổng kết (SA Verdict)
Hệ thống KMP Base này đạt tiêu chuẩn **Industrial-Grade**. Nó giải quyết được 3 bài toán lớn nhất của ứng dụng Mobile quy mô lớn:
1.  **Tính nhất quán:** Nhờ MVI tuần tự.
2.  **Độ tin cậy:** Nhờ Circuit Breaker và Idempotency.
3.  **Khả năng bảo trì:** Nhờ cấu trúc module API/Impl và hệ thống lỗi tập trung.

---

**Người soạn thảo:** Principal Architect / Senior SA
**Ngày cập nhật:** 26/04/2026

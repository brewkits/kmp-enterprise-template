# TECHNICAL DESIGN DOCUMENT (TDD)
## Project: KMP Enterprise Base Platform (Industrial Gold)
**Role:** Solution Architect / Principal Engineer
**Status:** Architecture Gold Baseline v1.0.0

---

## 1. Tầm nhìn Kiến trúc (Architectural Vision)
Dự án đã hoàn thành giai đoạn Alpha/Beta và đạt trạng thái **Gold Ready**. Triết lý thiết kế chủ đạo là **"Synergy & Observability"** (Sự hiệp lực và Khả năng quan sát). Hệ thống hiện tại đã đồng bộ tinh hoa từ hệ sinh thái Flutter Monorepo, tạo ra một tiêu chuẩn phát triển duy nhất trên toàn công ty.

---

## 2. Thiết kế Module (Module Strategy)

| Layer | Module Path | Trách nhiệm chính |
| :--- | :--- | :--- |
| **Feature** | `:feature:*:api` | Chứa Interface, Model công khai. Các module khác chỉ phụ thuộc vào đây. |
| **Feature** | `:feature:*:impl` | Chứa logic nghiệp vụ (**UseCases**), UI, DI. |
| **Core** | `:core:network` | Ktor Client, **LRU Cache**, Circuit Breaker, 401 Avalanche Mutex. |
| **Core** | `:core:common` | Base MVI, **GlobalMviObserver**, Analytics, Auth Manager. |
| **Core** | `:core:ui` | Design System & **SDUI Engine** (Server-Driven UI). |

---

## 3. Khung quản lý trạng thái: Industrial MVI

### 3.1 Global Observability (MviObserver)
Hệ thống tự động tracking 100% vòng đời và thay đổi trạng thái của các màn hình.
*   **Giá trị:** Cung cấp khả năng **Time-Travel Debugging**. Dev có thể theo dõi chính xác `prev state` -> `intent` -> `next state` mà không cần viết lệnh log thủ công.

### 3.2 Tầng UseCase - Business Isolation
Bắt buộc áp dụng tầng UseCase nằm giữa ViewModel và Repository.
*   **Lợi ích:** Đảm bảo Repository stateless hoàn toàn. Logic phức tạp (như "Login xong thì lưu Token vào Storage và fetch Profile") được đóng gói trong `LoginUseCase.kt`.

---

## 4. Hệ thống Mạng & Khả năng chịu đựng (Networking & Resilience)

### 4.1 LRU HttpClient Cache
Quản lý tối đa 10 `HttpClient` cho các domain ngoại vi.
*   **Mục tiêu:** Tái sử dụng TCP connections và Pooling thread cho S3/CDN/3rd APIs, giảm độ trễ (latency) và tiêu tốn RAM khi gọi nhiều host khác nhau.

### 4.2 401 Avalanche Mutex Guard 🛡️
Cơ chế bảo vệ luồng hết hạn phiên làm việc.
*   **Cơ chế:** Sử dụng `Mutex` để đảm bảo khi hàng loạt request cùng nhận lỗi 401, chỉ một luồng duy nhất được thực hiện refresh token hoặc logout. Chống hiện tượng UI bị logout nhiều lần hoặc hiện hàng loạt Toast thông báo lỗi.

---

## 5. Server-Driven UI (SDUI) Engine
Cung cấp khả năng thay đổi giao diện ứng dụng từ Backend.
*   **Cơ chế:** `SduiRenderer` phân tích JSON và ánh xạ sang các Composable thông qua `SduiComponentRegistry`.
*   **Giá trị:** Cho phép các đội Marketing/Product thay đổi cấu trúc trang Home hoặc Campaign ngay lập tức mà không cần chờ App Store phê duyệt.

---

## 6. Quy trình phát triển (Team productivity)
*   **Mason Scaffolding:** Sử dụng Mason Bricks (`tools/bricks/kmp_feature`) để sinh code feature chuẩn API/Impl chỉ trong 3 giây. Đảm bảo tính đồng nhất 100% giữa các thành viên trong team.

---

## 7. Đánh giá tổng kết (SA Verdict)
Hệ thống KMP Base Gold đạt tiêu chuẩn **Industrial-Grade (Super-App Level)**. Nó không chỉ ổn định về mã nguồn mà còn mạnh mẽ về công cụ hỗ trợ và khả năng giám sát.

---

**Người soạn thảo:** Principal Architect / Senior SA
**Ngày cập nhật:** 05/05/2026


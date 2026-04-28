# Fintech Demo - Phase 3: Portfolio & Cross-Module Integration

## Mục tiêu (Objective)
Xây dựng màn hình **Portfolio (Danh mục đầu tư)** để trình diễn khả năng kết hợp dữ liệu từ nhiều Module khác nhau (Cross-module communication) và quản lý trạng thái phức tạp (Complex State Management).

## Các điểm kỹ thuật đã triển khai (Technical Highlights)

### 1. Giao tiếp chéo Module (Cross-Feature Integration)
*   **Kỹ thuật:** `PortfolioViewModel` không chỉ lấy dữ liệu từ `PortfolioRepository` mà còn inject cả `UserRepository` (từ module `:feature:user:api`).
*   **Showcase:** Màn hình Portfolio hiển thị lời chào cá nhân hóa "Welcome back, [Tên User]" bằng cách lấy dữ liệu thực thể User đang đăng nhập. Điều này chứng minh tính thực tiễn của kiến trúc **Strict API/Impl**: các module business có thể giao tiếp với nhau qua các Interface ổn định mà không lộ chi tiết cài đặt bên dưới.

### 2. Kết hợp luồng dữ liệu (Flow Combination)
*   **Vị trí:** `PortfolioViewModel.kt`
*   **Kỹ thuật:** Sử dụng toán tử `combine` của Kotlin Coroutines để gộp hai luồng dữ liệu (`PortfolioInfo` và `User`).
*   **Lợi ích:** UI chỉ cần quan sát (observe) một `StateFlow` duy nhất (`PortfolioState`). Khi bất kỳ dữ liệu nào (giá cổ phiếu hoặc thông tin user) thay đổi, State sẽ tự động cập nhật đồng bộ, giúp code UI cực kỳ sạch sẽ và dễ bảo trì.

### 3. Thiết kế giao diện Fintech chuyên nghiệp (Advanced UI)
*   **Balance Card:** Trình diễn cách dùng `Card` kết hợp với `Gradient` (hoặc màu solid primary) để làm nổi bật tổng tài sản.
*   **Hiệu ứng tăng/giảm:** Sử dụng màu sắc tương phản (Xanh/Đỏ) và các icon chỉ hướng (↑/↓) để người dùng dễ dàng nhận biết biến động tài sản trong ngày.
*   **Formatting:** Triển khai các hàm helper format tiền tệ (`$1,234.50`) ngay trong common code, đảm bảo hiển thị thống nhất trên cả Android và iOS.

### 4. Quản lý trạng thái tải (State Handling)
*   **Trình diễn:** Xử lý đầy đủ 3 trạng thái của `DataResult`: `Loading` (hiện Spinner), `Success` (hiện data), và `Error` (hiện thông báo lỗi màu đỏ). Điều này đảm bảo app luôn ổn định và không bao giờ ở trạng thái "treo" khi mạng chậm.

## Kết luận Phase 3
Màn hình Portfolio đã chứng minh rằng Base Project này không chỉ mạnh về hiệu năng đơn lẻ mà còn cực kỳ linh hoạt trong việc kết nối các mảng nghiệp vụ khác nhau. Việc tách biệt `api` và `impl` cho phép chúng ta xây dựng các tính năng phụ thuộc lẫn nhau một cách an toàn, chuẩn bị tốt cho các dự án quy mô lớn với nhiều team cùng phát triển.

Bây giờ app đã có đầy đủ "nội dung":
1.  **Market:** Luồng dữ liệu nặng, nhảy liên tục (Performance).
2.  **Portfolio:** Giao tiếp chéo module, logic tài sản (Integration).
3.  **Settings:** Thay đổi cấu hình hệ thống (Stability).

Chúng ta đã sẵn sàng cho Phase cuối cùng: **Phase 4: Integration & Stress Testing** để kiểm tra độ mượt khi switch tab và đổi ngôn ngữ!
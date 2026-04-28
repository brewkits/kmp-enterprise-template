# Fintech Demo - Phase 2: High-Frequency Market Stream

## Mục tiêu (Objective)
Xây dựng màn hình **Market Dashboard** với luồng dữ liệu thời gian thực (Real-time). Thử thách chính là xử lý việc cập nhật UI liên tục (mỗi 300ms) cho danh sách 100 mã cổ phiếu mà không gây lag (jank) hoặc tiêu tốn quá nhiều tài nguyên CPU/Memory.

## Các điểm kỹ thuật đã triển khai (Technical Highlights)

### 1. Tách Module nghiệp vụ mới (`feature:market`)
*   **Cấu trúc:** Sử dụng script scaffolding để tạo module `:feature:market:api` và `:feature:market:impl`.
*   **Lợi ích:** Tuân thủ nguyên tắc **Separation of Concerns**. UI và Logic xử lý luồng giá được đóng gói hoàn toàn trong module này, `composeApp` chỉ đóng vai trò "người điều phối" (Orchestrator).

### 2. Giả lập WebSocket Stream bằng Coroutines Flow
*   **Vị trí:** `feature/market/impl/.../data/repository/MarketRepositoryImpl.kt`
*   **Kỹ thuật:** Sử dụng `flow { ... }` kết hợp với `while(true)` và `delay(300)`.
*   **Xử lý dữ liệu:** Mỗi chu kỳ 300ms, repository sẽ chọn ngẫu nhiên một nhóm cổ phiếu để thay đổi giá (tối đa 2%). Việc này mô phỏng chính xác hành vi của một WebSocket thực tế trong ngành Fintech.

### 3. Tối ưu hiệu năng Render (Surgical Recompositions)
*   **LazyColumn với Key:** Trong `MarketPage.kt`, hàm `items` sử dụng `key = { it.id }`. Điều này cực kỳ quan trọng: khi danh sách cập nhật, Compose chỉ vẽ lại đúng hàng (Row) có dữ liệu thay đổi, thay vì render lại toàn bộ 100 hàng.
*   **Hiệu ứng Flash:** Sử dụng `LaunchedEffect(item.currentPrice)` kết hợp với `animateColorAsState` để tạo hiệu ứng chớp xanh/đỏ khi giá nhảy. Đây là điểm nhấn UX thường thấy trong các app chứng khoán chuyên nghiệp.

### 4. Quản lý Vòng đời (Lifecycle-aware Stream)
*   **Kỹ thuật:** Trong `MarketViewModel.kt`, luồng dữ liệu từ Repository được collect và đẩy vào `viewModelScope` bằng toán tử `.launchIn(viewModelScope)`.
*   **An toàn bộ nhớ:** Khi người dùng chuyển tab hoặc thoát app, `viewModelScope` bị huỷ, kéo theo luồng dữ liệu (Flow) cũng tự động dừng lại, tránh việc app chạy ngầm lãng phí pin.

### 5. Dependency Injection (Koin 4.0)
*   Sử dụng DSL mới `viewModelOf(::MarketViewModel)` để đăng ký ViewModel. Việc tiêm (inject) `MarketRepository` vào ViewModel được Koin xử lý tự động, giúp code gọn gàng và dễ unit test.

## Kết luận Phase 2
Màn hình Market đã hoạt động với hiệu suất cực cao. Dù dữ liệu nhảy liên tục, UI vẫn phản hồi mượt mà nhờ cơ chế Diffing thông minh của Compose và việc xử lý tính toán giá ở Background Thread của Kotlin Coroutines. Đây là bằng chứng cho thấy KMP hoàn toàn đủ sức gánh vác các logic tính toán nặng nề của các app tài chính.
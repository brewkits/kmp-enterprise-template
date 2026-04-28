# Fintech Demo - Phase 1: Navigation Refactor

## Mục tiêu (Objective)
Thay đổi cấu trúc Navigation cơ bản của ứng dụng (Bottom Tabs) từ Chat/Ứng viên sang các màn hình nghiệp vụ tài chính: **Market**, **Portfolio** và **Settings**. Phase này tập trung thiết lập bộ khung giao diện để chuẩn bị cho dữ liệu thời gian thực.

## Các điểm kỹ thuật đã triển khai (Technical Highlights)

### 1. Enum UI Model (`HomeTab.kt`)
*   **Vị trí:** `core/ui/src/commonMain/kotlin/com/kmp/base/core/ui/model/HomeTab.kt`
*   **Thay đổi:** Cập nhật Enum `HomeTab` từ `(MESSAGES, APPLICANTS, SETTINGS)` thành `(MARKET, PORTFOLIO, SETTINGS)`.
*   **Kiến trúc:** Việc đặt Enum này ở module `:core:ui` (thay vì `:composeApp` hay `:feature`) giúp các tính năng khác có thể gọi tab mà không gây ra lỗi phụ thuộc chéo vòng (circular dependencies). Đây là cách tiếp cận "Feature-First Modularization".

### 2. Quản lý Đa ngôn ngữ (String Resources)
*   **Vị trí:** `core/ui/src/commonMain/composeResources/values/strings.xml` và các file `values-en`, `values-vi` tương ứng (trong `composeApp`).
*   **Thay đổi:** Thêm các từ khoá `bottom_item_market` và `bottom_item_portfolio`.
*   **Lưu ý KMP:** KMP sử dụng hệ thống Resource riêng (`Res.string...`). Khi khai báo resource ở module nào (`:core:ui`), ta phải import chính xác package `Res` của module đó để UI có thể tham chiếu.

### 3. Tái cấu trúc MVI ViewModel (`HomeViewModel.kt`)
*   **Vị trí:** `composeApp/src/commonMain/kotlin/com/kmp/base/ui/home/HomeViewModel.kt`
*   **Thay đổi:** Khởi tạo `HomeState` mặc định trỏ về `HomeTab.MARKET` thay vì `MESSAGES`.
*   **MVI Pattern:** Trạng thái (State) của thanh Bottom Bar được lưu ở ViewModel (`HomeState`) và cập nhật thông qua hàm `selectTab` (chạy `reduce { copy(selectedTab = tab) }`). Mọi thay đổi UI đều đi qua một luồng một chiều duy nhất (Unidirectional Data Flow).

### 4. Xây dựng Khung UI (Scaffolding & Navigation)
*   **File chính:** `composeApp/src/commonMain/kotlin/com/kmp/base/ui/home/HomePage.kt`
*   **Cập nhật `HomeBottomBar`:** Sử dụng các Icon phù hợp với Fintech: `Icons.Default.TrendingUp` (Thị trường) và `Icons.Default.AccountBalanceWallet` (Tài sản). *Lưu ý: `TrendingUp` trong Material 3 được khuyến nghị dùng `Icons.AutoMirrored.Filled.TrendingUp` để hỗ trợ RTL (Right-to-Left languages).*
*   **Cập nhật `HomeContent`:** Dùng biểu thức `when(selectedTab)` để Compose hiển thị tương ứng `MarketPage()`, `PortfolioPage()`, và `SettingPage()`.

### 5. Tạo Stub Composable (`MarketPage.kt` & `PortfolioPage.kt`)
*   Tạo ra các màn hình trống ban đầu với `Box` và `Text` làm chỗ đứng (placeholder). Các màn hình này sẽ được phát triển trong Phase 2 và Phase 3 để tích hợp Paging, Flow, và Koin DI.

## Kết luận Phase 1
Cấu trúc điều hướng của ứng dụng đã sẵn sàng cho một hệ thống Fintech. Việc chia tab qua `HomeState` đảm bảo rằng mỗi tab duy trì được trạng thái độc lập của mình (nhờ cấu trúc Navigation và Compose State) khi người dùng thao tác, một tiêu chí bắt buộc để tránh Recomposition (vẽ lại) toàn bộ màn hình không cần thiết.
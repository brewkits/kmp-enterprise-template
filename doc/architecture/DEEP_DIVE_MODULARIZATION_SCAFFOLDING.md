# 🏗️ Deep-Dive: Enterprise Modularization & Scaffolding
## Level: Senior / Principal Engineer

Tài liệu này phân tích chiến lược chia module và tự động hóa quy trình phát triển, mục tiêu đạt được sự cân bằng giữa tốc độ build và khả năng bảo trì.

---

## 1. Strict API/Impl Separation (Cô lập phụ thuộc)
Đây là kiến trúc tối thượng cho các dự án Monorepo lớn (như Flutter Base của bạn).

### 🚨 Thử thách: Hiệu ứng Domino khi Build
Nếu Module A phụ thuộc vào toàn bộ Module B. Khi bạn chỉ sửa 1 dòng code trong UI của Module B, Gradle sẽ bắt buộc re-compile toàn bộ Module A. Trong dự án hàng trăm module, điều này làm build time tăng lên hàng chục phút.

**Giải pháp thiết kế:**
Chia Feature làm 2 phần:
*   `:feature:api`: Chỉ chứa Interface, Domain Model thuần túy. Nó **không bao giờ** thay đổi trừ khi nghiệp vụ thay đổi.
*   `:feature:impl`: Chứa UI (Compose), Repository, UseCase.
*   **Kết quả:** Các module khác chỉ phụ thuộc vào `:api`. Khi bạn sửa code trong `:impl`, Gradle **không cần** re-compile các module khác.

---

## 2. Tầng UseCase: Trái tim của Clean Architecture 💎
Học hỏi từ tinh hoa của Flutter, KMP Base áp dụng bắt buộc tầng UseCase (Domain Layer).

**Tại sao Senior cần UseCase?**
*   **Stateless Repository:** Repository chỉ nên làm 1 việc: lấy data thô.
*   **Business Orchestration:** UseCase là nơi kết hợp dữ liệu từ nhiều nguồn. Ví dụ: `SubmitOrderUseCase` sẽ gọi `UserRepo` để lấy địa chỉ, `CartRepo` để lấy hàng, và `PaymentRepo` để thanh toán.
*   **Reusable Logic:** Logic validation (check email, password) được viết 1 lần trong UseCase và dùng chung cho cả màn hình Login, Register, Profile.

---

## 3. Scaffolding với Mason: Industrial Productivity 🛠️
Tốc độ phát triển của một Senior không chỉ nằm ở việc gõ code nhanh, mà ở việc xây dựng công cụ cho Team.

**Kỹ thuật triển khai:**
*   Sử dụng **Mason Bricks** để chuẩn hóa template.
*   Khi chạy lệnh `mason make kmp_feature`, hệ thống tự động sinh ra:
    1.  Cấu trúc API/Impl.
    2.  File `build.gradle.kts` với các dependencies chuẩn.
    3.  ViewModel MVI với State/SideEffect rỗng.
    4.  Koin Module để đăng ký DI tự động.
*   **Lợi ích:** Loại bỏ hoàn toàn lỗi "copy-paste" và tiết kiệm hàng giờ setup cho mỗi feature mới.

---

## 4. Server-Driven UI (SDUI): Tương lai của Mobile 🎨
Khả năng thay đổi giao diện mà không cần lên Store (Bypass App Store Review).

**Cơ chế thực thi:**
*   **Component Registry:** Một bản đồ ánh xạ từ `String` (từ JSON) sang `@Composable` function.
*   **Recursive Rendering:** Engine duyệt cây JSON đệ quy. Nếu thấy `type: "column"`, nó gọi `Column { }` và tiếp tục duyệt các `children` bên trong.
*   **Dynamic Actions:** Các sự kiện (như nhấn nút) cũng được định nghĩa trong JSON (ví dụ: `action: "navigate", "params": {"to": "home"}`).

---

## 5. Câu hỏi phỏng vấn Senior/Principal 🎯

1.  **Q: Tại sao Feature-First lại tốt hơn Layer-First (gom tất cả repo vào 1 folder)?**
    *   *A:* Feature-First giúp tăng tính đóng gói (Encapsulation). Khi xóa 1 tính năng, bạn chỉ cần xóa 1 folder duy nhất. Nó cũng giúp giảm xung đột (Merge Conflict) khi nhiều dev làm việc trên các tính năng khác nhau.
2.  **Q: Làm thế nào để quản lý Dependencies đồng nhất trong Monorepo?**
    *   *A:* Sử dụng **Gradle Version Catalog (`libs.versions.toml`)**. Mọi module đều dùng chung 1 version cho Ktor, Koin... Tránh lỗi runtime do không tương thích phiên bản.
3.  **Q: Khi nào thì nên dùng SDUI, khi nào thì dùng Native UI?**
    *   *A:* SDUI phù hợp cho các màn hình thường xuyên thay đổi như Home, Campaigns, Promotion. Native UI dành cho các luồng đòi hỏi hiệu năng cao và tương tác phức tạp như Camera, Map, hay các Form nhập liệu dài.

---
*Mã nguồn tham khảo: `tools/bricks`, `core:ui:sdui`, `feature:login:domain`*

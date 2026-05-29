# 🔐 Deep-Dive: Biometric Security & Hardware Binding
## Level: Senior / Principal Engineer

Tài liệu này phân tích cơ chế xác thực sinh trắc học trong KMP Base, tập trung vào tính bảo mật cấp độ Ngân hàng (Banking-grade) thông qua việc ràng buộc với phần cứng (HSM).

---

## 1. Biometric Authentication vs. Hardware Binding
Trong các ứng dụng thông thường, sinh trắc học chỉ dùng để "mở khóa màn hình". Trong ứng dụng Fintech, chúng ta cần đảm bảo rằng **phiên làm việc (Session)** chỉ được giải mã khi có sự xác nhận của phần cứng bảo mật.

### 🚨 Thử thách: Tấn công giả mạo (Bypass)
Nếu chỉ kiểm tra kết quả `Success/Error` trả về từ hệ điều hành, một thiết bị đã bị Root/Jailbreak có thể dễ dàng đánh lừa ứng dụng bằng cách trả về `Success` giả.

**Giải pháp trong KMP Base:**
*   **Hardware Security Module (HSM):** Chúng ta sử dụng `cryptoObject` (Android `FingerprintManager` / iOS `Secure Enclave`).
*   **Cơ chế Ràng buộc:** 
    1.  Ứng dụng tạo ra một cặp khóa (Private/Public Key) nằm trong chip bảo mật của điện thoại.
    2.  Chip này được cấu hình: *"Chỉ cho phép dùng Private Key nếu người dùng quét vân tay thành công"*.
    3.  Khi Login, chúng ta mã hóa Session Token bằng Public Key này. Để lấy lại Token, ứng dụng buộc phải gọi chip bảo mật thực hiện giải mã (Decryption), và chip này sẽ tự động hiện popup vân tay. Không có vân tay thật = Không giải mã được Token.

---

## 2. Thiết kế đa nền tảng (BiometricAuthManager)
Hệ thống sử dụng Interface-driven design để thống nhất hành vi giữa Android và iOS.

**Các trạng thái kết quả (BiometricResult):**
*   `Success`: Đã xác thực thành công.
*   `NotAvailable`: Phần cứng không hỗ trợ hoặc người dùng chưa thiết lập (Enrolled). Principal Engineer cần yêu cầu UI fallback sang mã PIN/Password trong trường hợp này.
*   `Cancelled`: Người dùng chủ động đóng popup.

**Advanced Insight:** Cơ chế `authenticateForEncryption` cho phép ứng dụng thực hiện các giao dịch nhạy cảm (như chuyển tiền) bằng cách ký một bản tin JSON ngay trong Chip bảo mật, đảm bảo tính chống chối bỏ (Non-repudiation).

---

## 3. Câu hỏi phỏng vấn Senior/Principal 🎯

1.  **Q: Tại sao phải dùng CryptoObject thay vì chỉ kiểm tra Biometric success?**
    *   *A:* Để chống lại các cuộc tấn công Bypass tầng Logic. Khi dùng `CryptoObject`, tính bảo mật dựa vào sự tồn tại của dữ liệu được giải mã bởi phần cứng, không phải dựa vào giá trị Boolean `true/false` dễ bị thay đổi trong bộ nhớ.
2.  **Q: Bạn xử lý thế nào nếu người dùng thêm một vân tay mới vào thiết bị?**
    *   *A:* Trong Android, ta có thể cấu hình `setInvalidatedByBiometricEnrollment(true)`. Nếu có vân tay mới, khóa cũ trong HSM sẽ tự hủy. Đây là tính năng bảo mật tối quan trọng: Ngăn chặn kẻ trộm cầm điện thoại đã mở khóa, thêm vân tay của chúng vào và lấy tiền của người dùng.
3.  **Q: Thử thách lớn nhất khi làm Biometric trên KMP là gì?**
    *   *A:* Đó là sự khác biệt về vòng đời (Lifecycle). Android yêu cầu `FragmentActivity` để hiển thị popup, trong khi iOS dùng `LAContext`. Chúng ta phải xử lý việc ném ngữ cảnh (Context) từ tầng UI xuống tầng Core một cách khéo léo thông qua Koin hoặc Provider pattern.

---
*Mã nguồn tham khảo: `BiometricAuthManager.kt`, `:core:common`*

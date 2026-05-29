# 🤖 Deep-Dive: CI/CD Pipeline Automation & Quality Gates
## Level: Senior / Principal Engineer

Tài liệu này phân tích hệ thống tự động hóa và đảm bảo chất lượng (Quality Assurance) trong KMP Base, tập trung vào việc xây dựng một "Dây chuyền sản xuất phần mềm" không có lỗi.

---

## 1. Quality Gates: Bộ lọc chất lượng 4 lớp 🛡️
Principal Engineer không tin vào lời hứa của developer, họ tin vào **Automated Checks**. Hệ thống của chúng ta thực thi quy trình nghiêm ngặt trước khi code được phép merge vào nhánh chính.

**Quy trình 4 lớp (`scripts/check.sh`):**
1.  **Lớp 1: Static Analysis (Detekt/Lint):** Kiểm tra phong cách code, độ phức tạp của hàm, và đặc biệt là các luật MVI tùy chỉnh (ví dụ: cấm gọi suspend function trong execute block).
2.  **Lớp 2: Security Scan (OSV-Scanner):** Tự động quét toàn bộ thư viện phụ thuộc để tìm các lỗ hổng bảo mật đã được công bố toàn cầu.
3.  **Lớp 3: Unit & Integration Tests:** Chạy song song hàng ngàn test case để đảm bảo logic nghiệp vụ không bị hỏng (Regression).
4.  **Lớp 4: Coverage Verification (Kover):** Nếu tỷ lệ test bao phủ dưới mức yêu cầu (ví dụ < 80%), bản build sẽ bị từ chối ngay lập tức.

---

## 2. Automated Distribution (Firebase & TestFlight) 📦
Chúng ta loại bỏ hoàn toàn việc "build tay" gửi file APK/IPA qua Slack hay Telegram.

**Luồng tự động (`.github/workflows/deploy.yml`):**
*   Khi có một tag mới (ví dụ `v1.0.0-gold`), GitHub Action sẽ tự động:
    1.  Tăng số build (Version Code).
    2.  Ký số (Signing) bằng chứng chỉ bảo mật được lưu trong GitHub Secrets.
    3.  Đẩy bản build Android lên **Firebase App Distribution**.
    4.  Đẩy bản build iOS lên **App Store Connect (TestFlight)**.
    5.  Thông báo kết quả qua Webhook (Slack/Teams).

---

## 3. Dependency Guard: Giám sát thư viện 🚩
Trong các dự án lớn, việc một dev vô tình thêm một thư viện nặng hàng chục MB vào dự án là một thảm họa cho size của app.

**Kỹ thuật bảo vệ:**
*   Sử dụng **Dependency Guard**. Mỗi khi file `libs.versions.toml` thay đổi hoặc có dependency mới được thêm vào, CI sẽ so sánh "dấu vân tay" của dependencies hiện tại với bản lưu cũ. Nếu có sự thay đổi bất thường, CI sẽ báo đỏ để Principal Engineer vào rà soát lại mức độ cần thiết của thư viện đó.

---

## 4. Câu hỏi phỏng vấn Senior/Principal 🎯

1.  **Q: Làm thế nào để giảm thời gian chạy CI từ 30 phút xuống còn 5 phút?**
    *   *A:* Áp dụng 3 kỹ thuật: 
        1.  **Caching:** Cache folder `.gradle` và `konan` (cho iOS). 
        2.  **Parallelism:** Chạy test song song trên nhiều máy (Matrix build). 
        3.  **Modularization:** Chỉ chạy check cho những module có sự thay đổi code (Incremental CI).
2.  **Q: Tại sao phải quét lỗ hổng bảo mật thư viện (OSV-Scanner) trong CI?**
    *   *A:* Vì 80% code của app hiện đại nằm ở thư viện bên thứ 3. Một thư viện như Ktor hay Koin nếu bị phát hiện lỗi bảo mật nghiêm trọng (CVE), app của bạn sẽ bị tấn công dù code bạn viết rất sạch. CI phải là chốt chặn cuối cùng.
3.  **Q: Bạn quản lý Secrets (API Key, Signing Key) trong CI/CD như thế nào?**
    *   *A:* Tuyệt đối không lưu vào source code. Sử dụng **GitHub Secrets** hoặc các giải pháp Vault chuyên dụng. Khi build, các keys này được inject vào dưới dạng Environment Variables hoặc tạo file cấu hình tạm thời và sẽ bị xóa ngay sau khi build xong.

---
*Mã nguồn tham khảo: `.github/workflows/`, `./scripts/check.sh`*

# 🔄 Deep-Dive: Offline-first Sync & Outbox Pattern
## Level: Senior / Principal Engineer

Tài liệu này phân tích kiến trúc đồng bộ dữ liệu trong KMP Base, tập trung vào việc duy trì trải nghiệm người dùng không gián đoạn (Seamless UX) trong môi trường mạng chập chờn.

---

## 1. Network-Bound Resource (Offline-first Strategy)
Đây là chiến lược giúp app vẫn "sống" và hiển thị dữ liệu ngay cả khi không có mạng.

**Luồng dữ liệu (The Golden Flow):**
`UI <- Database <- Network`

**Cơ chế thực thi (`BaseRepository.kt`):**
1.  **Emit Cache:** Ngay khi mở màn hình, Repository bắn (emit) dữ liệu từ Room DB ra UI. UI hiển thị ngay lập tức (0ms delay).
2.  **Fetch & Save:** Repository gọi API ngầm. Nếu thành công, nó lưu dữ liệu mới vào DB.
3.  **Auto-update:** Vì UI đang quan sát (observe) Database qua `Flow`, khi DB cập nhật, UI sẽ tự động vẽ lại với dữ liệu mới nhất.

### 🚀 Advanced Tech: Delta Sync & TTL
*   **Cache TTL (Time-To-Live):** Chúng ta không spam request. Hệ thống kiểm tra `CacheMetadata`. Nếu dữ liệu chưa quá 5 phút, request mạng sẽ bị bỏ qua để tiết kiệm pin.
*   **Delta Sync (sinceMs):** Khi fetch dữ liệu, chúng ta gửi kèm timestamp lần cuối đồng bộ. Server chỉ trả về những bản ghi thay đổi, giúp giảm 90% dung lượng payload.

---

## 2. Outbox Pattern: Đảm bảo dữ liệu không bị mất 📦
Làm thế nào để xử lý việc người dùng nhấn "Lưu" hoặc "Gửi tin nhắn" khi đang ở trong đường hầm không có mạng?

**Giải pháp: Outbox Pattern + WorkManager**
1.  **Lưu vào hàng đợi:** Thay vì gọi API trực tiếp, chúng ta lưu hành động đó vào bảng `Outbox` trong Room DB.
2.  **Background Worker:** Một tác vụ chạy ngầm (`AppSyncWorker`) sẽ liên tục kiểm tra bảng này.
3.  **Retry với Exponential Backoff:** Nếu gọi API thất bại, Worker sẽ tự động thử lại sau 1 phút, 2 phút, 4 phút... đảm bảo không làm quá tải Server nhưng vẫn đảm bảo dữ liệu cuối cùng sẽ được gửi đi.

---

## 3. Xử lý xung đột dữ liệu (Conflict Resolution)
Khi App Offline quá lâu, dữ liệu trên máy có thể bị cũ (Stale) so với Server.

**Chiến lược trong KMP Base:**
*   **Server Wins (Mặc định):** Dữ liệu từ Server sẽ ghi đè dữ liệu Local. Phù hợp cho các thông tin như giá cả, danh sách sản phẩm.
*   **Timestamp-based:** So sánh thời gian sửa đổi cuối cùng để quyết định bản ghi nào là mới nhất.

---

## 4. Câu hỏi phỏng vấn Senior/Principal 🎯

1.  **Q: Sự khác biệt giữa `networkBoundResource` thông thường và bản có TTL là gì?**
    *   *A:* Bản thông thường luôn fetch network để cập nhật DB. Bản TTL (Industrial-grade) thông minh hơn, nó biết khi nào dữ liệu đủ "tươi" để không cần gọi mạng, giúp tối ưu hóa hiệu năng hệ thống cực lớn.
2.  **Q: Làm thế nào để đảm bảo Worker không gửi trùng dữ liệu khi mạng chập chờn?**
    *   *A:* Kết hợp **Outbox Pattern** với **Idempotency Key** ở tầng Network. Dù Worker có cố gửi lại 3 lần do không nhận được ACK từ server, Server vẫn chỉ xử lý hành động đó đúng 1 lần duy nhất nhờ vào Key.
3.  **Q: Tại sao phải lưu Outbox vào Database thay vì Memory?**
    *   *A:* Để chống lại **Process Death**. Nếu lưu vào RAM, khi app bị hệ điều hành kill (do thiếu RAM), tất cả các hành động chưa kịp gửi của người dùng sẽ biến mất mãi mãi.

---
*Mã nguồn tham khảo: `BaseRepository.kt`, `RoomOutboxDataSource.kt`, `AppDatabase.kt`*

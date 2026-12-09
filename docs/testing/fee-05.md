# FEE-05 — Báo cáo kiểm thử Thông báo khoản thu & Cổng tra cứu Cư dân

**Nhánh:** `feature/fee-05-notifications` · **Môi trường:** JDK 17 (`17.0.21.1`), Spring Boot 3.4.3, MySQL 8.4.13, Node.js (`npm run build`).  
**Lưu ý:** Không sửa schema/migration V1–V3; không chạy email SMTP thật (in-app notification là MVP, `delivery_status = PENDING`, `sent_at = NULL`).

---

## 1. Phạm vi đã triển khai

1. **Thông báo tự động & chống gửi trùng (`notifications`):**
   * Tự động tạo thông báo in-app (`1 dòng / cư dân đang hiệu lực trong hộ`) khi phát hành khoản thu mới qua `BillIssuanceServiceImpl.issueBill(...)` và khi phát hành hóa đơn (`DRAFT -> ISSUED`) qua `InvoiceService.transition(...)`.
   * Retry phát hành (`EXISTING`) hoặc gọi lại hàm thông báo không tạo bản ghi trùng (`dedup` theo `(resident_id, bill_id)` và `(resident_id, link_header)`).
   * Broadcast thủ công (`AdminNotificationController` / `ManualNotificationService`) loại trùng `residentIds` trước khi lưu `notifications` và `manual_notifications`.
   * Bổ sung `NotificationController` cho các route navbar `/api/notifications/check`, `/api/notifications/mark-as-read`, `/api/notifications/mark-as-read/{id}`, `/api/notifications/delete/{id}` (khắc phục lỗi 404 legacy) và route cư dân `/api/user/notifications/**`, cập nhật `read_at` độc lập theo từng cá nhân.
2. **Cổng tra cứu cư dân & chống IDOR (`/api/user/billing/**` + `/user/billing`):**
   * `ResidentBillingService` lấy danh tính hoàn toàn từ JWT `AccountPrincipal` và `ResidentAccountAccess` (không tin `householdId`/`residentId` từ client).
   * Cư dân chuyển vào hộ mới (`H1`) không nhìn thấy công nợ/bill cũ của hộ trước đó (`H0` đã kết thúc).
   * Chặn truy cập chéo hộ (`403 Forbidden`) trên `bills/{id}`, `invoices/{id}`, `payments/{id}`, filter `?householdId=...`, và `notifications/{id}/read`.
   * Giao diện Frontend tại `FrontEnd/src/views/user/billing/index.jsx` (route `/user/billing`) với đầy đủ trạng thái loading, error, empty, chi tiết hóa đơn, khoản thu, lịch sử thanh toán, đóng góp tự nguyện và thông báo.

---

## 2. Kết quả kiểm thử đã chạy thực tế

| Hạng mục | Lệnh / Phạm vi | Kết quả | Ghi chú |
|---|---|---|---|
| Unit & MockMvc FEE-01/FEE-05 | `.\mvnw.cmd -B -o test "-Dtest=NotificationAndResidentPortalTests,BillIssuanceServiceTests,FeeTypeAndCampaignServiceTests,FeeControllerMockMvcTests"` | **PASS (19/19)** | `NotificationAndResidentPortalTests` (4/4), `BillIssuanceServiceTests` (9/9), `FeeTypeAndCampaignServiceTests` (4/4), `FeeControllerMockMvcTests` (2/2). |
| Integration E2E trên MySQL 8.4.13 | `.\mvnw.cmd -B -o test "-Dtest=Fee05IntegrationTests"` | **PASS (2/2)** | Kiểm tra phát hành bill + retry không trùng thông báo, phát hành invoice + thông báo, thanh toán V3, `read_at` độc lập giữa 2 thành viên cùng hộ, cư dân mới không thấy bill hộ cũ, 5 kịch bản IDOR trả `403`, API Bill V3 và đối chiếu SQL/dashboard. |
| Frontend Production Build | `FrontEnd`: `npm.cmd run build` | **PASS (exit 0)** | Zero cảnh báo ESLint trong `views/user/billing/*`. |
| Full Maven Regression (`mvnw test`) | `.\mvnw.cmd -B -o -Dmaven.compiler.fork=true -Dnet.bytebuddy.experimental=true test` | **PASS (109/109)** | Regression chạy trên working tree FEE-02→FEE-06 đã sync với `origin/main` (`2e2b07d`), MySQL 8.4.13; 0 failures/errors/skipped. Java 25 yêu cầu cờ Byte Buddy experimental trong môi trường hiện tại. |
| Email SMTP thật & Smoke UI trình duyệt | — | **BLOCKED / PENDING** | Chưa cấu hình SMTP thật; cần chạy smoke UI thủ công với 2 tài khoản cư dân. |

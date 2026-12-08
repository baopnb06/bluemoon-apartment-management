# Báo cáo kiểm thử RES-02 — Apartment, Room & Resident Management

**Ngày cập nhật:** 09/12/2026 · **Branch:** `feature/6-households` · **Issue:** RES-02

## 1. Môi trường kiểm thử
- **Backend:** Java 21.0.9 (compile target Java 17), Spring Boot 3.4.3, Maven Wrapper (`.\mvnw.cmd`)
- **Database:** MySQL 8.4 riêng (`bluemoon-mysql` cổng `127.0.0.1:3307`, cấu hình từ `Backend/.env.local`), Flyway V1–V3, Hibernate `validate`.
- **Frontend:** React production build (`npm.cmd run build`).

## 2. Thành phần đã triển khai
- **Backend V3:**
  - `Res02Dtos.java`
  - `AdminApartmentRoomService.java` + `AdminApartmentController.java` (`/api/admin/apartments`): CRUD căn hộ và phòng (`apartments`, `apartment_rooms`), kiểm tra mã căn hộ duy nhất, mã phòng duy nhất trong căn hộ, nhất quán trạng thái căn hộ (chặn chuyển sang `VACANT` khi còn hộ hoạt động), chặn xóa cứng khi có tham chiếu, tra cứu cư dân hiện tại qua `memberships` hiệu lực.
  - `AdminResidentService.java` + `AdminResidentController.java` (`/api/admin/residents`): CRUD hồ sơ nhân khẩu (`residents`), kiểm tra email duy nhất **không phân biệt hoa/thường sau trim** (đồng bộ quy tắc chuẩn hóa `LOWER(TRIM(email))` với AUTH-02), kiểm tra ngày sinh/năm sinh hợp lệ, tra cứu theo căn hộ/hộ qua `memberships` hiệu lực, chặn xóa cứng khi còn tham chiếu (`memberships`, `users`, `vehicles`, `residence_events`, `resident_requests`).
- **Tests:** `Res02HttpTests.java`, `ResAuth02IntegrationTests.java`.

## 3. Kết quả kiểm thử thực tế

| Hạng mục | Lệnh chạy | Kết quả | Chi tiết |
|---|---|---|---|
| Integration Test RES-02 (`Res02HttpTests`) | Chạy trong `.\mvnw.cmd -B test` | **PASS (3/3)** | `Failures: 0, Errors: 0, Skipped: 0` (0.486 s) |
| Integration Test RES ↔ AUTH-02 (`ResAuth02IntegrationTests`) | Chạy trong `.\mvnw.cmd -B test` | **PASS (1/1)** | `Failures: 0, Errors: 0, Skipped: 0` (2.042 s) |
| Toàn bộ Maven Test Suite (24 test class) | `.\mvnw.cmd -B test` trên MySQL 8.4 | **PASS (104/104)** | `Failures: 0, Errors: 0, Skipped: 0` |
| Frontend Production Build | `cd FrontEnd; npm.cmd run build` | **PASS** | Build thành công (`main.91e2fc5b.js`) |

### Chi tiết các kịch bản đã kiểm chứng
- **`Res02HttpTests` (3/3 PASS):**
  1. `enforcesAdminAuthorization`: Chặn `ROLE_USER` truy cập `/api/admin/apartments` và `/api/admin/residents` (`403 FORBIDDEN`).
  2. `apartmentAndRoomCrudValidationAndConsistency`: Tạo căn hộ, chặn trùng `apartmentNumber` (`409`), thêm phòng, chặn trùng `roomCode` trong cùng căn hộ (`409`), chặn xóa căn hộ khi còn phòng (`409`), chặn đổi trạng thái căn hộ sang `VACANT` khi đang có hộ hoạt động (`409`), xóa phòng thành công.
  3. `residentCrudMembershipLookupAndDeleteProtection`: Tạo cư dân, chặn trùng email chính xác và **trùng email khác hoa/thường** (`409`), chặn lệch `birthDate`/`birthYear` (`400`), xóa cư dân chưa có tham chiếu thành công (`204`), tra cứu cư dân theo `apartmentId` qua `memberships` hiệu lực, chặn xóa cứng cư dân đã có membership (`409`).
- **`ResAuth02IntegrationTests` (1/1 PASS — tích hợp `residents.email` với AUTH-02):**
  1. Admin tạo hồ sơ cư dân qua `POST /api/admin/residents` với email hỗn hợp hoa/thường (`MixedCase@Example.Invalid`).
  2. RES-02 chặn tạo hồ sơ thứ 2 trùng email khác hoa/thường (`409`), đảm bảo AUTH-02 không gặp trường hợp ambiguous match.
  3. Cư dân đăng ký qua AUTH-02 (`POST /api/auth/register` + `POST /api/auth/resend-otp` + `POST /api/auth/verify-otp`) với email chữ thường có khoảng trắng → OTP gửi đúng địa chỉ lưu trong DB, tạo thành công `users` (`ROLE_USER`, `resident_id`, `verified_resident_id`, `identity_enforced = 1`).
  4. Khi Admin cập nhật `residents.email` qua `PUT /api/admin/residents/{id}` sau khi cư dân đã nhận OTP → `POST /api/auth/verify-otp` với mã cũ bị từ chối (`400 BAD_REQUEST`), không tạo tài khoản.

## 4. Xác nhận Schema V3 và giới hạn thực tế
- Giữ nguyên schema V3 (không sửa migration; `SchemaFreezeTests` 4/4 PASS).
- **Giới hạn Frontend:** Phạm vi RES-02 trên branch hiện tại đã hoàn thiện đầy đủ Backend V3 API và kiểm thử tích hợp; giao diện React riêng cho quản lý phòng (`apartment_rooms`) và hồ sơ nhân khẩu V3 chưa thay thế trang legacy `/admin/apartment`, `/admin/resident` (giữ nguyên trang cũ để không làm mất chức năng đang có).

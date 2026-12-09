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
- **Frontend V3:**
  - `FrontEnd/src/views/admin/apartment/ApartmentRoomsPanel.jsx` tích hợp vào tab `"Căn hộ & phòng"` tại `/admin/apartment` (giữ nguyên tab `"Danh sách / Import - Export"` legacy): tìm kiếm/lọc căn hộ, thêm/sửa/xóa căn hộ, xem chi tiết & CRUD phòng (`apartment_rooms`), xem danh sách cư dân đang ở.
  - `FrontEnd/src/views/admin/residents/ResidentProfilesPanel.jsx` tại tab `"Hồ sơ nhân khẩu"` của `/admin/residents`: tìm kiếm/lọc theo tình trạng cư trú, thêm/sửa/xóa hồ sơ nhân khẩu, xem danh sách hộ/căn hộ đang cư trú.

## 3. Kết quả kiểm thử thực tế

| Hạng mục | Lệnh chạy | Kết quả | Chi tiết |
|---|---|---|---|
| Integration Test RES-02 (`Res02HttpTests`) | Chạy trong `.\mvnw.cmd -B test` | **PASS (3/3)** | `Failures: 0, Errors: 0, Skipped: 0` (0.486 s) |
| Integration Test RES ↔ AUTH-02 (`ResAuth02IntegrationTests`) | Chạy trong `.\mvnw.cmd -B test` | **PASS (1/1)** | `Failures: 0, Errors: 0, Skipped: 0` (2.042 s) |
| Toàn bộ Maven Test Suite (30 test class) | `.\mvnw.cmd -B test` trên MySQL 8.4 | **PASS (123/123)** | `Failures: 0, Errors: 0, Skipped: 0` |
| Frontend Production Build | `cd FrontEnd; npm.cmd run build` | **PASS** | 0 lỗi build, 0 warning ESLint ở các file RES mới |
| HTTP & Browser Smoke Test | `scripts\smoke-test.ps1` + trình duyệt `http://localhost:3000` | **PASS** | `/admin/apartment` (tab `"Căn hộ & phòng"` + modal `"Thêm căn hộ"`) và `/admin/residents` (tab `"Hồ sơ nhân khẩu"` + modal `"Thêm nhân khẩu"`) hoạt động không lỗi |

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
- **Tương thích giao diện có sẵn:** Tận dụng layout Chakra UI / Horizon UI hiện có; tích hợp quản lý phòng V3 vào `/admin/apartment` theo tab để giữ nguyên chức năng Import/Export ở tab cũ, và giữ nguyên `/admin/resident` cho quản trị tài khoản AUTH-03.

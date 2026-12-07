# Báo cáo kiểm thử RES-02 — Apartment, Room & Resident Management

## 1. Môi trường kiểm thử
- **Backend**: Java 21, Spring Boot 3.4.3, Maven Wrapper (`mvnw.cmd`)
- **Database**: MySQL 8.4.13 (cấu hình từ `Backend/.env.local`)
- **Frontend**: React (`npm run build`)

## 2. Thành phần đã triển khai (Backend V3)
- **DTOs**: `Backend/src/main/java/com/example/demo/dto/Res02Dtos.java`
- **Services**:
  - `AdminApartmentRoomService.java`: Quản lý căn hộ & phòng (`apartments`, `apartment_rooms`), kiểm tra mã căn hộ duy nhất, mã phòng duy nhất trong căn hộ, nhất quán trạng thái căn hộ (`VACANT` khi không có hộ hoạt động), chặn xóa cứng khi có tham chiếu, và lấy danh sách cư dân hiện tại qua `memberships` hiệu lực.
  - `AdminResidentService.java`: Quản lý hồ sơ nhân khẩu (`residents`), kiểm tra email duy nhất, ngày sinh/năm sinh hợp lệ, tra cứu theo căn hộ/hộ qua `memberships` hiệu lực, chặn xóa cứng khi có tham chiếu.
- **Controllers**:
  - `AdminApartmentController.java` (`/api/admin/apartments`)
  - `AdminResidentController.java` (`/api/admin/residents`)
- **Tests**: `Backend/src/test/java/com/example/demo/Res02HttpTests.java`

## 3. Kết quả kiểm thử thực tế
| Hạng mục | Lệnh chạy | Kết quả | Ghi chú |
|---|---|---|---|
| Backend Integration Test (`Res02HttpTests`) | Load `Backend/.env.local` + `.\mvnw.cmd test -Dtest=Res02HttpTests` | **PASS (3/3)** | `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` (27.309 s). |
| Frontend Build | `cd FrontEnd; npm run build` | **PASS** | Đã kiểm chứng build thành công ở bước trước. |

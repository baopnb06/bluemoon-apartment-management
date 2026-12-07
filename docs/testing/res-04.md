# Báo cáo kiểm thử RES-04 — Resident Requests & Complaints

## 1. Môi trường kiểm thử
- **Backend**: Java 21, Spring Boot 3.4.3, Maven Wrapper (`mvnw.cmd`)
- **Database**: MySQL 8.4.13 (cấu hình từ `Backend/.env.local`)

## 2. Thành phần đã triển khai (Backend V3)
- **DTOs**: `Backend/src/main/java/com/example/demo/dto/Res04Dtos.java`
- **Service**: `Backend/src/main/java/com/example/demo/service/ResidentRequestService.java`
  - Cư dân chỉ xem và gửi yêu cầu cho chính `residentId` liên kết với tài khoản; chặn truy cập chéo sang yêu cầu của cư dân khác (`403 FORBIDDEN`).
  - Admin xem danh sách, lọc theo trạng thái/loại yêu cầu và duyệt/từ chối với khóa dòng `PESSIMISTIC_WRITE` chống duyệt đồng thời 2 lần (`409 CONFLICT`).
  - Khi duyệt `UPDATE_INFO`, chỉ cập nhật các trường được whitelist (`fullName`, `phone`, `email`, `gender`, `birthDate`, `birthYear`), bỏ qua mọi trường nhạy cảm như `role`.
- **Controllers**:
  - `ResidentRequestController.java` (`/api/resident/requests`)
  - `AdminResidentRequestController.java` (`/api/admin/resident-requests`)
- **Tests**: `Backend/src/test/java/com/example/demo/Res04HttpTests.java`

## 3. Kết quả kiểm thử thực tế
| Hạng mục | Lệnh chạy | Kết quả | Ghi chú |
|---|---|---|---|
| Backend Integration Test (`Res04HttpTests`) | Load `Backend/.env.local` + `.\mvnw.cmd test "-Dtest=Res04HttpTests,Res05HttpTests"` | **PASS (1/1)** | Xác minh gửi yêu cầu, chặn xem chéo, whitelist cập nhật và chống duyệt 2 lần. |

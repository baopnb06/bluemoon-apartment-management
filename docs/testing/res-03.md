# Báo cáo kiểm thử RES-03 — Residence Events & Temporary Residence Management

## 1. Môi trường kiểm thử
- **Backend**: Java 21, Spring Boot 3.4.3, Maven Wrapper (`mvnw.cmd`)
- **Database**: MySQL 8.4.13 (cấu hình từ `Backend/.env.local`)

## 2. Thành phần đã triển khai (Backend V3)
- **DTOs**: `Backend/src/main/java/com/example/demo/dto/Res03Dtos.java`
- **Service**: `Backend/src/main/java/com/example/demo/service/AdminResidenceEventService.java`
  - Ghi nhận biến động theo enum `ResidenceEventType` (`MOVE_IN`, `MOVE_OUT`, `RELATIONSHIP_CHANGE`, `TEMPORARY_STAY`, `TEMPORARY_ABSENCE`, `BIRTH`, `DEATH`, `OTHER`).
  - Kiểm tra khoảng hiệu lực `[effectiveFrom, effectiveTo)` và nằm trong khoảng hiệu lực của `membership`.
  - `TEMPORARY_ABSENCE` / `TEMPORARY_STAY` bắt buộc có `effectiveTo` và không làm thay đổi `is_primary` của `membership`.
  - `MOVE_OUT` / `DEATH` cập nhật `end_date` của `membership` và ghi `ResidenceEvent` trong cùng 1 transaction nguyên tử; chặn kết thúc chủ hộ nếu hộ còn thành viên khác hoạt động.
  - `RELATIONSHIP_CHANGE` cập nhật `relationship_to_head` và ghi `ResidenceEvent` nguyên tử; chặn đổi quan hệ của chủ hộ.
- **Controller**: `Backend/src/main/java/com/example/demo/controller/AdminResidenceEventController.java` (`/api/admin/residence-events`)
- **Tests**: `Backend/src/test/java/com/example/demo/Res03HttpTests.java`

## 3. Kết quả kiểm thử thực tế
| Hạng mục | Lệnh chạy | Kết quả | Ghi chú |
|---|---|---|---|
| Backend Integration Test (`Res03HttpTests`) | Load `Backend/.env.local` + `.\mvnw.cmd test -Dtest=Res03HttpTests` | **PASS (2/2)** | `Tests run: 2, Failures: 0, Errors: 0, Skipped: 0` (21.237 s). |

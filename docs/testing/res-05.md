# Báo cáo kiểm thử RES-05 — Resident Statistics & Integration Testing

## 1. Môi trường kiểm thử
- **Backend**: Java 21, Spring Boot 3.4.3, Maven Wrapper (`mvnw.cmd`)
- **Database**: MySQL 8.4.13 (cấu hình từ `Backend/.env.local`)

## 2. Thành phần đã triển khai (Backend V3)
- **DTOs**: `Backend/src/main/java/com/example/demo/dto/Res05Dtos.java`
- **Service**: `Backend/src/main/java/com/example/demo/service/AdminResidentStatisticsService.java`
  - Thống kê tổng số căn hộ, hộ gia đình đang hoạt động, số cư dân đang cư trú (`COUNT(DISTINCT m.resident_id)` tránh đếm trùng), số người tạm trú, tạm vắng tại ngày chốt `asOfDate` và số biến động trong kỳ `[periodFrom, periodTo]`.
- **Controller**: `Backend/src/main/java/com/example/demo/controller/AdminResidentStatisticsController.java` (`/api/admin/resident-statistics`)
- **Tests**: `Backend/src/test/java/com/example/demo/Res05HttpTests.java`

## 3. Kết quả kiểm thử thực tế
| Hạng mục | Lệnh chạy | Kết quả | Ghi chú |
|---|---|---|---|
| Backend Integration Test (`Res05HttpTests`) | Load `Backend/.env.local` + `.\mvnw.cmd test "-Dtest=Res04HttpTests,Res05HttpTests"` | **PASS (1/1)** | Xác minh phân quyền Admin và trả về đầy đủ các chỉ số thống kê. |

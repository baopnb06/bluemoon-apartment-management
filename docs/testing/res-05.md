# Báo cáo kiểm thử RES-05 — Resident Statistics & Integration Testing

**Ngày cập nhật:** 09/12/2026 · **Branch:** `feature/6-households` · **Issue:** RES-05

## 1. Môi trường kiểm thử
- **Backend:** Java 21.0.9 (compile target Java 17), Spring Boot 3.4.3, Maven Wrapper (`.\mvnw.cmd`)
- **Database:** MySQL 8.4 riêng (`bluemoon-mysql` cổng `127.0.0.1:3307`, cấu hình từ `Backend/.env.local`), Flyway V1–V3, Hibernate `validate`.
- **Frontend:** React production build (`npm.cmd run build`) + Browser smoke test tại `http://localhost:3000`.

## 2. Thành phần đã triển khai
- **Backend V3:**
  - `Res05Dtos.java`, `AdminResidentStatisticsService.java`, `AdminResidentStatisticsController.java` (`/api/admin/resident-statistics`).
  - Chỉ số thống kê tại ngày chốt `asOfDate` (mặc định hôm nay theo `Asia/Ho_Chi_Minh`) và kỳ `[periodFrom, periodTo]`:
    - Tổng số căn hộ (`totalApartments`), số căn hộ đang có hộ hoạt động, số hộ gia đình đang hoạt động (`activeHouseholds`).
    - Số cư dân đang cư trú (`distinctActiveResidents`, dùng `COUNT(DISTINCT m.resident_id)` tránh đếm trùng khi 1 cư dân có nhiều membership).
    - Số tạm trú (`temporaryStayCount`), tạm vắng (`temporaryAbsenceCount`) tại ngày chốt và tổng biến động trong kỳ.
- **Tests:** `Res05HttpTests.java`, `ResAuth02IntegrationTests.java`, và toàn bộ regression suite 24 class.

## 3. Kết quả kiểm thử tổng hợp (Full Regression trên MySQL 8.4)

Lệnh chạy từ `Backend/` (sau khi nạp `Backend/.env.local`):
```powershell
.\mvnw.cmd -B test
```

**Tổng kết Surefire:** **104/104 PASS · 0 Failures · 0 Errors · 0 Skipped** (01:01 min).

| Nhóm / Module | Test Class | Kết quả |
|---|---|---|
| RES-01 (Hộ & thành viên, concurrency, downstream VEH/PARK/UTL/FEE) | `HouseholdHttpTests` | **PASS (5/5)** |
| RES-02 (Căn hộ, phòng, nhân khẩu, email uniqueness) | `Res02HttpTests` | **PASS (3/3)** |
| RES-03 (Biến động, tạm trú/tạm vắng, chuyển hộ, chặn MOVE_OUT có xe) | `Res03HttpTests` | **PASS (3/3)** |
| RES-04 (Yêu cầu cư dân, ownership, whitelist, lock duyệt 2 lần) | `Res04HttpTests` | **PASS (1/1)** |
| RES-05 (Thống kê, đếm distinct không trùng membership) | `Res05HttpTests` | **PASS (1/1)** |
| Tích hợp RES ↔ AUTH-02 (xác minh `residents.email`, đổi email hủy OTP cũ) | `ResAuth02IntegrationTests` | **PASS (1/1)** |
| Schema V3 & DB Integrity | `SchemaFreezeTests` (4), `BusinessDatabaseTests` (3), `DemoApplicationTests` (1) | **PASS (8/8)** |
| AUTH (AUTH-01/02/03) | `LoginHttpTests` (11), `ResidentRegistrationHttpTests` (6), `RegistrationOtpTests` (5), `AccountAdministrationHttpTests` (5), `SensitiveAuthenticationLoggingTests` (2) | **PASS (29/29)** |
| VEH & UTL (VEH-01/02/03, UTL-01) | `VehicleHttpTests` (7), `ParkingHttpTests` (8), `ParkingFeeHttpTests` (7), `UtilityChargeHttpTests` (11) | **PASS (33/33)** |
| FEE (FEE-01) | `FeeControllerMockMvcTests` (2), `BillIssuanceConcurrencyTests` (1), `BillIssuanceServiceTests` (9), `FeeCampaignIssuanceRollbackTests` (1), `FeeCampaignIssuanceServiceTests` (3), `FeeTypeAndCampaignServiceTests` (4) | **PASS (20/20)** |

## 4. Kết quả Frontend Production Build & Browser Smoke Test
- **Frontend Production Build** (`cd FrontEnd; npm.cmd run build`): **PASS** (`build/static/js/main.91e2fc5b.js` 313.96 kB gzip, `main.876b3300.css` 833 B; 0 lỗi build, 0 cảnh báo ESLint trong `views/admin/households/*`).
- **Browser Smoke Test** (`http://localhost:3000` kết nối Backend `http://localhost:9090` + MySQL 8.4):
  - Đăng nhập tài khoản admin kiểm thử tổng hợp (`smoke_admin`) → chuyển hướng `/admin/data-tables` thành công (**PASS**).
  - Xác nhận giữ nguyên toàn bộ 10 menu sidebar: `Admin Main Dashboard`, `Profile`, `Apartment Management`, `Quản lý hộ gia đình`, `Resident Management`, `Bill Management`, `Quản lý phương tiện`, `Quản lý đỗ xe`, `Điện, nước và Internet`, `Fee Campaigns` (**PASS**).
  - Mở `/admin/households` (`Quản lý hộ gia đình`): hiển thị đúng bộ lọc, bảng dữ liệu, mở/đóng modal `"Tạo hộ gia đình mới"` không lỗi (**PASS**).
  - Mở `/admin/vehicles` (`Quản lý phương tiện`): hiển thị bình thường (**PASS**).
  - Mở `/admin/apartment`: layout hiển thị bình thường, không làm vỡ route.

## 5. Xác nhận Schema V3 và giới hạn thực tế
- **Schema V3:** Không chỉnh sửa migration V1–V3, không bật `ddl-auto=update`, không sửa/xóa chức năng của các module AUTH/VEH/PARK/UTL/FEE (xác nhận qua `git diff --stat origin/main` và `SchemaFreezeTests` 4/4 PASS).
- **Giới hạn thực tế:**
  - Giao diện React mới trên branch hiện mới triển khai cho RES-01 (`/admin/households`); các endpoint V3 của RES-02, RES-03, RES-04, RES-05 đã hoàn thiện và kiểm thử ở tầng Backend API + Integration Tests.
  - Ghi nhận lỗi console legacy có sẵn ở `NavbarLinksAdmin` (`Error fetching notifications: TypeError: Cannot read properties of undefined (reading 'filter')`), không phát sinh từ thay đổi của nhánh này.

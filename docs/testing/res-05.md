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
- **Tests:** `Res05HttpTests.java`, `ResAuth02IntegrationTests.java`, và toàn bộ regression suite 30 class (sau khi đồng bộ `origin/main`).
- **Frontend V3:**
  - `FrontEnd/src/views/admin/residents/ResidentStatisticsPanel.jsx` tại tab `"Thống kê"` của `/admin/residents`: chọn `asOfDate`, `fromDate`, `toDate` và hiển thị 6 thẻ thống kê kết nối `/api/admin/resident-statistics`.

## 3. Kết quả kiểm thử tổng hợp (Full Regression trên MySQL 8.4)

Lệnh chạy từ `Backend/` (sau khi nạp `Backend/.env.local`):
```powershell
.\mvnw.cmd -B test
```

**Tổng kết Surefire:** **123/123 PASS · 0 Failures · 0 Errors · 0 Skipped** (02:45 min trên 30 test class sau khi merge `origin/main`).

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
| FEE (FEE-01..06 từ `origin/main`) | `FeeControllerMockMvcTests` (2), `BillIssuanceConcurrencyTests` (1), `BillIssuanceServiceTests` (9), `FeeCampaignIssuanceRollbackTests` (1), `FeeCampaignIssuanceServiceTests` (3), `FeeTypeAndCampaignServiceTests` (4), `Fee05IntegrationTests` (2), `FeeContributionServiceIntegrationTests` (3), `FeeStatisticsServiceTests` (2), `InvoiceServiceIntegrationTests` (3), `NotificationAndResidentPortalTests` (4), `PaymentLedgerServiceTests` (5) | **PASS (39/39)** |

## 4. Kết quả Frontend Production Build, HTTP Smoke Test & Browser Smoke Test
- **Frontend Production Build** (`cd FrontEnd; npm.cmd run build`): **PASS** (0 lỗi build, 0 cảnh báo ESLint trong toàn bộ các file RES mới ở `views/admin/households/*`, `views/admin/apartment/ApartmentRoomsPanel.jsx`, `views/admin/residents/*`, `views/user/requests/*`).
- **HTTP Smoke Test** (`powershell -ExecutionPolicy Bypass -File .\scripts\smoke-test.ps1` + probe toàn bộ API V3): **PASS (`SMOKE_EXIT 0`)** — `ST-001..ST-008`, `ENV-CORS` và các endpoint `/api/admin/apartments`, `/api/admin/households`, `/api/admin/residents`, `/api/admin/residence-events`, `/api/admin/resident-requests`, `/api/admin/resident-statistics`, `/api/admin/fee-statistics` đều trả `HTTP 200`.
- **Browser Smoke Test** (`http://localhost:3000` kết nối Backend `http://localhost:9090` + MySQL 8.4):
  - Đăng nhập admin → chuyển hướng `/admin/data-tables` thành công (**PASS**).
  - Xác nhận đầy đủ 12 menu sidebar Admin (giữ nguyên toàn bộ menu cũ & menu `Báo cáo tài chính` từ `origin/main`, bổ sung `Quản lý hộ gia đình` và `Nhân khẩu & cư trú`) (**PASS**).
  - Mở `/admin/apartment`: hiển thị cả 2 tab `"Căn hộ & phòng"` (RES-02 V3) và `"Danh sách / Import - Export"`, đóng/mở modal `"Thêm căn hộ"` không lỗi (**PASS**).
  - Mở `/admin/households` (RES-01): tải danh sách không lỗi (**PASS**).
  - Mở `/admin/residents`: kiểm tra đủ 4 tab `"Hồ sơ nhân khẩu"` (RES-02), `"Biến động cư trú"` (RES-03), `"Yêu cầu & phản ánh"` (RES-04), `"Thống kê"` (RES-05, đủ 6 thẻ chỉ số) — tất cả hiển thị & mở modal không lỗi (**PASS**).
  - Đăng nhập cư dân và mở `/user/requests` (RES-04): gửi yêu cầu `UPDATE_INFO` thành công, bản ghi xuất hiện trong `"Yêu cầu của tôi"` và mở rộng chi tiết với 0 lỗi console (**PASS**).

## 5. Xác nhận Schema V3 & đồng bộ `origin/main`
- **Schema V3 & tích hợp `origin/main`:** Không chỉnh sửa migration V1–V3, giữ nguyên toàn bộ repository method của FEE (`lockInvoiceHousehold`), VEH và UTL (`utilityOptions`, `findForUtilityEntry`, `findEffectiveOn`) trong `HouseholdRepository.java`; `SchemaFreezeTests` (4/4) và toàn bộ 123 bài kiểm thử đều PASS.
- **Hoàn thiện Frontend RES-01..05:** Toàn bộ RES-01 đến RES-05 đã có đầy đủ giao diện React kết nối API V3, tận dụng hệ thống component Chakra UI / Horizon UI có sẵn mà không thiết kế lại hay làm vỡ các trang hiện hữu.

# Báo cáo kiểm thử RES-01 — Household & Membership Management

**Ngày cập nhật:** 09/12/2026 · **Branch:** `feature/6-households` · **Issue:** #6 (RES-01)

## 1. Môi trường kiểm thử
- **Backend:** Java 21.0.9 (compile target Java 17), Spring Boot 3.4.3, Maven Wrapper (`.\mvnw.cmd`)
- **Database:** MySQL 8.4 riêng (`docker compose -f mysql/docker-compose.yml up -d`, container `bluemoon-mysql` cổng `127.0.0.1:3307`), cấu hình từ `Backend/.env.local`. Flyway áp dụng nguyên vẹn V1–V3, Hibernate `validate`.
- **Frontend:** Node.js / React (`react-scripts build`, production bundle `build/static/js/main.91e2fc5b.js`)

## 2. Phạm vi đã triển khai
- **Backend:**
  - `AdminHouseholdController.java` (`/api/admin/households`), `HouseholdService.java`, `HouseholdDtos.java`
  - CRUD hộ gia đình, tìm kiếm/lọc theo mã hộ, căn hộ, cư dân, trạng thái (`SCHEDULED`/`ACTIVE`/`ENDED`), phân trang.
  - Thêm/sửa/kết thúc thành viên (`memberships`), chuyển chủ hộ nguyên tử (`PUT /api/admin/households/{id}/transfer-head`) giữ nguyên lịch sử.
  - Quy tắc khoảng nửa mở `[start, end)`: không chồng lấn hộ trên cùng căn hộ, không chồng lấn nơi ở chính (`is_primary`) của cư dân, đúng 1 chủ hộ xuyên suốt thời gian hoạt động, khoảng membership nằm trong khoảng hộ.
  - Khóa bi quan (`PESSIMISTIC_WRITE`) theo thứ tự nhất quán (`apartments` → `households` → `residents` tăng dần ID) chống race condition khi tạo hộ/membership đồng thời.
  - Chặn kết thúc/thu hẹp hộ hoặc thành viên (`409 CONFLICT`) nếu còn tham chiếu vượt quá khoảng hiệu lực ở `vehicles`, `parking_rentals`, `utility_charges`, `bills`, hoặc `residence_events`.
- **Frontend:**
  - `FrontEnd/src/views/admin/households/` (`index.jsx`, `HouseholdCreateDialog.jsx`, `HouseholdDetailDialog.jsx`, `householdDisplay.js`) và route `/admin/households` trong `FrontEnd/src/routes.js`.

## 3. Kết quả kiểm thử thực tế

| Hạng mục | Lệnh chạy | Kết quả | Chi tiết |
|---|---|---|---|
| Integration Test RES-01 (`HouseholdHttpTests`) | Chạy trong `.\mvnw.cmd -B test` | **PASS (5/5)** | `Failures: 0, Errors: 0, Skipped: 0` (6.084 s) |
| Toàn bộ Maven Test Suite (30 test class) | `.\mvnw.cmd -B test` trên MySQL 8.4 | **PASS (123/123)** | `Failures: 0, Errors: 0, Skipped: 0` (02:45 min) |
| Frontend Production Build | `cd FrontEnd; npm.cmd run build` | **PASS** | 0 lỗi build, 0 warning ở `views/admin/households/*` |
| HTTP & Browser Smoke Test (`http://localhost:3000`) | `scripts\smoke-test.ps1` + kiểm thử trình duyệt (`9090` + `3000`) | **PASS** | `SMOKE_EXIT 0`; đăng nhập admin/cư dân, đủ 12 menu sidebar, `/admin/households` hiển thị bình thường |

### Chi tiết các kịch bản đã kiểm chứng trong `HouseholdHttpTests` (5/5 PASS)
1. `crudSearchFilterAndApartmentIntervalRules`: CRUD hộ, tìm kiếm theo mã hộ/cư dân/căn hộ/trạng thái, chặn trùng mã hộ (`409`), chặn đổi `apartmentId` (`409`), kiểm tra khoảng hữu hạn liền kề `[T-20, T)` và `[T, T+20)` hợp lệ, chồng lấn trả `409`.
2. `membershipRulesPrimaryResidenceAndAtomicHeadTransfer`: Membership ngoài khoảng hộ (`400`), thêm chủ hộ thứ 2 (`409`), chặn chồng lấn `is_primary` giữa 2 hộ (`409`), cho phép `is_primary=false`, chặn kết thúc trực tiếp chủ hộ (`409`), chuyển chủ hộ nguyên tử giữ lịch sử 4 bản ghi, kết thúc thành viên idempotent.
3. `downstreamReferencesBlockInvalidHouseholdOrMemberShrinkage`:
   - Xe (`vehicles`) đang hiệu lực → chặn kết thúc thành viên và đóng hộ (`409`).
   - Hợp đồng thuê chỗ đỗ (`parking_rentals`) đang hiệu lực → chặn đóng hộ (`409`).
   - Chứng từ tiện ích (`utility_charges`) kỳ sau → chặn đóng hộ (`409`).
   - Khoản thu (`bills`) kỳ sau → chặn đóng hộ (`409`).
   - Biến động cư trú (`residence_events`) sau ngày kết thúc → chặn đóng hộ (`409`).
   - Sau khi tất cả tham chiếu kết thúc `<= endDate`, đóng hộ thành công (`200`) và đóng đồng bộ các membership còn mở.
4. `concurrentApartmentCreateAndPrimaryResidenceSerializeCleanly`: 2 luồng đồng thời tạo hộ hữu hạn trên cùng căn hộ và 2 luồng đồng thời tạo `is_primary` trên cùng cư dân → đúng 1 `201 CREATED` và 1 `409 CONFLICT`.
5. `enforcesAdminAuthorizationAndValidationErrors`: Chặn thiếu token, token sai, và `ROLE_USER` (`403 FORBIDDEN`); kiểm tra `400`/`404`.

## 4. Xác nhận Schema V3 và không ảnh hưởng module khác
- Không chỉnh sửa bất kỳ migration V1–V3 nào; `SchemaFreezeTests` (4/4) và `BusinessDatabaseTests` (3/3) đều PASS.
- Toàn bộ test của các module khác (`LoginHttpTests`, `ResidentRegistrationHttpTests`, `AccountAdministrationHttpTests`, `VehicleHttpTests`, `ParkingHttpTests`, `ParkingFeeHttpTests`, `UtilityChargeHttpTests`, `Fee*`, `BillIssuance*`) đều PASS.
- Trên trình duyệt, đủ 12 menu admin trong sidebar (bao gồm cả `Báo cáo tài chính` từ `origin/main` và `Nhân khẩu & cư trú`).

## 5. Giới hạn thực tế
- Browser smoke test ghi nhận 1 lỗi console có sẵn ở `NavbarLinksAdmin` legacy (`Error fetching notifications: TypeError: Cannot read properties of undefined (reading 'filter')`), không thuộc phạm vi RES-01.
- Origin truy cập Frontend bắt buộc là `http://localhost:3000` theo whitelist CORS hiện tại của Backend (`http://127.0.0.1:3000` bị chặn CORS).

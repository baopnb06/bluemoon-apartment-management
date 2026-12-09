# Báo cáo kiểm thử RES-03 — Residence Events & Temporary Residence Management

**Ngày cập nhật:** 09/12/2026 · **Branch:** `feature/6-households` · **Issue:** RES-03

## 1. Môi trường kiểm thử
- **Backend:** Java 21.0.9 (compile target Java 17), Spring Boot 3.4.3, Maven Wrapper (`.\mvnw.cmd`)
- **Database:** MySQL 8.4 riêng (`bluemoon-mysql` cổng `127.0.0.1:3307`, cấu hình từ `Backend/.env.local`), Flyway V1–V3, Hibernate `validate`.
- **Frontend:** React production build (`npm.cmd run build`).

## 2. Thành phần đã triển khai
- **Backend V3:**
  - `Res03Dtos.java`, `AdminResidenceEventService.java`, `AdminResidenceEventController.java` (`/api/admin/residence-events`).
  - Hỗ trợ đầy đủ enum `ResidenceEventType` V3: `MOVE_IN`, `MOVE_OUT`, `RELATIONSHIP_CHANGE`, `TEMPORARY_STAY`, `TEMPORARY_ABSENCE`, `BIRTH`, `DEATH`, `OTHER`.
  - Khóa bi quan dòng cha (`households` → `residents`) nhất quán với `HouseholdService`.
  - Kiểm tra khoảng hiệu lực `[effectiveFrom, effectiveTo)` nằm trong khoảng hiệu lực của `membership`; `TEMPORARY_STAY`/`TEMPORARY_ABSENCE` bắt buộc có `effectiveTo` và không thay đổi `is_primary`.
  - `MOVE_OUT`/`DEATH`: cập nhật `memberships.end_date` và ghi `residence_events` nguyên tử trong cùng transaction; bắt buộc `effectiveFrom > membership.startDate`; chặn kết thúc chủ hộ khi hộ còn thành viên khác hoạt động (`409`); chặn khi thành viên còn phương tiện (`vehicles`) hoặc biến động cư trú (`residence_events`) vượt quá `effectiveFrom` (`409`).
  - `RELATIONSHIP_CHANGE`: cập nhật `relationship_to_head` và ghi event nguyên tử; chặn đổi quan hệ của chủ hộ (`409`).
  - Tìm kiếm, lọc theo `householdId`, `residentId`, `eventType`, `fromDate`, `toDate`, phân trang.
- **Tests:** `Res03HttpTests.java` (kết hợp `HouseholdHttpTests.java` cho luồng đóng hộ có xe/hợp đồng thuê/tiện ích/khoản thu).
- **Frontend V3:**
  - `FrontEnd/src/views/admin/residents/ResidenceEventsPanel.jsx` tại tab `"Biến động cư trú"` của `/admin/residents`: tìm kiếm, lọc theo loại biến động & khoảng ngày, phân trang, và modal `"Ghi nhận biến động"` kết nối `/api/admin/residence-events` (tra cứu cư dân → chọn membership hiệu lực → ghi nhận tạm trú, tạm vắng, đổi quan hệ chủ hộ, chuyển đến/chuyển đi...).

## 3. Kết quả kiểm thử thực tế

| Hạng mục | Lệnh chạy | Kết quả | Chi tiết |
|---|---|---|---|
| Integration Test RES-03 (`Res03HttpTests`) | Chạy trong `.\mvnw.cmd -B test` | **PASS (3/3)** | `Failures: 0, Errors: 0, Skipped: 0` (0.508 s) |
| Toàn bộ Maven Test Suite (30 test class) | `.\mvnw.cmd -B test` trên MySQL 8.4 | **PASS (123/123)** | `Failures: 0, Errors: 0, Skipped: 0` |
| Frontend Production Build | `cd FrontEnd; npm.cmd run build` | **PASS** | 0 lỗi build, 0 warning ESLint ở các file RES mới |
| Browser Smoke Test | Trình duyệt `http://localhost:3000/admin/residents` | **PASS** | Tab `"Biến động cư trú"` và modal `"Ghi nhận biến động"` tải danh sách cư dân & hiển thị không lỗi |

### Chi tiết các kịch bản đã kiểm chứng trong `Res03HttpTests` (3/3 PASS)
1. `enforcesAdminAuthorization`: Chặn `ROLE_USER` (`403 FORBIDDEN`).
2. `recordsTemporaryAbsenceRelationshipChangeAndMoveOutAtomically`:
   - `TEMPORARY_ABSENCE` thiếu `effectiveTo` → `400 BAD_REQUEST`.
   - `TEMPORARY_ABSENCE` hợp lệ `[TODAY, TODAY+10)` → `201 CREATED`, `is_primary` giữ nguyên `true`.
   - `RELATIONSHIP_CHANGE` → `201 CREATED`, cập nhật `relationship_to_head` nguyên tử.
   - `MOVE_OUT` cho chủ hộ khi còn thành viên khác → `409 CONFLICT`.
   - `MOVE_OUT` cho thành viên trước ngày kết thúc tạm vắng (`TODAY+1 < TODAY+10`) → `409 CONFLICT`.
   - `MOVE_OUT` cho thành viên tại mốc `TODAY+10` → `201 CREATED`, cập nhật `memberships.end_date = TODAY+10`.
   - Lọc danh sách biến động theo `householdId` & `eventType` trả đúng bản ghi.
3. `testsTemporaryStayHouseholdTransferAndDownstreamVehicleBlocking`:
   - `TEMPORARY_STAY` `[TODAY-3, TODAY)` → `201 CREATED`, `is_primary` giữ nguyên `true`.
   - Thành viên đang đứng tên xe (`vehicles.registered_until IS NULL`) → `MOVE_OUT` bị chặn (`409 CONFLICT`).
   - Sau khi kết thúc xe tại `TODAY`, `MOVE_OUT` tại `TODAY` thành công (`201 CREATED`), đặt `end_date = TODAY`.
   - **Chuyển hộ:** thêm cùng cư dân làm `is_primary = true` sang hộ mới tại `TODAY-1` (chồng lấn) → `409 CONFLICT`; thêm tại `TODAY` (liền kề `[start, TODAY)` và `[TODAY, null)`) → `201 CREATED`, sau đó ghi nhận `MOVE_IN` thành công (`201 CREATED`).

## 4. Xác nhận Schema V3 và giới hạn thực tế
- Giữ nguyên schema V3; không tạo sự kiện giả cho dữ liệu cũ; `SchemaFreezeTests` (4/4) PASS.
- Đã hoàn thiện đầy đủ cả Backend V3 API, Integration Tests và màn hình Frontend quản trị biến động cư trú tại `/admin/residents`.

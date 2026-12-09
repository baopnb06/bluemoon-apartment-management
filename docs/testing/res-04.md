# Báo cáo kiểm thử RES-04 — Resident Requests & Complaints

**Ngày cập nhật:** 09/12/2026 · **Branch:** `feature/6-households` · **Issue:** RES-04

## 1. Môi trường kiểm thử
- **Backend:** Java 21.0.9 (compile target Java 17), Spring Boot 3.4.3, Maven Wrapper (`.\mvnw.cmd`)
- **Database:** MySQL 8.4 riêng (`bluemoon-mysql` cổng `127.0.0.1:3307`, cấu hình từ `Backend/.env.local`), Flyway V1–V3, Hibernate `validate`.
- **Frontend:** React production build (`npm.cmd run build`).

## 2. Thành phần đã triển khai
- **Backend V3:**
  - `Res04Dtos.java`, `ResidentRequestService.java`
  - `ResidentRequestController.java` (`/api/resident/requests`): cư dân gửi `UPDATE_INFO`, `COMPLAINT`, `SUGGESTION` cho chính `residentId` gắn với tài khoản đang đăng nhập; xem danh sách/chi tiết yêu cầu của mình; chặn xem chéo yêu cầu của cư dân khác (`403 FORBIDDEN`).
  - `AdminResidentRequestController.java` (`/api/admin/resident-requests`): admin xem danh sách, lọc theo trạng thái/loại yêu cầu và duyệt/từ chối (`PUT /api/admin/resident-requests/{id}/review`).
  - Khóa `PESSIMISTIC_WRITE` trên bản ghi `resident_requests` chống duyệt đồng thời 2 lần (`409 CONFLICT`).
  - Khi duyệt `UPDATE_INFO`: chỉ cập nhật các trường whitelist (`fullName`, `phone`, `email`, `gender`, `birthDate`, `birthYear`), bỏ qua các trường hệ thống/nhạy cảm (`role`, `password`, v.v.); kiểm tra trùng `email` không phân biệt hoa/thường đồng bộ với AUTH-02.
- **Tests:** `Res04HttpTests.java`.
- **Frontend V3:**
  - Giao diện cư dân `FrontEnd/src/views/user/requests/index.jsx` tại `/user/requests` (`"Yêu cầu & phản ánh"`): form gửi `COMPLAINT`, `SUGGESTION`, `UPDATE_INFO` (nhập các trường đề nghị cập nhật) và danh sách `"Yêu cầu của tôi"` kèm xem chi tiết/phản hồi kết nối `/api/resident/requests`.
  - Giao diện quản trị `FrontEnd/src/views/admin/residents/ResidentRequestsPanel.jsx` tại tab `"Yêu cầu & phản ánh"` của `/admin/residents`: tìm kiếm, lọc theo trạng thái/loại yêu cầu, và modal xử lý duyệt/từ chối/giải quyết kết nối `/api/admin/resident-requests`.

## 3. Kết quả kiểm thử thực tế

| Hạng mục | Lệnh chạy | Kết quả | Chi tiết |
|---|---|---|---|
| Integration Test RES-04 (`Res04HttpTests`) | Chạy trong `.\mvnw.cmd -B test` | **PASS (1/1)** | `Failures: 0, Errors: 0, Skipped: 0` (0.171 s) |
| Toàn bộ Maven Test Suite (30 test class) | `.\mvnw.cmd -B test` trên MySQL 8.4 | **PASS (123/123)** | `Failures: 0, Errors: 0, Skipped: 0` |
| Frontend Production Build | `cd FrontEnd; npm.cmd run build` | **PASS** | 0 lỗi build, 0 warning ESLint ở các file RES mới |
| Browser E2E Smoke Test | Trình duyệt `http://localhost:3000/user/requests` & `/admin/residents` | **PASS** | Cư dân gửi yêu cầu `UPDATE_INFO` thành công, hiển thị ở `"Yêu cầu của tôi"` và mở rộng chi tiết 0 lỗi console; tab quản trị `"Yêu cầu & phản ánh"` hiển thị không lỗi |

### Chi tiết các kịch bản đã kiểm chứng trong `Res04HttpTests` (1/1 PASS)
1. Cư dân 1 gửi yêu cầu `UPDATE_INFO` kèm cả `phone` (trong whitelist) và `role: "ADMIN"` (ngoài whitelist) → `201 CREATED`.
2. Cư dân 2 truy cập chi tiết yêu cầu của Cư dân 1 → `403 FORBIDDEN`.
3. Cư dân 1 truy cập endpoint `/api/admin/resident-requests` → `403 FORBIDDEN`.
4. Admin duyệt `APPROVED` → cập nhật `residents.phone = "0988777666"`, giữ nguyên `residents.role = "RESIDENT"`.
5. Admin duyệt lại cùng yêu cầu lần 2 → `409 CONFLICT`.

## 4. Xác nhận Schema V3 và giới hạn thực tế
- Giữ nguyên schema V3 và không sửa `SecurityConfig` / JWT chung của module AUTH; `SchemaFreezeTests` (4/4) và toàn bộ test AUTH đều PASS.
- Đã hoàn thiện đầy đủ cả Backend V3 API, Integration Tests và giao diện Frontend cho cả cư dân (`/user/requests`) lẫn quản trị viên (`/admin/residents`).

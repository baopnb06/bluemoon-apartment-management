# G01.01.11 — Kế hoạch baseline smoke test

## Mục tiêu và phạm vi

Kiểm tra khả năng khởi động của React, Spring Boot và MySQL, luồng login/JWT/logout, các API đọc căn hộ, cư dân và hóa đơn, production build và test có sẵn. Dùng dữ liệu hiện có, chấp nhận mảng rỗng và kiểm tra các trường cơ bản khi có bản ghi. Không chạy các thao tác tạo, cập nhật hoặc xóa nghiệp vụ, OTP, SMTP, payment, load test hay stress test.

## Điều kiện chạy

- Frontend tại `http://localhost:3000`, Backend tại `http://localhost:9090`, MySQL tại `127.0.0.1:3307` trong container `bluemoon-mysql`.
- Dùng Java 17 và Maven Wrapper. Frontend dùng Node/npm và dependency đã cài từ lockfile.
- Kiểm tra sự hiện diện của `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` trong cấu hình Backend, và `REACT_APP_API_BASE_URL` trong cấu hình Frontend. Chỉ ghi nhận tình trạng cấu hình. Kiểm tra Docker health và chạy `SELECT 1` với application user để xác minh MySQL.
- Cấu hình bootstrap chỉ dùng để lấy credential hiện có khi vẫn hợp lệ. Script ưu tiên `-AdminCredential`, rồi đến biến môi trường, rồi `Backend/.env.local`. Dùng `Get-Credential` nếu mật khẩu local hiện tại khác mật khẩu bootstrap.
- Với Backend do QA khởi động và test `contextLoads`, dùng DB đã đồng bộ Flyway theo [README](../../README.md#đồng-bộ-schema-với-flyway). Giữ `ddl-auto=validate` và SQL init tắt theo cấu hình ứng dụng. Đặt `ADMIN_BOOTSTRAP_ENABLED=false`, `DEMO_SEED_APARTMENTS=false`, `DEMO_SEED_BUSINESS=false` và thêm `sessionVariables=transaction_read_only=1` vào JDBC URL của phiên smoke test. Test migration và `BusinessDatabaseTests` dùng MySQL thử nghiệm riêng với quyền ghi.

## Ma trận kiểm thử

| ID | Thao tác | Kỳ vọng |
|---|---|---|
| ST-001 | `GET /` tại Frontend | HTTP 200, HTML có React mount point và tham chiếu script. |
| ENV-CORS | `OPTIONS /api/auth/login` với origin Frontend và preflight cho JSON POST | HTTP 200/204, origin được phép. |
| ST-002 | `POST /api/auth/login`, JSON `{name,password}` với giá trị ngẫu nhiên | HTTP 400/401/403 từ chối đăng nhập. HTTP 5xx là lỗi xử lý. |
| ST-003 | `POST /api/auth/login`, cùng cấu trúc JSON với tài khoản admin hiện có | HTTP 200 trả compact JWT trực tiếp trong body. |
| ST-004 | `GET /api/admin/users` không kèm auth | HTTP 401/403. |
| ST-005 | `GET /api/admin/users` với `Authorization: Bearer <JWT>` | HTTP 200, mảng JSON có các trường `id`, `name`, `role`, `activation` khi có bản ghi. |
| ST-006 | `GET /api/admin/apartments` với Bearer JWT | HTTP 200, JSON phân trang chứa mảng `items`. |
| ST-007 | `GET /api/residents/admin/filter` với Bearer JWT và không truyền bộ lọc | HTTP 200, mảng JSON cư dân. |
| ST-008 | `GET /api/admin/bills` với Bearer JWT | HTTP 200, mảng JSON hóa đơn. Kiểm tra khoản thu độc lập chỉ áp dụng nếu có controller tương ứng. |
| ST-009 | Login trên trình duyệt, kiểm tra route `/admin/data-tables`, nội dung Dashboard và request nền từ layout | Điều hướng thành công và Dashboard render. Kiểm tra request thông báo của navbar, ghi riêng kết quả vì Dashboard dùng nội dung tĩnh. |
| ST-010 | Chọn **Log out**, sau đó truy cập lại Dashboard | Xóa khóa `token` trong `localStorage`, về `/auth/sign-in` và chuyển về login khi mở lại Dashboard. |
| ST-011 | `npm.cmd run build` tại `FrontEnd` | Exit 0 và tạo `build/index.html`. Ghi lại cảnh báo hiện có. |
| ST-012 | `.\mvnw.cmd -B clean compile` tại `Backend` | Exit 0 với JDK 17. |
| ST-013 | Surefire chạy `DemoApplicationTests.contextLoads` với cấu hình chỉ đọc. Jest khám phá test Frontend | Context load thành công, Flyway có một dòng V1 thành công kiểu `SQL` hoặc `BASELINE` cùng các dòng V2 và V3 kiểu `SQL` thành công. Ghi số lượng test thực tế. |

## Cách chạy lại

Từ thư mục gốc, chạy PowerShell HTTP runner sau khi dịch vụ sẵn sàng.

```powershell
powershell -NoProfile -File scripts/smoke-test.ps1
$LASTEXITCODE
```

Có thể gọi `& .\scripts\smoke-test.ps1 -AdminCredential (Get-Credential)` để nhập credential an toàn. Có thể đổi `-FrontendUrl`, `-BackendUrl`, `-BackendEnvFile` và `-TimeoutSeconds`. Runner chỉ chấp nhận loopback origin, không theo redirect, không dùng proxy hay cookie, và chỉ in trạng thái HTTP, loại kết quả và số mục. Exit code `0` khi toàn bộ HTTP test áp dụng đã qua, `1` khi có `FAIL`, `2` khi có `BLOCKED` và không có `FAIL`. Các mục ngoài HTTP suite được hiển thị là `NOT RUN`, riêng khoản thu độc lập được ghi `NOT APPLICABLE`.

Để kiểm tra UI thủ công, mở cửa sổ riêng tư, truy cập `/auth/sign-in`, đăng nhập bằng admin local và xác nhận xuất hiện nội dung “Giới thiệu về BlueMoon” tại `/admin/data-tables`. Dùng menu avatar để **Log out**, xác nhận về trang đăng nhập rồi mở lại Dashboard để kiểm tra redirect. Nếu kiểm tra storage, chỉ xác nhận khóa `token` có hoặc không tồn tại. Tránh sao chép console, giá trị storage, nội dung request hoặc HAR vì ứng dụng hiện có logging nhạy cảm.

Để rà soát test Frontend, chạy `npm.cmd test -- '--watchAll=false' '--runInBand' '--listTests'` tại `FrontEnd`. Build, Maven compile và Surefire được thực thi riêng. Chỉ so sánh số lượng bản ghi trước/sau như một phép kiểm tra bổ sung. Bảo vệ chính đến từ phạm vi API đọc và cấu hình JDBC chỉ đọc.


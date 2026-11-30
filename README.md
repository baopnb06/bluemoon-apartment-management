# BlueMoon Apartment Management System

## 1. Giới thiệu dự án

BlueMoon là hệ thống quản lý chung cư được phát triển trong môn Công nghệ phần mềm bởi nhóm bốn thành viên. Dự án mở rộng từ template thực hành có sẵn.

## 2. Mục tiêu

Cung cấp một ứng dụng quản lý tài khoản, căn hộ, cư dân và hóa đơn. Baseline đầu tiên giúp các thành viên chạy cùng cấu hình local, kiểm tra các luồng chính và có căn cứ để tiếp tục phát triển.

## 3. Trạng thái phát triển

Development Baseline v0.1.0 là mốc đề xuất cho repo phát triển riêng tư. Đã có bằng chứng smoke test cho login admin, quyền truy cập cơ bản, các API danh sách, Dashboard và logout. Xem [baseline và phạm vi đã xác minh](docs/project/development-baseline.md).

## 4. Technology stack

- Backend dùng Java 17, Spring Boot 3.4.3, Maven Wrapper, Spring Security, JWT, Spring Data JPA và Hibernate.
- Frontend dùng React 18, React Router, Chakra UI, Axios và React Scripts 5.0.1. ESLint Plugin Jest được ghim tại 25.6.0.
- Database dùng MySQL 8.4 và Docker Compose. Môi trường được kiểm tra dùng Windows, PowerShell, Node.js 22.17.0 và npm 10.9.2.

## 5. Kiến trúc tổng quát

| Thành phần | Trách nhiệm | Địa chỉ local |
|---|---|---|
| React Frontend | Giao diện, điều hướng và gọi REST API | **http://localhost:3000** |
| Spring Boot Backend | Xử lý API, xác thực JWT và truy cập MySQL qua JPA | **http://localhost:9090** |
| MySQL | Lưu dữ liệu nghiệp vụ trong Docker named volume | **127.0.0.1:3307**, schema **bluemoon_db** |

Frontend gửi JWT trong Authorization Bearer header sau khi đăng nhập. Backend giữ các cấu hình bí mật của database, JWT và SMTP.

## 6. Cấu trúc repository

| Đường dẫn | Nội dung |
|---|---|
| `Backend/` | Spring Boot, Java source/test, Maven Wrapper, cấu hình mẫu và `start-local.ps1` |
| `FrontEnd/` | React, static assets, manifest và npm lockfile |
| `mysql/` | Docker Compose và cấu hình MySQL mẫu |
| `scripts/` | PowerShell smoke runner |
| `docs/` | Tài liệu project, kiểm thử và bảo mật |

## 7. Prerequisites

- Git, PowerShell 5.1 trở lên, JDK 17 và Java trên `PATH`. Nếu đặt `JAVA_HOME`, trỏ vào JDK 17.
- Docker Desktop chạy Linux containers với Docker Compose. Kiểm tra bằng `docker info` và `docker compose version`.
- Node.js 22 và npm 10 theo cấu hình đã kiểm tra. Kiểm tra bằng `node --version` và `npm.cmd --version`.
- Kết nối tới registry khi cache chưa có npm packages, Maven distribution hoặc Java dependencies. Wrapper 3.3.2 tự dùng Maven 3.9.9.

## 8. Docker và MySQL

`mysql/docker-compose.yml` dùng image `mysql:8.4`, container `bluemoon-mysql`, named volume `bluemoon_mysql_data` của Compose và bind loopback. `mysql/.env.example` đặt cổng host 3307, schema `bluemoon_db` và tài khoản ứng dụng `bluemoon_app`.

| Biến | Công dụng |
|---|---|
| `MYSQL_ROOT_PASSWORD` | Mật khẩu quản trị MySQL, dùng cho khởi tạo hoặc quản trị DB. |
| `MYSQL_PASSWORD` | Mật khẩu của MySQL application user trong lần khởi tạo volume. |
| `DB_PASSWORD` | Mật khẩu Backend dùng với `DB_USERNAME`. Phải khớp mật khẩu hiện hành của application user trong MySQL. |
| `ADMIN_PASSWORD` | Mật khẩu tài khoản admin BlueMoon khi bootstrap lần đầu. |
| `JWT_SECRET` | Signing key Backend dùng cho JWT. Với HS256, tạo 32 byte ngẫu nhiên bằng bộ sinh mật mã rồi mã hóa Base64. |

Đổi `MYSQL_PASSWORD` trong file env chỉ đổi giá trị cấu hình container. Tài khoản MySQL đã lưu trong volume vẫn dùng mật khẩu cũ cho đến khi được đổi bằng quy trình quản trị DB. **`docker compose down -v` xóa volume đã khai báo và dữ liệu MySQL nằm trong volume đó.**

## 9. Cấu hình Backend

Điền `Backend/.env.local` từ mẫu `Backend/.env.example`. Dùng mỗi dòng `KEY=value` và để trống dòng hoặc bắt đầu dòng chú thích bằng `#`. Launcher đọc giá trị nguyên văn, nên tránh thêm dấu nháy quanh giá trị nếu dấu nháy không thuộc giá trị.

- `SERVER_PORT` mặc định 9090. `DB_URL` mẫu là `jdbc:mysql://127.0.0.1:3307/bluemoon_db`. Điền `DB_USERNAME`, `DB_PASSWORD` và `JWT_SECRET` cho môi trường local.
- `DDL_AUTO=update` trong mẫu phục vụ khởi tạo/cập nhật schema local. Trên DB đã có schema, có thể dùng `validate` cho phiên kiểm thử như trong smoke test plan.
- Các biến `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME` và `MAIL_PASSWORD` cấu hình SMTP. Gửi OTP hoặc email thật cần SMTP đã xác minh. Cách chạy local cơ bản dùng tài khoản admin bootstrap, không cần gửi mail.
- `COOKIE_SAME_SITE=lax` và `COOKIE_SECURE=false` phục vụ HTTP local. Trước production cần HTTPS, secure session cookie, CORS theo môi trường, secret store và quy trình migration riêng. Xem [checklist bảo mật](docs/security/pre-baseline-security-checklist.md).

## 10. Cấu hình Frontend

Tạo `FrontEnd/.env` từ `FrontEnd/.env.example`. Giữ `REACT_APP_API_BASE_URL=http://localhost:9090` để khớp Backend và CORS local. Các biến `REACT_APP_*` có thể xuất hiện trong browser bundle. Chỉ đặt cấu hình công khai vào file này. Khởi động lại Frontend sau khi thay đổi env.

## 11. Thiết lập lần đầu

Từ thư mục gốc, tạo các file local còn thiếu rồi điền các cấu hình ở mục 8–10. Giữ các file này ngoài Git.

```powershell
if (-not (Test-Path .\mysql\.env)) { Copy-Item .\mysql\.env.example .\mysql\.env }
if (-not (Test-Path .\Backend\.env.local)) { Copy-Item .\Backend\.env.example .\Backend\.env.local }
if (-not (Test-Path .\FrontEnd\.env)) { Copy-Item .\FrontEnd\.env.example .\FrontEnd\.env }
```

Khởi động MySQL trước Backend. Mở cửa sổ PowerShell riêng cho Backend và Frontend. Chuẩn bị bootstrap admin theo mục 16 trước lần khởi động Backend đầu tiên trên database mới nếu cần tài khoản quản trị.

## 12. Khởi động MySQL

Trong thư mục `mysql/`, sau khi điền `.env`:

```powershell
docker compose config --quiet
docker compose up -d
docker compose ps
```

Chờ service `mysql` báo healthy. Lần đầu với volume trống, image khởi tạo schema và tài khoản từ cấu hình Compose. Các lần sau dùng dữ liệu đã lưu.

## 13. Khởi động Backend

Trong thư mục `Backend/`:

```powershell
.\start-local.ps1
```

Script nạp `.env.local` vào process và gọi `.\mvnw.cmd spring-boot:run`. Chờ Tomcat lắng nghe cổng 9090. Dùng JDK 17 để chạy wrapper. Nếu PowerShell chặn script, kiểm tra policy hiện hành và làm theo cấu hình của máy hoặc nhóm.

## 14. Cài dependencies Frontend

Trong thư mục `FrontEnd/`:

```powershell
npm.cmd ci
```

Dùng `package-lock.json` để cài dependency tree. Lần cài sạch đã xác minh cài `react-error-overlay` 6.1.0, còn `preinstall` ghi phiên bản 6.0.9 vào lockfile trong bản sao thử. Sau khi cài, kiểm tra diff và giữ lockfile baseline khi review thay đổi. Thay đổi lockfile do install cần được nhóm rà riêng. Xem [bằng chứng kiểm tra lockfile và preinstall](docs/project/baseline-readiness-checklist.md).

## 15. Khởi động Frontend

Trong thư mục `FrontEnd/`:

```powershell
$env:HOST = 'localhost'
npm.cmd start
```

Mở **http://localhost:3000**. Origin này nằm trong CORS allowlist đang dùng cho local. CRA dev server chỉ phục vụ phát triển.

## 16. Khởi tạo admin lần đầu

Trên database mới, đặt `ADMIN_BOOTSTRAP_ENABLED=true` trong `Backend/.env.local`, điền `ADMIN_USERNAME`, `ADMIN_PASSWORD`, `ADMIN_FULL_NAME`, `ADMIN_PHONE` và `ADMIN_EMAIL`. Code yêu cầu mật khẩu ít nhất 12 ký tự. Khởi động Backend rồi đăng nhập bằng tài khoản đã cấu hình.

Sau khi admin được tạo và xác minh login, đặt lại `ADMIN_BOOTSTRAP_ENABLED=false` cho lần chạy tiếp theo. Bootstrap bỏ qua username đã tồn tại. Sửa `ADMIN_PASSWORD` trong file env không đổi mật khẩu tài khoản đã lưu.

## 17. Automated smoke testing

Khi MySQL, Backend và Frontend đã sẵn sàng, chạy từ thư mục gốc:

```powershell
powershell -NoProfile -File .\scripts\smoke-test.ps1
$LASTEXITCODE
```

Runner đọc credential local trong bộ nhớ. Nếu admin đang dùng mật khẩu khác cấu hình bootstrap, gọi `& .\scripts\smoke-test.ps1 -AdminCredential (Get-Credential)`. Exit `0` là các HTTP checks áp dụng đều pass, `1` có fail, `2` có blocker và không có fail. Invalid login HTTP 500 là lỗi đã biết. Xem [test plan](docs/testing/smoke-test-plan.md) và [smoke report](docs/testing/smoke-test-report.md).

## 18. Build Backend và Frontend

Chạy `.\mvnw.cmd -B compile` trong `Backend/` để xác minh biên dịch với JDK 17. `.\mvnw.cmd -B package` cũng chạy test, kể cả Spring context test. Trước khi chạy packaging có test, nạp các biến Backend vào process và chuẩn bị DB có schema với cấu hình QA chỉ đọc theo [test plan](docs/testing/smoke-test-plan.md).

Chạy `npm.cmd run build` trong `FrontEnd/`. Đầu ra là `FrontEnd/build/`.

## 19. Troubleshooting

| Triệu chứng | Kiểm tra |
|---|---|
| Docker báo không kết nối được engine | Mở Docker Desktop, chờ Linux engine sẵn sàng rồi kiểm tra `docker info`. |
| MySQL healthy nhưng Backend báo access denied | Kiểm tra `DB_USERNAME`, `DB_PASSWORD` và credential hiện hành của application user trong named volume. |
| Backend lỗi JWT key | Kiểm tra một chuỗi Base64 hợp lệ giải mã thành 32 byte và giữ key ngoài Git, log và lệnh shell. |
| Bootstrap bị bỏ qua | Kiểm tra `ADMIN_BOOTSTRAP_ENABLED` và username đã tồn tại. |
| Frontend gọi API sai hoặc gặp CORS | Kiểm tra `REACT_APP_API_BASE_URL` và dùng `http://localhost:3000` khi mở UI. |
| Wrapper dùng sai Java hoặc thiếu Maven | Kiểm tra `JAVA_HOME` và chạy `.\mvnw.cmd --version` trong `Backend/`. Khi cache trống, wrapper cần truy cập Maven repository. |
| Cổng 3000, 9090 hoặc 3307 bận | Xác định tiến trình đang giữ cổng và thống nhất cấu hình local trước khi thay đổi. |

## 20. Known limitations

- Login sai trả HTTP 500. Request `GET /api/notifications/check` trả HTTP 404 dù Dashboard vẫn render.
- Build Frontend từng ghi nhận 123 cảnh báo lint. Chưa có Jest suite trong lần khảo sát trước.
- SMTP thật, kiểm thử từ volume mới và production deployment chưa được xác minh trong tác vụ baseline.
- Authorization/DTO, OTP, cookie/CORS và dependency runtime có issue bảo mật. Full SCA còn thiếu. Xem [known issues](docs/testing/known-issues.md), [security review](docs/security/security-review-report.md) và [dependency audit](docs/security/dependency-audit.md).

## 21. Template attribution và license

- BlueMoon kế thừa template đồ án của môn Công nghệ phần mềm. Chưa xác định commit gốc và license áp dụng cho toàn bộ project template.
- Frontend giữ attribution Horizon UI Chakra và MIT license trong `FrontEnd/LICENSE`. [License trong repo](FrontEnd/LICENSE) · [Horizon UI upstream](https://github.com/horizon-ui/horizon-ui-chakra/blob/main/LICENSE)
- Template HTML bên Backend còn nhận diện Mazer và credit Saugi. Upstream Mazer công bố MIT license. Cần xác minh phiên bản vendored và notice tương ứng trước khi phân phối source. Giữ các license/notice kèm vendor assets và Maven Wrapper. [Mazer upstream license](https://github.com/zuramai/mazer/blob/main/LICENSE)

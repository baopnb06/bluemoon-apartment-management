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
- Flyway quản lý schema. Hibernate chạy `ddl-auto=validate`. Bỏ dòng `DDL_AUTO` cũ trong `Backend/.env.local` và bỏ mọi override `SPRING_JPA_HIBERNATE_DDL_AUTO`.
- `DEMO_SEED_APARTMENTS=true` tạo bộ mẫu cố định gồm 50 căn hộ khi bảng `apartments` trống. Mặc định tắt. Chỉ bật trên database demo và chạy một Backend trong lần khởi tạo mẫu hoặc bootstrap admin. Khi restart, bộ mẫu được bỏ qua nếu bảng đã có căn hộ, admin bootstrap bỏ qua username đã có.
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

### Đồng bộ schema với Flyway

Cả bốn thành viên dùng cùng bản migration và MySQL 8.4. Tham khảo [schema đang có](docs/design/erd-as-is.md) và [thiết kế mục tiêu](docs/design/erd-to-be.md). Spring Boot 3.4.3 quản lý Flyway 10.20.1, gồm module MySQL. Phiên bản Flyway này cảnh báo chưa kiểm chứng hỗ trợ MySQL 8.4. Nhóm đã kiểm tra V1 và baseline trên MySQL 8.4.13. Mỗi thay đổi schema tiếp theo dùng một migration có version mới do nhóm phân công. Giữ nguyên V1 sau khi bắt đầu áp dụng chung.

**Database mới.** Tạo schema rỗng bằng Docker Compose như trên, đặt đúng `DB_URL` và khởi động Backend ở mục 13. Flyway chạy `V1__baseline_schema.sql`, sau đó Hibernate kiểm tra mapping. V1 chỉ chứa DDL. Nếu cần dữ liệu demo, bật biến seed và bootstrap admin theo mục 9 và 16.

**Database hiện hữu.** Thực hiện một lần cho từng database local, với các Backend đã dừng. Giữ `baseline-on-migrate=false`. Nếu schema đã có bảng và chưa có history, Backend sẽ dừng lúc khởi động để chờ xử lý theo các bước sau.

1. Kiểm tra URL, cổng, schema và history bằng MySQL. Ví dụ sau dùng container Compose mặc định. Nếu đã có `flyway_schema_history`, kiểm tra version và loại migration hiện có rồi chạy Backend theo history đó. Dừng lại nếu history hoặc schema có dấu hiệu khác với bản nhóm đang dùng.

   ```powershell
   'SELECT DATABASE(), VERSION(); SHOW FULL TABLES;' |
     docker exec -i bluemoon-mysql sh -c 'MYSQL_PWD=$MYSQL_PASSWORD exec mysql -u $MYSQL_USER bluemoon_db'
   ```

2. Backup cả schema và dữ liệu bằng `mysqldump`, kiểm tra mã thoát, lưu bản dump ngoài repo ở nơi hạn chế quyền truy cập, và kiểm tra khả năng restore trên MySQL tạm riêng. Ví dụ chọn một tên file backup mới, thay đường dẫn đích bằng thư mục đã có ngoài repo. Các lệnh dùng credential container từ lúc khởi tạo. Nếu mật khẩu đã đổi, dùng MySQL client với credential hiện hành qua prompt.

   ```powershell
   docker exec bluemoon-mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysqldump -u root --single-transaction --routines --events --triggers --no-tablespaces --set-gtid-purged=OFF --result-file=/tmp/bluemoon-pre-flyway.sql bluemoon_db'
   if ($LASTEXITCODE -ne 0) { throw 'Backup thất bại' }
   docker cp bluemoon-mysql:/tmp/bluemoon-pre-flyway.sql 'D:\db-backups\bluemoon-pre-flyway.sql'
   if ($LASTEXITCODE -ne 0) { throw 'Sao chép backup thất bại' }
   docker exec bluemoon-mysql rm /tmp/bluemoon-pre-flyway.sql
   ```

3. Nhờ tài khoản quản trị tạo **schema rỗng riêng** tên `bluemoon_v1_verify` với `utf8mb4` / `utf8mb4_0900_ai_ci` và cấp quyền cho application user trên schema đó. Từ `Backend/`, nhập credential app bằng prompt và chỉ chạy `flyway:migrate` vào schema đối chứng.

   ```powershell
   $db01Credential = Get-Credential -UserName 'bluemoon_app' -Message 'Tài khoản MySQL ứng dụng'
   try {
       $env:FLYWAY_USER = $db01Credential.UserName
       $env:FLYWAY_PASSWORD = $db01Credential.GetNetworkCredential().Password
       $env:FLYWAY_URL = 'jdbc:mysql://127.0.0.1:3307/bluemoon_v1_verify'
       .\mvnw.cmd flyway:migrate '-Dflyway.target=1' '-Dflyway.locations=filesystem:src/main/resources/db/migration'
       if ($LASTEXITCODE -ne 0) { throw 'Khởi tạo schema đối chứng thất bại' }
   } finally {
       Remove-Item Env:FLYWAY_PASSWORD, Env:FLYWAY_USER, Env:FLYWAY_URL -ErrorAction SilentlyContinue
   }
   ```

4. So sánh cấu trúc hai schema. Dùng cùng client MySQL để dump DDL, loại trừ history ở schema đối chứng và bỏ bộ đếm AUTO_INCREMENT hiện thời. Kiểm tra cả charset/collation cấp schema. Nếu lệnh lỗi hoặc có khác biệt thì dừng, gửi chênh lệch cấu trúc cho Leader để thống nhất cách chuyển đổi.

   ```powershell
   $db01SchemaDefaults = @'
   SELECT CONCAT(DEFAULT_CHARACTER_SET_NAME, '/', DEFAULT_COLLATION_NAME)
   FROM information_schema.SCHEMATA
   WHERE SCHEMA_NAME IN ('bluemoon_db', 'bluemoon_v1_verify');
   '@ | docker exec -i bluemoon-mysql sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysql -u root --batch --skip-column-names'
   if ($LASTEXITCODE -ne 0) { throw 'Không đọc được charset/collation' }
   if ($db01SchemaDefaults.Count -ne 2 -or $db01SchemaDefaults -cne 'utf8mb4/utf8mb4_0900_ai_ci') {
       throw 'Charset/collation khác V1 hoặc thiếu schema. Dừng trước khi baseline.'
   }

   $schemaDump = 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysqldump -u root --no-data --routines --events --triggers --no-tablespaces --skip-lock-tables --skip-comments --skip-add-drop-table --set-gtid-purged=OFF --ignore-table=bluemoon_v1_verify.flyway_schema_history'
   $legacyDdl = docker exec bluemoon-mysql sh -c ($schemaDump + ' bluemoon_db')
   if ($LASTEXITCODE -ne 0) { throw 'Không đọc được DDL hiện hữu' }
   $referenceDdl = docker exec bluemoon-mysql sh -c ($schemaDump + ' bluemoon_v1_verify')
   if ($LASTEXITCODE -ne 0) { throw 'Không đọc được DDL đối chứng' }
   $legacyDdl = ($legacyDdl -replace ' AUTO_INCREMENT=\d+(?= DEFAULT CHARSET)', '') -join "`n"
   $referenceDdl = ($referenceDdl -replace ' AUTO_INCREMENT=\d+(?= DEFAULT CHARSET)', '') -join "`n"
   if ($legacyDdl -cne $referenceDdl) { throw 'DDL khác V1. Dừng trước khi baseline.' }
   ```

5. Sau khi kiểm tra backup, DDL và charset/collation, đặt URL đúng **database hiện hữu** ứng với `DB_URL` của Backend. Chạy lệnh đánh dấu baseline version 1. Lệnh ghi một dòng `BASELINE` trong history và giữ dữ liệu hiện hữu. Xóa biến credential Flyway khỏi process sau khi chạy.

   ```powershell
   try {
       $env:FLYWAY_USER = $db01Credential.UserName
       $env:FLYWAY_PASSWORD = $db01Credential.GetNetworkCredential().Password
       $env:FLYWAY_URL = 'jdbc:mysql://127.0.0.1:3307/bluemoon_db'
       .\mvnw.cmd flyway:baseline '-Dflyway.baselineVersion=1' '-Dflyway.baselineDescription=Verified BlueMoon schema'
       if ($LASTEXITCODE -ne 0) { throw 'Ghi baseline thất bại' }
   } finally {
       Remove-Item Env:FLYWAY_PASSWORD, Env:FLYWAY_USER, Env:FLYWAY_URL -ErrorAction SilentlyContinue
   }
   ```

6. Khởi động Backend với seed và bootstrap admin tắt trên database đang dùng. Kiểm tra startup, restart và lịch sử migration. Ở version 1, schema mới có dòng `SQL` với checksum; schema đã chuyển đổi có dòng `BASELINE`. Cả hai phải có `success=1`.

   ```sql
   SELECT installed_rank, version, description, type, checksum, success
   FROM flyway_schema_history ORDER BY installed_rank;
   ```

Xem [kiểm thử DATABASE-01](docs/testing/database-01.md) để chạy lại hai luồng trên MySQL thử nghiệm.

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

Chạy `.\mvnw.cmd -B compile` trong `Backend/` để xác minh biên dịch với JDK 17. `.\mvnw.cmd -B package` cũng chạy test, kể cả Spring context test. Trước khi chạy packaging có test, đặt `DB_URL` tới MySQL kiểm thử riêng, nạp credential ứng dụng và `JWT_SECRET` vào process, để demo seed và bootstrap admin tắt. Schema rỗng cho phép kiểm tra luôn bước áp dụng V1.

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

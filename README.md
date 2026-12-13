# BlueMoon v1.0.0 MVP

BlueMoon là ứng dụng web quản lý chung cư của nhóm môn Công nghệ phần mềm. Ban quản trị quản lý dữ liệu cư trú và thu phí. Cư dân dùng tài khoản đã cấp để gửi yêu cầu và tra cứu dữ liệu của hộ mình. [Release notes v1.0.0](docs/project/release-v1.0.0.md)

| Module | Chức năng đã triển khai |
|---|---|
| AUTH | Đăng nhập, đổi mật khẩu, quản lý tài khoản và phân quyền Admin/cư dân. Đăng ký và khôi phục qua OTP có luồng xử lý, còn giao email thật chưa được nghiệm thu. |
| RES | Căn hộ, phòng, hộ, nhân khẩu, lịch sử biến động, tạm trú/tạm vắng, yêu cầu cập nhật thông tin và phản ánh. |
| FEE | Danh mục và đợt thu, phí dịch vụ và quản lý, khoản phí riêng theo căn, đóng góp tự nguyện, hóa đơn, ghi nhận thu trực tiếp, thông báo trong ứng dụng và báo cáo. |
| VEH | Phương tiện, vị trí đỗ, hợp đồng thuê và phí tháng theo đăng ký có hiệu lực tại ngày chốt kỳ. |
| UTL | Nhập và phát hành khoản thu điện, nước, Internet theo số tiền từ nhà cung cấp. |

## Kiến trúc

```mermaid
flowchart LR
    A[Quản trị viên và cư dân] --> UI[React SPA · Chakra UI]
    UI -->|REST API · JSON · JWT| API[Spring Boot monolith]
    API --> S[Spring Security → Controller → Service]
    S --> JPA[Spring Data JPA · Hibernate]
    JPA --> DB[(MySQL 8.4 · schema V3)]
    F[Flyway] --> DB
    S -.-> SMTP[SMTP cho OTP · chưa nghiệm thu]
```

`FrontEnd/` chứa giao diện Admin và cư dân. `Backend/` phục vụ REST API, kiểm tra quyền theo vai trò và hộ, phát hành bill qua service dùng chung và ghi giao dịch vào payment ledger. `mysql/` chứa cấu hình Docker Compose local. Flyway áp các migration trước khi Hibernate kiểm tra schema. [Hợp đồng dữ liệu V3](docs/design/database-contract.md)

## 1. Công cụ và cổng local

Hướng dẫn dùng Windows PowerShell 5.1 trở lên. Cài Git, JDK 17, Node.js và Docker Desktop chạy Linux containers. IntelliJ IDEA và MySQL Workbench là tùy chọn. Lần chạy đầu cần kết nối tới Maven Central và npm registry để tải dependency.

| Thành phần | Phiên bản hoặc cấu hình |
|---|---|
| Java | JDK 17. Đặt `JAVA_HOME` trỏ tới thư mục JDK, trước thư mục `bin`. |
| Backend | Spring Boot 3.4.3, Spring Security/JWT, Spring Data JPA/Hibernate, Flyway 10.20.1. Maven Wrapper 3.3.2 tự tải Maven 3.9.9. |
| Frontend | React 18.3.1, Chakra UI, React Router, Axios và React Scripts 5.0.1. Node.js 22.17.0 và npm 10.9.2 là cặp đã kiểm chứng. |
| Database | Docker Desktop với Docker Compose CLI và image `mysql:8.4`. Các ca migration V3 đã chạy trên MySQL 8.4.13. |

| Dịch vụ | Địa chỉ |
|---|---|
| React | `http://localhost:3000`. Dùng origin này để khớp cấu hình CORS. |
| Spring Boot | `http://localhost:9090`. |
| MySQL local | `127.0.0.1:3307`, schema `bluemoon_db`. Compose ánh xạ cổng này tới cổng `3306` trong container `bluemoon-mysql`. |

```powershell
git --version
java -version
node --version
npm.cmd --version
docker version
docker compose version
```

Nếu `java -version` và Maven báo Java khác nhau, chạy `Set-Location Backend` rồi `.\mvnw.cmd --version` để xem JDK thực tế của Wrapper. Kiểm tra lại `JAVA_HOME` và `PATH` trong một PowerShell mới.

## 2. Clone và chọn nhánh

Nếu nhận bàn giao dưới dạng checkout local, mở thư mục được bàn giao và chạy `git branch --show-current` để xác nhận `release/v1.0.0`. Khi nhánh release đã được người phụ trách công bố lên GitHub, dùng tài khoản đã được cấp quyền và clone trực tiếp nhánh đó.

```powershell
git clone --branch release/v1.0.0 https://github.com/baopnb06/bluemoon-apartment-management.git
Set-Location bluemoon-apartment-management
git branch --show-current
Test-Path .\Backend\src\main\resources\db\migration\V3__schema_freeze.sql
```

Kết quả mong đợi là `release/v1.0.0` và `True`. Trong giai đoạn chuẩn bị bàn giao, các thay đổi MVP đang ở working tree trên nhánh release local. Clone từ remote chỉ lấy được nội dung đã công bố.

## 3. Tạo cấu hình local

Từ thư mục gốc, chỉ tạo các file còn thiếu. Nếu database đã có dữ liệu, giữ thông tin kết nối và mật khẩu hiện hành.

```powershell
if (-not (Test-Path .\mysql\.env)) { Copy-Item .\mysql\.env.example .\mysql\.env }
if (-not (Test-Path .\Backend\.env.local)) { Copy-Item .\Backend\.env.example .\Backend\.env.local }
if (-not (Test-Path .\FrontEnd\.env)) { Copy-Item .\FrontEnd\.env.example .\FrontEnd\.env }
```

### MySQL · `mysql/.env`

| Biến | Giá trị local |
|---|---|
| `MYSQL_PORT` | `3307` theo file mẫu. Nếu bỏ biến này, Compose dùng cổng host 3306. |
| `MYSQL_DATABASE` | `bluemoon_db`. |
| `MYSQL_USER` | `bluemoon_app` cho Backend. |
| `MYSQL_ROOT_PASSWORD` | Mật khẩu quản trị MySQL. Điền trước khi chạy Compose. |
| `MYSQL_PASSWORD` | Mật khẩu riêng cho `MYSQL_USER`. Điền trước khi chạy Compose. |

Image MySQL dùng các biến khởi tạo tài khoản và schema khi volume trống. Sau đó, việc đổi file env không tự đổi credential đã lưu trong volume. Có thể dùng hai chuỗi dài, ngẫu nhiên gồm chữ và số để tránh khác biệt cách đọc ký tự đặc biệt giữa Compose và launcher Backend.

### Backend · `Backend/.env.local`

Mỗi dòng dùng `KEY=value`. Đặt chú thích trên dòng riêng bắt đầu bằng `#`. Launcher giữ dấu nháy trong giá trị nên chỉ thêm dấu nháy nếu mật khẩu thật có ký tự đó. Các giá trị bắt buộc phải có nội dung và không bắt đầu bằng `REPLACE_`.

| Biến | Giá trị local |
|---|---|
| `DB_URL` | `jdbc:mysql://127.0.0.1:3307/bluemoon_db`. Điều chỉnh cổng/schema nếu máy dùng tên khác. |
| `DB_USERNAME`, `DB_PASSWORD` | `bluemoon_app` và mật khẩu MySQL tương ứng. Backend dùng tài khoản ứng dụng. |
| `SERVER_PORT` | `9090`. Khi đổi cổng, đổi URL API ở Frontend và tùy chọn `-BackendUrl` khi smoke test. |
| `JWT_SECRET` | Chuỗi Base64 của tối thiểu 32 byte ngẫu nhiên cho HS256. Giữ giá trị local đã có nếu vẫn hợp lệ. |
| `JWT_EXPIRATION` | `3600000` mili giây, tương đương 1 giờ. |
| `COOKIE_SAME_SITE`, `COOKIE_SECURE` | `lax`, `false` cho HTTP local. |
| `DEMO_SEED_APARTMENTS`, `DEMO_SEED_BUSINESS` | Cả hai mặc định `false`. Bật trên database demo riêng ở mục 8. |
| `ADMIN_BOOTSTRAP_ENABLED` | Mặc định `false`. Đặt `true` cho lần tạo admin đầu tiên trên database mới. |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | Tên đăng nhập, mặc định `admin` trong mẫu, và mật khẩu riêng ít nhất 12 ký tự. |
| `ADMIN_FULL_NAME`, `ADMIN_PHONE`, `ADMIN_EMAIL` | Điền đủ khi bật bootstrap. Mẫu đặt tên `System Administrator`. Dùng email chưa có trong bảng cư dân của DB đó. |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | Gmail SMTP dùng `smtp.gmail.com`, cổng `587`, địa chỉ Gmail gửi thư và Google App Password. Xem hướng dẫn bên dưới. Bootstrap Admin chạy được khi SMTP chưa cấu hình. |
| `PARKING_FEE_MOTORBIKE_UNIT_PRICE`, `PARKING_FEE_CAR_UNIT_PRICE` | Tùy chọn, mặc định 70.000 và 1.200.000 VND. Khi đợt thu đã có đơn giá, phí dùng đơn giá của đợt đó. |

Để tạo JWT key và ghi thẳng vào dòng `JWT_SECRET=` còn trống, chạy từ thư mục gốc. Lệnh giữ nguyên key đã điền.

```powershell
function New-BlueMoonJwtSecret {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $rng.GetBytes($bytes)
        [Convert]::ToBase64String($bytes)
    } finally {
        $rng.Dispose()
        [Array]::Clear($bytes, 0, $bytes.Length)
    }
}

$backendEnv = Get-Content -LiteralPath .\Backend\.env.local -Encoding UTF8
if ($backendEnv -ccontains 'JWT_SECRET=') {
    $jwtSecret = New-BlueMoonJwtSecret
    try {
        $backendEnv -creplace '^JWT_SECRET=$', ('JWT_SECRET=' + $jwtSecret) |
            Set-Content -LiteralPath .\Backend\.env.local -Encoding UTF8
    } finally {
        Remove-Variable jwtSecret
    }
}
```

### Gmail SMTP cho đăng ký và khôi phục mật khẩu

1. Bật xác minh hai bước cho tài khoản Google dùng để gửi thư và tạo một App Password cho BlueMoon. Nếu Google không cung cấp tùy chọn này cho tài khoản, dùng một tài khoản được phép theo chính sách quản trị. [Hướng dẫn Google về App Password](https://support.google.com/accounts/answer/185833)
2. Tự điền giá trị trong `Backend/.env.local`. Dùng đầy đủ địa chỉ Gmail ở `MAIL_USERNAME` và App Password ở `MAIL_PASSWORD`, bỏ khoảng trắng phân nhóm do Google hiển thị. Giữ file này ngoài Git và không chia sẻ nội dung qua chat. Backend lấy địa chỉ người gửi từ `MAIL_USERNAME`, buộc STARTTLS và kiểm tra tên máy chủ trong chứng chỉ. [Thông số Gmail SMTP](https://support.google.com/mail/answer/7104828)

   ```dotenv
   MAIL_HOST=smtp.gmail.com
   MAIL_PORT=587
   MAIL_USERNAME=
   MAIL_PASSWORD=
   ```

3. Khởi động lại Backend. Trên database thử nghiệm riêng, tạo hồ sơ cư dân chưa liên kết tài khoản với `residents.email` là hộp thư thử mà bạn kiểm soát. Tại `/auth/sign-up`, nhập email đã khai báo, kiểm tra inbox/spam và dùng OTP nhận được để hoàn tất đăng ký. OTP gửi đến địa chỉ đã lưu trong hồ sơ.
4. Đăng nhập, giữ phiên cũ ở một cửa sổ khác, rồi dùng `/auth/forgot-password` với username vừa đăng ký. Nhận OTP mới, đổi mật khẩu, xác nhận phiên cũ bị từ chối và đăng nhập bằng mật khẩu mới. Không ghi OTP, mật khẩu hay JWT vào ảnh hoặc báo cáo.

Yêu cầu gửi trả HTTP 202 khi đã được tiếp nhận để xử lý, kể cả khi hồ sơ không đủ điều kiện. HTTP 503 báo thiếu cấu hình hoặc hệ thống gửi đang bận. Nếu sau khi tiếp nhận mà không nhận được mã, kiểm tra hộp thư rác và log Backend. Log phân biệt lỗi xác thực SMTP và lỗi gửi, với nội dung đã lược bỏ thông tin nhạy cảm. Mã có hiệu lực 5 phút, gửi lại cách ít nhất 60 giây, tối đa 3 lần gửi trong 15 phút và tối đa 5 lần nhập sai cho mỗi mã. [Báo cáo SMTP-01](docs/testing/smtp-01.md)

### Frontend · `FrontEnd/.env`

```dotenv
GENERATE_SOURCEMAP=false
REACT_APP_API_BASE_URL=http://localhost:9090
```

`REACT_APP_API_BASE_URL` là URL gốc của Backend. Mã Frontend tự thêm `/api` ở các nơi cần dùng. Khởi động lại React sau khi sửa file. Các biến `REACT_APP_*` có thể xuất hiện trong browser bundle, chỉ dùng cho cấu hình công khai.

Giữ file env local, mật khẩu, JWT, dump, log chứa dữ liệu, `node_modules` và `target` ngoài Git. Bản dump `.sql` phải nằm ngoài repo vì Git không bỏ qua mọi file SQL.

## 4. Khởi động MySQL và chọn đường đi

Từ thư mục gốc, khởi động Compose bằng file env ở thư mục `mysql`.

```powershell
Push-Location .\mysql
docker compose config --quiet
if ($LASTEXITCODE -ne 0) { throw 'Cấu hình Compose chưa hợp lệ.' }
docker compose up -d
if ($LASTEXITCODE -ne 0) { throw 'Không khởi động được MySQL.' }
docker compose ps
Pop-Location
```

Chờ service `mysql` báo `healthy`. Có thể chạy lại `docker compose ps` trong `mysql/`. Compose dùng named volume `bluemoon_mysql_data`. Khi máy đã có dữ liệu, xác nhận `bluemoon-mysql` đang gắn đúng volume cũ trước khi tiếp tục. Lệnh `docker compose down -v` xóa dữ liệu trong volume.

### Trường hợp 1 · Clone mới, database trống

1. Hoàn thành mục 3 và chờ MySQL healthy. Image sẽ tạo schema và tài khoản từ file env trong lần khởi tạo volume trống.
2. Giữ hai biến seed ở `false`. Nếu cần tài khoản quản trị để đăng nhập lần đầu, điền đủ các biến `ADMIN_*` và bật bootstrap.
3. [Chạy Backend](#5-chạy-backend-và-tạo-admin) rồi [kiểm tra history](#7-kiểm-tra-database-và-smoke-test). Flyway tự chạy V1, V2, V3 trước khi Hibernate validate. V1 có loại `SQL`. V2 thêm tám mã loại phí. Sau V3 có 24 bảng nghiệp vụ và một bảng lịch sử Flyway.
4. [Chạy Frontend](#6-chạy-frontend) và đăng nhập. Tắt bootstrap cho lần chạy tiếp theo sau khi tạo admin thành công.

Database trống đi thẳng qua Flyway khi Backend khởi động. Các lệnh restore và baseline dưới đây dành cho database đã có dữ liệu.

### Trường hợp 2 · Database cũ cần lên V3

<details>
<summary>Quy trình nâng cấp database legacy trên bản sao có kiểm chứng</summary>

Dừng Backend, tác vụ ghi dữ liệu và thao tác chỉnh sửa trong Workbench. Giữ MySQL chạy. Trong `Backend/.env.local`, đặt `DEMO_SEED_APARTMENTS=false`, `DEMO_SEED_BUSINESS=false`, `ADMIN_BOOTSTRAP_ENABLED=false`. Giữ `spring.jpa.hibernate.ddl-auto=validate` và `spring.flyway.baseline-on-migrate=false` như cấu hình repo.

Kiểm tra các biến override còn sót từ cấu hình cũ, nhất là `SPRING_JPA_HIBERNATE_DDL_AUTO`, `SPRING_FLYWAY_BASELINE_ON_MIGRATE`, `SPRING_FLYWAY_URL` và `SPRING_DATASOURCE_URL`. Khi dùng `start-local.ps1`, để `DB_URL` trong `Backend/.env.local` xác định database cần chạy.

#### Đồng bộ schema với Flyway

**A. Kiểm kê nguồn.** Các lệnh dưới đây dùng PowerShell tại thư mục gốc và container/schema mặc định. Nếu máy dùng tên khác, cập nhật đồng bộ tên container, schema và JDBC URL trong các lệnh. Dùng cùng cửa sổ PowerShell trong các bước A–E để giữ biến. Các lệnh `docker exec` lấy mật khẩu MySQL từ môi trường bên trong container. Nếu root password đã được đổi sau lúc tạo container, dùng mật khẩu hiện hành qua prompt của MySQL client cho các thao tác quản trị.

```powershell
$sourceContainer = 'bluemoon-mysql'
$sourceDb = 'bluemoon_db'

function Invoke-BlueMoonMysql([string]$Container, [string]$Schema, [string]$Sql) {
    if ($Schema -cnotmatch '^[a-z0-9_]+$') { throw 'Tên schema không hợp lệ.' }
    $mysql = 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysql -u root --default-character-set=utf8mb4 --batch --raw --skip-column-names ' + $Schema
    $result = $Sql | docker exec -i $Container sh -c $mysql
    if ($LASTEXITCODE -ne 0) { throw "MySQL lỗi trên $Container / $Schema." }
    $result
}

Invoke-BlueMoonMysql $sourceContainer $sourceDb 'SELECT DATABASE(), VERSION(); SHOW FULL TABLES;'
$historyCountSql = "SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='flyway_schema_history';"
$hasHistory = (Invoke-BlueMoonMysql $sourceContainer $sourceDb $historyCountSql) -eq '1'
$historySql = 'SELECT version, type, checksum, success FROM flyway_schema_history ORDER BY installed_rank;'
if ($hasHistory) { Invoke-BlueMoonMysql $sourceContainer $sourceDb $historySql }
```

Nếu thấy `flyway_schema_history`, chạy câu SELECT history ở mục 7. V1 có thể là `SQL` hoặc `BASELINE`. V2/V3 phải là `SQL`, checksum đúng và `success=1`. Chọn `$sourceVersion` ở bước D theo version cao nhất đã thành công. Nếu history đã hợp lệ đến V3, chuyển sang mục 5. Nếu không có history mà đã có bảng, chỉ tiếp tục khi xác minh được schema đúng V1. History lỗi, version lạ, checksum lệch hoặc DDL khác mẫu là lý do dừng trước khi chạy migration. Lưu thông tin lỗi đã che dữ liệu nhạy cảm để nhóm đối chiếu.

Lưu projection các cột gốc và dấu vân tay từng hàng. Dùng lại projection này sau nâng cấp để so đúng dữ liệu cũ, kể cả khi migration thêm cột.

```powershell
$projectionSql = @'
SET SESSION group_concat_max_len=65535;
SELECT TABLE_NAME, GROUP_CONCAT(
    CONCAT('HEX(CAST(', CHAR(96), COLUMN_NAME, CHAR(96), ' AS BINARY))')
    ORDER BY ORDINAL_POSITION SEPARATOR ',')
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME <> 'flyway_schema_history'
GROUP BY TABLE_NAME ORDER BY TABLE_NAME;
'@
$legacyProjection = @(Invoke-BlueMoonMysql $sourceContainer $sourceDb $projectionSql)

function Get-BlueMoonRows([string]$Container, [string]$Schema, [string[]]$Projection) {
    foreach ($entry in $Projection) {
        $table, $fields = $entry -split ([string][char]9), 2
        if ($table -cnotmatch '^[a-z0-9_]+$' -or !$fields) { throw 'Projection không hợp lệ.' }
        $rowHashes = @(Invoke-BlueMoonMysql $Container $Schema "SELECT SHA2(JSON_ARRAY($fields), 256) AS row_hash FROM $table ORDER BY row_hash;")
        $sha = [Security.Cryptography.SHA256]::Create()
        try {
            $hash = [BitConverter]::ToString($sha.ComputeHash([Text.Encoding]::UTF8.GetBytes(($rowHashes -join [char]10))))
            "$table$([char]9)$($rowHashes.Count)$([char]9)$hash"
        } finally {
            $sha.Dispose()
        }
    }
}
$before = @(Get-BlueMoonRows $sourceContainer $sourceDb $legacyProjection)
$before | ForEach-Object { ($_ -split ([string][char]9), 3)[0..1] -join ' ' }
```

**B. Backup schema và dữ liệu.** Tạo thư mục ngoài repo mà chỉ tài khoản Windows hiện tại và SYSTEM được cấp quyền. Tên dump trong container chứa timestamp của lần sao lưu. Lệnh chỉ xóa file tạm của lần chạy sau khi đã sao chép ra máy.

```powershell
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss-fff'
$backupDir = Join-Path $env:LOCALAPPDATA "BlueMoon\Backups\$stamp"
New-Item -ItemType Directory -Path $backupDir -ErrorAction Stop | Out-Null
$acl = Get-Acl -LiteralPath $backupDir
$acl.SetAccessRuleProtection($true, $false)
$owner = [Security.Principal.WindowsIdentity]::GetCurrent().User
$system = New-Object Security.Principal.SecurityIdentifier('S-1-5-18')
foreach ($sid in @($owner, $system)) {
    $rule = New-Object Security.AccessControl.FileSystemAccessRule($sid, 'FullControl', 'ContainerInherit,ObjectInherit', 'None', 'Allow')
    $acl.AddAccessRule($rule)
}
Set-Acl -LiteralPath $backupDir -AclObject $acl -ErrorAction Stop
$backupAcl = Get-Acl -LiteralPath $backupDir -ErrorAction Stop
$accessRules = @($backupAcl.GetAccessRules($true, $true, [Security.Principal.SecurityIdentifier]))
if (-not $backupAcl.AreAccessRulesProtected -or
    @($accessRules | Where-Object { $_.IdentityReference.Value -notin @($owner.Value, $system.Value) }).Count) {
    throw 'Thư mục backup có quyền truy cập ngoài tài khoản hiện tại và SYSTEM.'
}

$containerDump = "/tmp/bluemoon-pre-v3-$stamp.sql"
$backupFile = Join-Path $backupDir 'bluemoon-pre-v3.sql'
$dump = 'umask 077; MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysqldump -u root --default-character-set=utf8mb4 --single-transaction --routines --events --triggers --hex-blob --no-tablespaces --set-gtid-purged=OFF'
docker exec $sourceContainer sh -c "$dump --result-file=$containerDump $sourceDb"
if ($LASTEXITCODE -ne 0) { throw 'mysqldump thất bại.' }
docker cp "${sourceContainer}:$containerDump" "$backupFile"
if ($LASTEXITCODE -ne 0 -or (Get-Item -LiteralPath $backupFile -ErrorAction Stop).Length -eq 0) { throw 'Bản backup thiếu hoặc rỗng.' }
$backupHash = (Get-FileHash -LiteralPath $backupFile -Algorithm SHA256).Hash
@{
    Source = $sourceDb
    DumpSHA256 = $backupHash
    Projection = $legacyProjection
    Rows = $before
} | ConvertTo-Json -Depth 3 | Set-Content -LiteralPath (Join-Path $backupDir 'verification.json') -Encoding UTF8
docker exec $sourceContainer rm "$containerDump"
if ($LASTEXITCODE -ne 0) { throw 'Chưa dọn được file dump tạm trong container.' }
```

**C. Restore vào MySQL độc lập.** Tạo file env đối chứng, mở file và đặt `MYSQL_DATABASE=bluemoon_v1_verify`, `MYSQL_USER=bluemoon_verify_app`. Điền hai mật khẩu riêng cho `MYSQL_ROOT_PASSWORD` và `MYSQL_PASSWORD`. Lệnh Docker bên dưới dùng cổng host 3318. Nếu đã có container cùng tên hoặc cổng đã bận, dùng tên/cổng thử khác và cập nhật các bước tiếp theo.

```powershell
$verifyEnv = Join-Path $backupDir 'mysql-verify.env'
if (-not (Test-Path -LiteralPath $verifyEnv)) { Copy-Item .\mysql\.env.example $verifyEnv }
notepad.exe "$verifyEnv"
```

Lưu file env trước khi khởi động container.

```powershell
$verifyContainer = 'bluemoon-mysql-verify'
docker run -d --name $verifyContainer --tmpfs /var/lib/mysql:rw -p 127.0.0.1:3318:3306 --env-file "$verifyEnv" mysql:8.4
if ($LASTEXITCODE -ne 0) { throw 'Không tạo được MySQL đối chứng.' }
```

Chờ server sẵn sàng. Chạy lệnh ping dưới đây cho tới khi thấy `mysqld is alive`. Kiểm tra bằng TCP để chờ hết giai đoạn khởi tạo nội bộ của image.

```powershell
docker exec $verifyContainer sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysqladmin -h 127.0.0.1 -u root ping'
```

Tạo schema restore trên **container đối chứng**. Dùng `docker cp` để giữ nguyên byte của file dump khi dùng PowerShell.

```powershell
$restoreDb = 'bluemoon_restore'
Invoke-BlueMoonMysql $verifyContainer 'bluemoon_v1_verify' 'CREATE DATABASE bluemoon_restore CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;'
docker cp "$backupFile" "${verifyContainer}:/tmp/bluemoon-restore.sql"
if ($LASTEXITCODE -ne 0) { throw 'Không chép được dump vào container đối chứng.' }
docker exec $verifyContainer sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysql -u root --default-character-set=utf8mb4 bluemoon_restore < /tmp/bluemoon-restore.sql'
if ($LASTEXITCODE -ne 0) { throw 'Restore thất bại. Dừng nâng cấp.' }
$restored = @(Get-BlueMoonRows $verifyContainer $restoreDb $legacyProjection)
if (($before -join [char]10) -cne ($restored -join [char]10)) { throw 'Dữ liệu restore khác nguồn. Dừng nâng cấp.' }
$restoreHistory = (Invoke-BlueMoonMysql $verifyContainer $restoreDb $historyCountSql) -eq '1'
if ($hasHistory -ne $restoreHistory) { throw 'Bản restore thiếu hoặc thừa bảng history.' }
if ($hasHistory -and
    ((Invoke-BlueMoonMysql $sourceContainer $sourceDb $historySql) -join [char]10) -cne
    ((Invoke-BlueMoonMysql $verifyContainer $restoreDb $historySql) -join [char]10)) {
    throw 'Flyway history trong bản restore khác nguồn.'
}
```

**D. Đối chiếu DDL và baseline khi cần.** Dùng Flyway Maven Plugin để dựng schema đối chứng tới đúng version của nguồn. Đặt `$sourceVersion=1` nếu nguồn chưa có history và dự kiến là V1, hoặc history dừng ở V1. Đặt `$sourceVersion=2` nếu history hợp lệ đến V2. Schema `bluemoon_v1_verify` dùng cho đối chứng ở cả hai trường hợp và phải đang trống trước khi chạy lệnh.

```powershell
$sourceVersion = 1
if (!$hasHistory -and $sourceVersion -ne 1) { throw 'DB chưa có history phải được đối chiếu với V1.' }
$verifyCredential = Get-Credential -UserName 'bluemoon_verify_app' -Message 'Tài khoản MySQL đối chứng trên cổng 3318'
if (!$verifyCredential) { throw 'Chưa nhập tài khoản đối chứng.' }
Push-Location .\Backend
try {
    $env:FLYWAY_USER = $verifyCredential.UserName
    $env:FLYWAY_PASSWORD = $verifyCredential.GetNetworkCredential().Password
    $env:FLYWAY_URL = 'jdbc:mysql://127.0.0.1:3318/bluemoon_v1_verify'
    .\mvnw.cmd -B flyway:migrate "-Dflyway.target=$sourceVersion" '-Dflyway.locations=filesystem:src/main/resources/db/migration'
    if ($LASTEXITCODE -ne 0) { throw 'Không dựng được schema đối chứng.' }
} finally {
    Remove-Item Env:FLYWAY_USER, Env:FLYWAY_PASSWORD, Env:FLYWAY_URL -ErrorAction SilentlyContinue
    Pop-Location
}

function Get-BlueMoonDdl([string]$Container, [string]$Schema) {
    if ($Schema -cnotmatch '^[a-z0-9_]+$') { throw 'Tên schema không hợp lệ.' }
    $flags = 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD exec mysqldump -u root --default-character-set=utf8mb4 --no-data --routines --events --triggers --no-tablespaces --skip-lock-tables --skip-comments --skip-add-drop-table --set-gtid-purged=OFF'
    $ddl = docker exec $Container sh -c "$flags --ignore-table=$Schema.flyway_schema_history $Schema"
    if ($LASTEXITCODE -ne 0 -or !$ddl) { throw 'Không đọc được DDL.' }
    ($ddl -replace ' AUTO_INCREMENT=\d+(?= DEFAULT CHARSET)', '') -join [char]10
}

$defaultsSql = "SELECT CONCAT(DEFAULT_CHARACTER_SET_NAME, '/', DEFAULT_COLLATION_NAME) FROM information_schema.SCHEMATA WHERE SCHEMA_NAME=DATABASE();"
foreach ($match in @(
    (Invoke-BlueMoonMysql $sourceContainer $sourceDb $defaultsSql),
    (Invoke-BlueMoonMysql $verifyContainer $restoreDb $defaultsSql),
    (Invoke-BlueMoonMysql $verifyContainer 'bluemoon_v1_verify' $defaultsSql)
)) {
    if ($match -cne 'utf8mb4/utf8mb4_0900_ai_ci') { throw 'Charset/collation khác mẫu.' }
}
$sourceDdl = Get-BlueMoonDdl $sourceContainer $sourceDb
if (($sourceDdl -cne (Get-BlueMoonDdl $verifyContainer $restoreDb)) -or
    ($sourceDdl -cne (Get-BlueMoonDdl $verifyContainer 'bluemoon_v1_verify'))) {
    throw 'DDL, kiểu, khóa hoặc index không khớp bản restore và schema đối chứng.'
}
if ($backupHash -cne (Get-FileHash -LiteralPath $backupFile -Algorithm SHA256).Hash) {
    throw 'Backup đã thay đổi trong lúc xác minh.'
}
if (($before -join [char]10) -cne ((Get-BlueMoonRows $sourceContainer $sourceDb $legacyProjection) -join [char]10)) {
    throw 'Database nguồn thay đổi sau backup. Dừng và sao lưu lại.'
}
```

**Chỉ với database có bảng, chưa có history và đã khớp V1**, ghi baseline V1 trên **database local cần nâng cấp**. Dùng credential ứng dụng của chính DB đó. Nếu đã có history V1 hoặc V2 hợp lệ thì bỏ qua khối lệnh baseline.

```powershell
if ($hasHistory -or $sourceVersion -ne 1) { throw 'Chỉ baseline V1 khi DB nguồn chưa có history.' }
$localCredential = Get-Credential -UserName 'bluemoon_app' -Message 'Tài khoản ứng dụng của DB local cần nâng cấp'
if (!$localCredential) { throw 'Chưa nhập tài khoản ứng dụng.' }
Push-Location .\Backend
try {
    $env:FLYWAY_USER = $localCredential.UserName
    $env:FLYWAY_PASSWORD = $localCredential.GetNetworkCredential().Password
    $env:FLYWAY_URL = 'jdbc:mysql://127.0.0.1:3307/bluemoon_db'
    .\mvnw.cmd -B flyway:baseline '-Dflyway.baselineVersion=1' '-Dflyway.baselineDescription=Verified BlueMoon schema'
    if ($LASTEXITCODE -ne 0) { throw 'Ghi baseline V1 thất bại.' }
} finally {
    Remove-Item Env:FLYWAY_USER, Env:FLYWAY_PASSWORD, Env:FLYWAY_URL -ErrorAction SilentlyContinue
    Pop-Location
}
```

**E. Áp migration và kiểm tra.** Mở PowerShell thứ hai tại thư mục gốc và chạy `.\Backend\start-local.ps1` với cấu hình DB local, hai seed và bootstrap admin đã tắt. Chờ Flyway áp các version còn thiếu, Hibernate validate và Spring Boot báo ứng dụng đã khởi động. Quay lại cửa sổ xác minh ban đầu để so sánh dữ liệu.

```powershell
$after = @(Get-BlueMoonRows $sourceContainer $sourceDb $legacyProjection)
if (($before -join [char]10) -cne ($after -join [char]10)) { throw 'Các cột dữ liệu cũ khác bản trước nâng cấp.' }
```

Kiểm tra history theo mục 7 rồi đăng nhập bằng admin hiện có. V3 giữ dữ liệu lịch sử. `Bill.status=PAID` legacy thiếu payment vẫn cần đối soát, không tự tạo giao dịch hoặc suy diễn danh tính người nộp. Khi migration hoặc kiểm tra dữ liệu lỗi, dừng Backend, giữ log và backup. Tránh sửa checksum, xóa history, chạy `repair` hoặc nâng `ddl-auto` để vượt lỗi.

#### Khôi phục khi nâng cấp gặp lỗi

Khôi phục **vào MySQL riêng trước** theo bước C, trong một schema trống. Bản dump chứa cả dữ liệu và history tại lúc sao lưu. Đối chiếu DDL, collation và dấu vân tay với bản sao lưu đã xác minh. Nếu mở PowerShell mới, nạp `verification.json` để lấy lại `Projection`, `Rows` và `DumpSHA256`, rồi khai báo lại các hàm ở bước A. Giữ nguyên database và volume nguồn trong khi xác minh.

Nếu cần chạy ứng dụng trên bản khôi phục, cấp quyền cho tài khoản ứng dụng của container thử trên schema restore bằng root của **container thử**. Chạy source tương ứng với version schema đã khôi phục và dùng `DB_URL=jdbc:mysql://127.0.0.1:3318/bluemoon_restore`, `DB_USERNAME=bluemoon_verify_app`, credential thử, JWT key local và hai seed tắt. Dùng Wrapper như mục 8 để tránh nạp lại URL DB chính. Nếu cần thay thế DB đang dùng, thống nhất phạm vi phục hồi với người giữ dữ liệu sau khi kiểm tra bản khôi phục.

```powershell
Invoke-BlueMoonMysql $verifyContainer $restoreDb "GRANT ALL PRIVILEGES ON bluemoon_restore.* TO 'bluemoon_verify_app'@'%';"
```

Nếu bản backup được lưu dưới dạng `.sql.dpapi` với Windows DPAPI `CurrentUser`, dùng **cùng tài khoản Windows đã mã hóa** để giải mã. Ví dụ đặt `$backupDir` là thư mục chứa file backup của lần nâng cấp. Đặt đúng tên file mã hóa và dùng tên file đích mới trong thư mục bảo vệ, rồi tái sử dụng biến `$backupFile` ở bước C. Nếu có SHA-256 của dump trước khi mã hóa, xác minh bằng `Get-FileHash` trước khi restore.

```powershell
Add-Type -AssemblyName System.Security
$encryptedBackup = Join-Path $backupDir 'bluemoon_db-pre-v3.sql.dpapi'
$backupFile = Join-Path $backupDir 'bluemoon-decrypted-for-restore.sql'
$bytes = [Security.Cryptography.ProtectedData]::Unprotect(
    [IO.File]::ReadAllBytes($encryptedBackup), $null,
    [Security.Cryptography.DataProtectionScope]::CurrentUser)
try {
    $stream = [IO.File]::Open($backupFile, [IO.FileMode]::CreateNew)
    try { $stream.Write($bytes, 0, $bytes.Length) } finally { $stream.Dispose() }
} finally {
    [Array]::Clear($bytes, 0, $bytes.Length)
}
```

Dọn file giải mã tạm sau khi xác minh restore. Khi xong các bước đối chứng, dừng và dọn đúng container thử `bluemoon-mysql-verify`. Cả hai schema trên container đó dùng `tmpfs`, dữ liệu thử mất khi container dừng.

</details>

## 5. Chạy Backend và tạo admin

Từ thư mục gốc:

```powershell
.\Backend\start-local.ps1
```

[Launcher](Backend/start-local.ps1) nạp `Backend/.env.local` vào process và gọi `.\mvnw.cmd spring-boot:run` trong `Backend/`. Chờ log Flyway thành công, Hibernate khởi tạo và Spring Boot báo `Started DemoApplication`. Flyway 10.20.1 có thể cảnh báo tương thích MySQL 8.4. Kết quả chạy và history mới xác nhận migration thành công. Nếu Windows chặn script, kiểm tra nội dung và `Get-ExecutionPolicy -List`. Nếu chính sách máy cho phép, dùng `Set-ExecutionPolicy -Scope Process RemoteSigned` trong terminal này rồi chạy lại.

Khi bật bootstrap trên database mới, log `Initial admin account created.` xác nhận admin đã được tạo. Đăng nhập bằng `ADMIN_USERNAME` và `ADMIN_PASSWORD` đã khai báo. Sau khi kiểm tra đăng nhập, sửa `ADMIN_BOOTSTRAP_ENABLED=false` cho lần khởi động tiếp theo. Bootstrap bỏ qua username đã tồn tại. Đổi `ADMIN_PASSWORD` trong file env không đổi mật khẩu tài khoản đã lưu. Dừng Backend bằng Ctrl+C trong terminal đang chạy nó.

## 6. Chạy Frontend

Mở một PowerShell riêng tại thư mục gốc:

```powershell
Set-Location .\FrontEnd
npm.cmd ci
if ($LASTEXITCODE -ne 0) { throw 'Cài dependency Frontend thất bại.' }
git diff -- package-lock.json
$env:HOST = 'localhost'
$env:PORT = '3000'
npm.cmd start
```

Mở **http://localhost:3000**, vào `/auth/sign-in` và đăng nhập. `npm.cmd` gọi đúng launcher Windows kể cả khi policy chặn `npm.ps1`. Giữ `npm ci` để dùng lockfile. Script `preinstall` gọi `npm-force-resolutions` và có thể đổi `react-error-overlay` trong lockfile từ 6.1.0 thành 6.0.9 khi cài. Kiểm tra diff sau khi cài và giữ lockfile đã commit nếu diff chỉ đến từ lần cài. Nếu lockfile đã có chỉnh sửa trước đó, giữ phần công việc của mình và rà diff trước khi khôi phục. [Bằng chứng đã kiểm tra](docs/project/baseline-readiness-checklist.md)

## 7. Kiểm tra database và smoke test

Trong MySQL Workbench, chọn Standard TCP/IP, hostname `127.0.0.1`, port `3307`, username `bluemoon_app`, mật khẩu MySQL ứng dụng và default schema `bluemoon_db`. Cũng có thể mở MySQL client bằng lệnh sau rồi nhập mật khẩu khi được hỏi.

```powershell
docker exec -it bluemoon-mysql mysql -u bluemoon_app -p bluemoon_db
```

```sql
SELECT DATABASE(), VERSION();
SHOW TABLES;
SELECT version, type, checksum, success FROM flyway_schema_history ORDER BY installed_rank;
SELECT COUNT(*) AS total_tables FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE';
```

| Version | History hợp lệ ở mốc V3 | Checksum |
|---|---|---|
| 1 | `SQL` nếu chạy trên schema trống. `BASELINE` nếu chuyển DB cũ đã xác minh. | `33931021` nếu SQL, `NULL` nếu BASELINE |
| 2 | `SQL` | `2054242632` |
| 3 | `SQL` | `-459997647` |

Cả ba dòng có `success=1`. Tổng cộng có 25 bảng, gồm 24 bảng nghiệp vụ và `flyway_schema_history`.

Khi cả hai ứng dụng chạy, thử đăng nhập admin và mở các danh sách user, căn hộ, cư dân và hóa đơn. Chạy smoke runner từ thư mục gốc:

```powershell
powershell -NoProfile -File .\scripts\smoke-test.ps1
$LASTEXITCODE
```

Runner dùng credential admin local trong bộ nhớ. Nếu admin đang dùng mật khẩu khác file env, chạy `& .\scripts\smoke-test.ps1 -AdminCredential (Get-Credential)`. Exit `0` là các HTTP check đã chạy đều qua, `1` là có lỗi, `2` là có mục bị chặn và không có lỗi. [Kế hoạch smoke test](docs/testing/smoke-test-plan.md) · [Kết quả QA V3](docs/testing/final-qa-retest.md)

### Sử dụng các chức năng chính

| Vai trò | Thao tác |
|---|---|
| Admin · Cấp tài khoản | Mở **Resident Management** tại `/admin/resident` để tạo tài khoản cư dân. Luồng tạo thủ công cũng tạo hồ sơ cư dân. Với tài khoản mới, dùng chính hồ sơ đó trong `/admin/households` để gắn thành viên vào hộ có hiệu lực trước khi thử cổng tra cứu. |
| Admin · Cư trú | Tạo căn và phòng ở `/admin/apartment`. Tạo hộ ở `/admin/households`, sau đó thêm thành viên và quản lý hồ sơ ở `/admin/residents`. Dùng hồ sơ cư trú để theo dõi chuyển hộ, tạm trú và tạm vắng. |
| Admin · Xe và tiện ích | Đăng ký xe ở `/admin/vehicles`, quản lý vị trí và hợp đồng ở `/admin/parking`. Tab phí xe tính theo đăng ký có hiệu lực tại ngày chốt, kể cả xe chưa có hợp đồng. Nhập và phát hành tiền điện, nước, Internet ở `/admin/utilities`. |
| Admin · Đợt thu và khoản riêng | Tạo và mở đợt thu tại `/admin/fee-campaigns`, xem đối tượng dự kiến rồi phát hành. Với khoản riêng, vào `/admin/bill` → **Khoản thu (Bill)** → **Tạo khoản thu riêng**. Chọn căn có hộ hiệu lực, nhập mô tả, loại phí cố định hoặc dịch vụ, số VND nguyên dương và hạn nộp sau ngày hiện tại. |
| Admin · Hóa đơn và thu tiền | Trong `/admin/bill`, gom khoản bắt buộc chưa có hóa đơn theo hộ rồi phát hành. Tab **Thanh toán** nhận tiền mặt hoặc chuyển khoản đã đối soát. Chọn người nộp, nhập ngày nộp theo giờ Việt Nam và ghi nhận. Với đóng góp tự nguyện, tạo đợt, thêm hộ rồi ghi từng khoản trực tiếp qua ledger. |
| Admin · Báo cáo | Mở `/admin/fee-statistics` và lọc theo kỳ nghĩa vụ, ngày hoặc tháng thu. Số thực thu dựa trên thanh toán xác thực. Đóng góp tự nguyện được ghi nhận vào thực thu và nằm ngoài công nợ bắt buộc. |
| Cư dân | Đăng nhập bằng tài khoản đã cấp. Xem thông báo, khoản thu, hóa đơn và lịch sử ở `/user/billing` hoặc `/user/payment`. Gửi và theo dõi yêu cầu hoặc phản ánh ở `/user/requests`. |

## 8. Database demo và chạy test riêng

### Database thử nghiệm độc lập

Dùng MySQL riêng khi thử seed, chạy test có ghi hoặc chuyển nhánh có Flyway history khác. Tạo file `mysql-sandbox.env` ngoài repo từ `mysql/.env.example`, ví dụ trong thư mục `%LOCALAPPDATA%\BlueMoon`. Đặt `MYSQL_DATABASE=bluemoon_sandbox`, `MYSQL_USER=bluemoon_sandbox_app` và mật khẩu riêng cho `MYSQL_ROOT_PASSWORD`, `MYSQL_PASSWORD`.

```powershell
$sandboxEnv = Join-Path $env:LOCALAPPDATA 'BlueMoon\mysql-sandbox.env'
docker run -d --name bluemoon-mysql-sandbox --tmpfs /var/lib/mysql:rw -p 127.0.0.1:3317:3306 --env-file "$sandboxEnv" mysql:8.4
if ($LASTEXITCODE -ne 0) { throw 'Không tạo được MySQL sandbox.' }
docker exec bluemoon-mysql-sandbox sh -c 'MYSQL_PWD=$MYSQL_ROOT_PASSWORD mysqladmin -h 127.0.0.1 -u root ping'
```

Chạy lại lệnh ping cho tới khi thấy `mysqld is alive`. Trong một PowerShell mới tại thư mục gốc, chạy lại định nghĩa hàm `New-BlueMoonJwtSecret` ở mục 3. Nạp các biến sau và chạy Maven trực tiếp. `start-local.ps1` nạp lại `Backend/.env.local`, nên hãy dùng Wrapper trực tiếp để giữ JDBC URL sandbox.

```powershell
$sandboxCredential = Get-Credential -UserName 'bluemoon_sandbox_app' -Message 'Tài khoản MySQL sandbox'
if (!$sandboxCredential) { throw 'Chưa nhập tài khoản sandbox.' }
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3317/bluemoon_sandbox'
$env:DB_USERNAME = $sandboxCredential.UserName
$env:DB_PASSWORD = $sandboxCredential.GetNetworkCredential().Password
$env:JWT_SECRET = New-BlueMoonJwtSecret
$env:SERVER_PORT = '9091'
$env:ADMIN_BOOTSTRAP_ENABLED = 'false'
$env:DEMO_SEED_APARTMENTS = 'true'
$env:DEMO_SEED_BUSINESS = 'true'
Set-Location .\Backend
.\mvnw.cmd spring-boot:run
```

`DEMO_SEED_APARTMENTS` tạo 50 căn nếu bảng căn hộ trống. [BusinessDemoSeed](Backend/src/main/java/com/example/demo/config/BusinessDemoSeed.java) chạy sau migration, thêm căn hộ mẫu 80 m², hộ, đợt thu, invoice, đóng góp, chỗ đỗ và yêu cầu cư dân. Với cả hai seed trên DB trống, có 51 căn hộ. Chạy lại cùng DB giữ nguyên bộ mẫu. Nếu muốn đăng nhập trên demo, bật bootstrap trong phiên sandbox và cấp đủ các biến `ADMIN_*` riêng theo mục 3. Khi trỏ Frontend vào demo, cập nhật URL API thành `http://localhost:9091` rồi restart React.

Dừng Backend demo trước khi chạy Maven tests. Trong cùng phiên sandbox, tắt hai seed và bootstrap rồi chạy:

```powershell
$env:DEMO_SEED_APARTMENTS = 'false'
$env:DEMO_SEED_BUSINESS = 'false'
$env:ADMIN_BOOTSTRAP_ENABLED = 'false'
.\mvnw.cmd -B verify
```

`verify` chạy Maven suite, gồm Spring context, API và kiểm thử tích hợp MySQL. Trong `FrontEnd/`, chạy `npm.cmd ci` rồi `npm.cmd run build` để tạo `build/`. Dùng [smoke runner](scripts/smoke-test.ps1) với URL API sandbox để kiểm tra HTTP hoặc mở Chrome với bản Frontend trỏ tới sandbox rồi thực hiện các ca trong báo cáo retest. Bộ chạy Chrome và HTTP/SQL đầy đủ của Final QA thực thi trong workspace kiểm thử riêng. Kết quả từng ca và ảnh minh chứng được lưu cùng tài liệu nghiệm thu. Đóng terminal sandbox sau khi làm xong để bỏ credential khỏi môi trường process. Dữ liệu sandbox dùng `tmpfs` và mất khi container dừng. [Kết quả Chrome và HTTP/SQL](docs/evidence/final-qa-round3/results.json)

### Kết quả FINAL QA

| Kiểm thử | Kết quả nghiệm thu vòng 3 |
|---|---|
| Maven trên MySQL Community 8.4.13 riêng | **154/154 PASS**, 0 lỗi, 0 bỏ qua. |
| Chrome trên production bundle | **36/36 PASS**. |
| HTTP/SQL với Backend đóng gói | **17/17 nhóm PASS**, gồm 146 request và 33 đối soát SQL. |
| Khởi động và build | Flyway V1–V3, Hibernate validate, seed, Admin bootstrap, restart và Frontend production build đều **PASS**. |

[Báo cáo kiểm thử lại](docs/testing/final-qa-retest.md) · [Ma trận truy vết](docs/testing/requirements-traceability.md) · [Danh sách lỗi](docs/testing/final-defect-list.md)

## 9. Làm việc theo nhánh và sở hữu schema

| Thành viên | Module |
|---|---|
| Khôi | AUTH-01–05. Xác thực, tài khoản, OTP, phân quyền và kiểm thử bảo mật. |
| Hoàng Anh | RES-01–05. Căn hộ, phòng, hộ, cư dân, biến động và yêu cầu của cư dân. |
| Hiếu | FEE-01–06. Khoản thu, hóa đơn, thanh toán, thống kê và thông báo. |
| Leader | VEH-01–03, UTL-01. Xe, chỗ đỗ, tiện ích, Flyway, cấu hình và tích hợp chung. |

[Phân công AUTH](docs/assignments/13-phan-cong-khoi-auth.md) · [Phân công RES](docs/assignments/hoang-anh-resident.md) · [Phân công FEE](docs/assignments/hieu-fee-payment.md) · [Hợp đồng tích hợp](docs/assignments/team-integration-contract.md)

Lưu thay đổi đang làm trước khi đồng bộ. Khi V3 đã vào `main`, cập nhật nhánh nhiệm vụ bằng `git fetch origin` và `git merge origin/main` theo quy trình nhóm. Chỉ stage file thuộc nhiệm vụ, kiểm thử lại nếu có xung đột hoặc thay đổi migration, rồi mở PR để review. Quản lý schema bằng migration Flyway. Giữ nguyên migration đã chia sẻ và trao đổi với Leader khi cần cấp version mới.

Dữ liệu nghiệp vụ mới dùng `households`, `memberships`, `bills.amount_due`, `bills.billing_invoice_id` và `payments`. Xem hợp đồng dữ liệu khi triển khai thu tiền, thống kê hoặc quyền theo hộ. Các máy chia sẻ cấu trúc và fixture, mỗi người dùng dữ liệu local riêng.

## 10. Lỗi thường gặp

| Triệu chứng | Kiểm tra |
|---|---|
| Docker daemon chưa chạy hoặc MySQL chưa healthy | Mở Docker Desktop, chờ Linux engine rồi chạy `docker compose ps` trong `mysql/`. |
| Cổng 3000, 9090 hoặc 3307 đang bận | Xác định tiến trình đang giữ cổng. Nếu đổi cổng MySQL, đồng bộ JDBC URL, Workbench và lệnh Flyway. Giữ Frontend ở `http://localhost:3000` theo CORS local. |
| MySQL access denied | Kiểm tra tài khoản ứng dụng, `DB_URL` và mật khẩu hiện hành trong volume. Các biến `MYSQL_*` chỉ khởi tạo credential khi volume trống. |
| JWT key không hợp lệ | Kiểm tra `JWT_SECRET` là Base64 của ít nhất 32 byte ngẫu nhiên. Đăng nhập lại sau khi đổi key. |
| Admin chưa được tạo hoặc đăng nhập thất bại | Kiểm tra bootstrap, đủ năm biến tài khoản, mật khẩu ít nhất 12 ký tự, email chưa dùng và log username đã tồn tại. |
| Flyway báo schema có bảng nhưng thiếu history | Dừng Backend và làm đường nâng cấp ở mục 4. |
| Flyway báo checksum lệch, thiếu migration hoặc Hibernate validate lỗi | Kiểm tra đúng branch, DB đích và history. Giữ log đã che bí mật và không sửa migration để vượt lỗi. |
| Frontend gọi API sai hoặc gặp CORS | Kiểm tra `FrontEnd/.env`, bỏ hậu tố `/api` khỏi URL cấu hình, restart React và mở `http://localhost:3000`. |
| `npm ci` báo lỗi | Kiểm tra Node/npm, kết nối npm registry và lockfile của nhánh. Gửi log đã che dữ liệu nhạy cảm nếu lỗi lặp lại. |

## 11. Tài liệu và bàn giao

- [Release notes v1.0.0 và phạm vi MVP](docs/project/release-v1.0.0.md)
- [ERD V1](docs/design/erd-as-is.md) và [ERD V3](docs/design/erd-to-be.md)
- [Data Dictionary](docs/design/database-physical-inventory.md) và [hợp đồng dữ liệu, chủ sở hữu](docs/design/database-contract.md)
- [DATABASE-01 và kiểm thử baseline](docs/testing/database-01.md), [báo cáo V2](docs/testing/database-02.md) và [Final Audit V3](docs/design/database-final-audit.md)
- [Smoke test](docs/testing/smoke-test-plan.md) và [checklist bảo mật](docs/security/pre-baseline-security-checklist.md)

Onboarding hoàn tất khi MySQL healthy, Flyway history đúng V1–V3, Backend và Frontend chạy, admin đăng nhập được và Git không chứa file secret. Báo lỗi theo GitHub Issue với log đã che mật khẩu, token và dữ liệu cá nhân.

**Giới hạn khi bàn giao v1.0.0.** SMTP thật chưa nghiệm thu nên đăng ký, khôi phục tự phục vụ và email thông báo ở trạng thái **BLOCKED**. QR và callback của nhà cung cấp thực cũng **BLOCKED** ở mốc này. Admin ghi nhận thu trực tiếp sau đối soát và cư dân nhận thông báo trong ứng dụng. Schema V3 cho tối đa một khoản riêng mỗi loại, mỗi hộ, mỗi tháng lập. Hóa đơn và khoản đã phát hành giữ snapshot. Kết luận là **GO** cho bàn giao MVP quản trị, thu trực tiếp và tra cứu bằng tài khoản đã cấp, **NO-GO** cho nghiệm thu đầy đủ đề bài. [Phạm vi và giới hạn](docs/project/release-v1.0.0.md)

### VietQR và ghi nhận chuyển khoản

Khai báo các biến sau trong môi trường của Backend hoặc trong `Backend/.env.local` khi dùng `Backend/start-local.ps1`. Sau khi lưu, khởi động lại Backend. Mẫu mặc định tắt QR và để trống tài khoản. [Mẫu cấu hình](Backend/.env.example)

| Biến | Giá trị |
| --- | --- |
| `PAYMENT_QR_ENABLED` | `true` để bật tạo QR |
| `PAYMENT_BANK_BIN` | BIN VietQR gồm 6 chữ số của ngân hàng nhận |
| `PAYMENT_BANK_NAME` | Tên ngân hàng hiển thị cho cư dân |
| `PAYMENT_BANK_ACCOUNT` | Số tài khoản nhận, giữ cả các số 0 ở đầu |
| `PAYMENT_BANK_ACCOUNT_NAME` | Tên chủ tài khoản để cư dân đối chiếu trong ứng dụng ngân hàng |

Trong **Hóa đơn** ở `/user/billing` hoặc `/user/payment`, cư dân mở **Thanh toán QR** cho hóa đơn đã phát hành còn phải thu. API `GET /api/user/billing/invoices/{id}/qr` dùng số tiền hóa đơn trên máy chủ, kèm nội dung chuyển khoản `BMHD<id>` và ảnh PNG tạo nội bộ. API trả 503 nếu QR đang tắt hoặc tài khoản nhận chưa được cấu hình đúng.

Trong `/admin/bill` → **Thanh toán**, dán nội dung sao kê có mã `BMHD…` vào ô tra cứu. Đối chiếu hóa đơn và số tiền, chọn người nộp, nhập ngày nhận thực tế tại Việt Nam và mã giao dịch ngân hàng nếu có. Kiểm tra thông tin trong hộp thoại rồi chọn **Xác nhận ghi nhận**. Hóa đơn và các khoản thu cập nhật sau khi Admin ghi sổ chuyển khoản. [Kiểm thử QR-01](docs/testing/qr-01.md) · [Kiểm thử QR-02](docs/testing/qr-02.md)

## 12. Template attribution và license

- BlueMoon kế thừa template đồ án của môn Công nghệ phần mềm. Chưa xác định commit gốc và license áp dụng cho toàn bộ project template.
- Frontend giữ attribution Horizon UI Chakra và MIT license trong `FrontEnd/LICENSE`. [License trong repo](FrontEnd/LICENSE) · [Horizon UI upstream](https://github.com/horizon-ui/horizon-ui-chakra/blob/main/LICENSE)
- Template HTML bên Backend còn nhận diện Mazer và credit Saugi. Upstream Mazer công bố MIT license. Cần xác minh phiên bản vendored và notice tương ứng trước khi phân phối source. Giữ các license/notice kèm vendor assets và Maven Wrapper. [Mazer upstream license](https://github.com/zuramai/mazer/blob/main/LICENSE)

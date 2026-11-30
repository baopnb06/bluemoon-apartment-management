# BlueMoon — Apartment Management System

BlueMoon là dự án nhóm môn Công nghệ phần mềm dùng để quản lý căn hộ, hộ gia đình, cư dân, khoản thu, thanh toán, phương tiện, tiện ích và thông báo. Nhóm dùng chung schema V3, mỗi thành viên có database local riêng.

## 1. Công cụ và cổng local

Hướng dẫn dùng Windows PowerShell 5.1 trở lên. Cài Git, JDK 17, Node.js và Docker Desktop chạy Linux containers. IntelliJ IDEA và MySQL Workbench là tùy chọn. Lần chạy đầu cần kết nối tới Maven Central và npm registry để tải dependency.

| Thành phần | Phiên bản hoặc cấu hình |
|---|---|
| Java | JDK 17. Đặt `JAVA_HOME` trỏ tới thư mục JDK, trước thư mục `bin`. |
| Backend | Spring Boot 3.4.3, Maven Wrapper 3.3.2 tự tải Maven 3.9.9, Flyway 10.20.1. |
| Frontend | Node.js 22.17.0 và npm 10.9.2 là cặp đã kiểm chứng. Lockfile v3 khóa React 18.3.1 và React Scripts 5.0.1. |
| Database | Docker Compose v2 dùng image `mysql:8.4`. Các ca migration V3 đã chạy trên MySQL 8.4.13. |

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

Đăng nhập GitHub bằng tài khoản đã được cấp quyền vào repository riêng của nhóm.

```powershell
git clone https://github.com/baopnb06/bluemoon-apartment-management.git
Set-Location bluemoon-apartment-management
git fetch origin
git switch main
git pull --ff-only origin main
Test-Path .\Backend\src\main\resources\db\migration\V3__schema_freeze.sql
```

Kết quả `True` cho biết nhánh hiện tại có V3. Nếu V3 chưa có trên `main` và nhóm đang onboarding từ nhánh schema, dùng `git switch --track origin/chore/db-business-schema` khi chưa có nhánh local hoặc `git switch chore/db-business-schema` nếu đã có. Nếu đã clone, dùng thư mục hiện có và lưu công việc đang làm trước khi chuyển nhánh. Trên nhánh nhiệm vụ đã được giao, dùng `git switch ten-nhanh` nếu đã có nhánh local hoặc `git switch --track origin/ten-nhanh` nếu mới có nhánh remote. Thay `ten-nhanh` bằng tên thật trên GitHub Issue.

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
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | Mẫu dùng `smtp.gmail.com`, `587` và để trống credential. Cấu hình SMTP khi thử email hoặc OTP. Bootstrap admin chạy được khi SMTP chưa cấu hình. |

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

Runner dùng credential admin local trong bộ nhớ. Nếu admin đang dùng mật khẩu khác file env, chạy `& .\scripts\smoke-test.ps1 -AdminCredential (Get-Credential)`. Exit `0` là các HTTP check đã chạy đều qua, `1` là có lỗi, `2` là có mục bị chặn và không có lỗi. Xem [kế hoạch smoke test](docs/testing/smoke-test-plan.md) và [known issues](docs/testing/known-issues.md). Luồng thu tiền V3, QR thật và một số quy tắc Service đang thuộc các module triển khai tiếp.

## 8. Database demo và chạy test riêng

### Đồng bộ nhánh và database thử nghiệm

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
.\mvnw.cmd -B package
```

`package` chạy cả Spring context và các test database. Có thể chạy `.\mvnw.cmd -B compile` khi chỉ cần biên dịch. Trong `FrontEnd/`, dùng `npm.cmd run build` để tạo `build/`. Đóng terminal sandbox sau khi làm xong để bỏ credential khỏi môi trường process. Dữ liệu sandbox dùng `tmpfs` và mất khi container dừng.

## 9. Làm việc theo nhánh và sở hữu schema

| Thành viên | Module |
|---|---|
| Khôi | Authentication, tài khoản, phân quyền |
| Hoàng Anh | Căn hộ, hộ, cư dân, biến động, yêu cầu |
| Hiếu | Khoản thu, invoice, payment, thống kê, thông báo |
| Leader | Xe, chỗ đỗ, tiện ích, tích hợp |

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

- [ERD V1](docs/design/erd-as-is.md) và [ERD V3](docs/design/erd-to-be.md)
- [Data Dictionary](docs/design/database-physical-inventory.md) và [hợp đồng dữ liệu, chủ sở hữu](docs/design/database-contract.md)
- [DATABASE-01 và kiểm thử baseline](docs/testing/database-01.md), [báo cáo V2](docs/testing/database-02.md) và [Final Audit V3](docs/design/database-final-audit.md)
- [Smoke test](docs/testing/smoke-test-plan.md) và [checklist bảo mật](docs/security/pre-baseline-security-checklist.md)

Onboarding hoàn tất khi MySQL healthy, Flyway history đúng V1–V3, Backend và Frontend chạy, admin đăng nhập được và Git không chứa file secret. Báo lỗi theo GitHub Issue với log đã che mật khẩu, token và dữ liệu cá nhân.

## 12. Template attribution và license

- BlueMoon kế thừa template đồ án của môn Công nghệ phần mềm. Chưa xác định commit gốc và license áp dụng cho toàn bộ project template.
- Frontend giữ attribution Horizon UI Chakra và MIT license trong `FrontEnd/LICENSE`. [License trong repo](FrontEnd/LICENSE) · [Horizon UI upstream](https://github.com/horizon-ui/horizon-ui-chakra/blob/main/LICENSE)
- Template HTML bên Backend còn nhận diện Mazer và credit Saugi. Upstream Mazer công bố MIT license. Cần xác minh phiên bản vendored và notice tương ứng trước khi phân phối source. Giữ các license/notice kèm vendor assets và Maven Wrapper. [Mazer upstream license](https://github.com/zuramai/mazer/blob/main/LICENSE)

# BlueMoon Apartment Management

**Hệ thống quản lý chung cư BlueMoon** — phần mềm hỗ trợ Ban quản trị quản lý cư dân, vận hành chung cư và theo dõi các khoản thu trên một nền tảng thống nhất.

![Version](https://img.shields.io/badge/version-2.0.0-blue) ![Backend](https://img.shields.io/badge/backend-Spring%20Boot-6DB33F) ![Frontend](https://img.shields.io/badge/frontend-React-61DAFB) ![Database](https://img.shields.io/badge/database-MySQL-4479A1)

[Giới thiệu](#giới-thiệu) · [Chức năng](#chức-năng) · [Kiến trúc](#kiến-trúc) · [Cài đặt](#cài-đặt-và-khởi-chạy) · [Kiểm thử](#kiểm-thử) · [Tài liệu](#tài-liệu)

## Giới thiệu

BlueMoon Apartment Management được xây dựng trong khuôn khổ học phần Công nghệ phần mềm (IT3180). Dự án hướng đến thay thế việc quản lý phân tán bằng sổ sách và bảng tính bằng một hệ thống web tập trung, giúp Ban quản trị theo dõi dữ liệu cư trú, nghĩa vụ tài chính và quá trình tiếp nhận yêu cầu của cư dân.

Phiên bản V2.0.0 mở rộng nghiệp vụ quản lý phương tiện, phí gửi xe và thu hộ tiện ích, đồng thời hoàn thiện các luồng lập hóa đơn, thanh toán, thao tác hàng loạt và cổng cư dân.

## Chức năng

| Phân hệ | Nội dung |
| --- | --- |
| Căn hộ và cư dân | Quản lý căn hộ, hộ gia đình, nhân khẩu, chủ hộ và lịch sử biến động cư trú; gia hạn thời gian hoạt động. |
| Thu phí | Quản lý loại phí, đợt thu, khoản thu riêng, phát hành khoản thu và đóng góp tự nguyện. |
| Hóa đơn và thanh toán | Lập hóa đơn, ghi nhận thanh toán, theo dõi công nợ và lịch sử chứng từ. |
| Phương tiện | Đăng ký xe, quản lý vị trí đỗ và đặt chỗ, tính phí gửi xe theo kỳ. |
| Tiện ích | Quản lý và phát hành khoản thu hộ điện, nước, Internet theo số tiền được cung cấp. |
| Cổng cư dân | Tra cứu thông tin, hóa đơn, thông báo, đóng góp và gửi yêu cầu/phản ánh. |
| Thống kê | Tổng hợp nghĩa vụ tài chính, thực thu, công nợ và đóng góp. |

### Phân quyền

- **Ban quản trị (`ROLE_ADMIN`):** quản lý dữ liệu, tổ chức thu phí, xử lý yêu cầu và theo dõi báo cáo.
- **Cư dân (`ROLE_USER`):** truy cập dữ liệu thuộc phạm vi được cấp quyền, tra cứu chứng từ và gửi yêu cầu.

### Một số quy tắc nghiệp vụ

- Phí quản lý và dịch vụ chung cư được tính theo diện tích và đơn giá áp dụng.
- Phí xe máy: 70.000 đồng/xe/tháng; phí ô tô: 1.200.000 đồng/xe/tháng. Danh sách xe được chốt tại ngày đầu kỳ; xe đăng ký sau ngày chốt bắt đầu chịu phí từ kỳ tiếp theo nếu còn hiệu lực.
- Tiền điện, nước và Internet được thu hộ theo số tiền thông báo của nhà cung cấp.
- Khoản đóng góp tự nguyện không phát sinh công nợ bắt buộc.
- Tạo đợt thu không đồng nghĩa với phát hành khoản thu; hóa đơn được lập từ các khoản thu bắt buộc đủ điều kiện.

## Kiến trúc

```mermaid
flowchart LR
    A[Ban quản trị / Cư dân] --> B[React Frontend]
    B -->|HTTP REST API| C[Spring Boot Backend]
    C --> D[(MySQL)]
    E[Flyway] --> D
```

| Thành phần | Công nghệ |
| --- | --- |
| Frontend | ReactJS, Horizon UI / Chakra UI |
| Backend | Java, Spring Boot, Spring Security, Spring Data JPA |
| Xác thực | JWT và phân quyền theo vai trò |
| Cơ sở dữ liệu | MySQL 8, Flyway |
| Môi trường phát triển | Docker Compose, Maven Wrapper, npm |
| Quản lý mã nguồn | Git, GitHub |

## Cấu trúc repository

```text
bluemoon-apartment-management/
├── Backend/       # REST API và nghiệp vụ
├── FrontEnd/      # Giao diện quản trị và cư dân
├── mysql/         # Cấu hình MySQL Docker
├── scripts/       # Script hỗ trợ phát triển
├── docs/          # Tài liệu kỹ thuật
└── README.md
```

## Cài đặt và khởi chạy

### 1. Công cụ

Các lệnh dùng PowerShell 5.1 trở lên trên Windows. Cần Git, JDK 17 và Docker Desktop chạy Linux containers. Lần cài đầu cần truy cập Maven Central và npm registry.

| Thành phần | Phiên bản |
| --- | --- |
| Backend | JDK **17**, Spring Boot **3.4.3**. Maven Wrapper **3.3.2** tự tải Maven **3.9.9**. |
| Frontend | Node.js **22.17.0** và npm **10.9.2** là cặp đã kiểm tra. React **18.3.1**, React Scripts **5.0.1**. |
| Database | Docker Compose CLI và image **mysql:8.4**. Flyway áp dụng V1–V4 khi Backend khởi động. |

Đặt `JAVA_HOME` trỏ đến thư mục JDK 17 và ưu tiên thư mục `bin` của JDK trong `PATH__.

```powershell
git --version
java -version
node --version
npm.cmd --version
docker compose version
docker info --format '{{.ServerVersion}}'
```

### 2. Lấy mã nguồn và sao chép cấu hình mẫu

```powershell
git clone https://github.com/baopnb06/bluemoon-apartment-management.git
Set-Location bluemoon-apartment-management
git switch main
if (-not (Test-Path .\mysql\.env)) { Copy-Item .\mysql\.env.example .\mysql\.env }
if (-not (Test-Path .\Backend\.env.local)) { Copy-Item .\Backend\.env.example .\Backend\.env.local }
if (-not (Test-Path .\FrontEnd\.env)) { Copy-Item .\FrontEnd\.env.example .\FrontEnd\.env }
```

Cần quyền đọc nếu repository riêng tư. Để chạy đúng mã nguồn đã phát hành, dùng `git switch --detach v2.0.0` sau khi clone. Các tệp env local được Git bỏ qua. Điền giá trị trên máy của bạn và giữ nguyên cấu hình cũ nếu đang nâng cấp một môi trường có dữ liệu.

### 3. Khởi động MySQL

Trong `mysql/.env`, điền `MYSQL_ROOT_PASSWORD` và `MYSQL_PASSWORD` bằng hai mật khẩu riêng. Các giá trị mẫu còn lại là `MYSQL_PORT=3307`, `MYSQL_DATABASE=bluemoon_db` và `MYSQL_USER=bluemoon_app`. Tài khoản ứng dụng dùng `MYSQL_PASSWORD`. MySQL được mở trên loopback của máy chạy Docker.

```powershell
Set-Location .\mysql
docker compose config --quiet
docker compose up -d --wait
docker compose ps
Set-Location ..
```

Đợi trạng thái `healthy`. Volume `bluemoon_mysql_data` giữ dữ liệu giữa các lần chạy. Các biến tạo database và tài khoản chỉ được MySQL dùng khi khởi tạo volume mới. Với volume có sẵn, dùng thông tin đăng nhập hiện hành. `docker compose stop` dừng dịch vụ và giữ dữ liệu.

Khi nâng cấp database cũ, sao lưu và thử migration trên bản sao trước. Nếu schema đã có bảng nhưng thiếu lịch sử Flyway, đối chiếu [hợp đồng dữ liệu](docs/design/database-contract.md#quy-trình-migration-và-đóng-băng) trước khi chạy Backend.

### 4. Chạy Backend và tạo Admin ban đầu

Điền các biến sau trong `Backend/.env.local`. Tệp dùng cú pháp `TÊN=giá_trị`, mỗi biến một dòng. Script truyền phần sau dấu `=` nguyên văn, vì vậy ghi giá trị trực tiếp.

| Biến | Giá trị |
| --- | --- |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3307/bluemoon_db` theo tệp mẫu. Đổi cổng hoặc schema nếu đổi cấu hình MySQL. |
| `DB_USERNAME`, `DB_PASSWORD` | Khớp `MYSQL_USER`, `MYSQL_PASSWORD` ở bước trước. |
| `JWT_SECRET` | Chuỗi Base64 của ít nhất 32 byte ngẫu nhiên. Dùng đoạn lệnh bên dưới để tạo. |
| `JWT_EXPIRATION` | Thời hạn JWT tính bằng mili giây, mặc định `3600000`. |
| `SERVER_PORT` | Mặc định `9090`. Có thể đặt `SERVER_ADDRESS=127.0.0.1` để chỉ nghe trên máy local. |
| `ADMIN_BOOTSTRAP_ENABLED` | Đặt `true` khi tạo tài khoản quản trị lần đầu. Mặc định `false`. |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | Tên đăng nhập do bạn đặt. Mật khẩu tối thiểu 12 ký tự. |
| `ADMIN_FULL_NAME`, `ADMIN_PHONE`, `ADMIN_EMAIL` | Hồ sơ quản trị bắt buộc khi bootstrap bật. Dùng dữ liệu tổng hợp cho môi trường thử nghiệm. |

```powershell
$bytes = New-Object byte[] 32
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
[Convert]::ToBase64String($bytes)
```

Sao chép giá trị sinh ra vào `JWT_SECRET` trong tệp local và giữ ổn định giữa các lần chạy. Từ thư mục gốc, xác nhận Maven dùng đúng JDK rồi khởi chạy.

```powershell
Push-Location .\Backend
.\mvnw.cmd --version
Pop-Location
.\Backend\start-local.ps1
```

Script đọc `Backend/.env.local` rồi gọi `mvnw.cmd spring-boot:run`. Nếu chạy Wrapper trực tiếp, cần nạp các biến vào môi trường tiến trình trước. Log khởi động của database mới phải có migration đến V4 và thông báo `Initial admin account created.` khi bootstrap bật. Hibernate kiểm tra cấu trúc do Flyway tạo. Nếu tên Admin đã tồn tại, bootstrap giữ nguyên tài khoản và mật khẩu. Sau lần khởi tạo, đặt `ADMIN_BOOTSTRAP_ENABLED=false` để dùng tài khoản đã lưu.

### 5. Cài phụ thuộc và chạy Frontend

Trong `FrontEnd/.env`, giữ `REACT_APP_API_BASE_URL=http://localhost:9090` hoặc chỉnh theo cổng Backend. Frontend tự nối `/api` vào URL này. Mở terminal khác tại thư mục gốc.

```powershell
Set-Location .\FrontEnd
npm.cmd ci
npm.cmd start
```

Giải phóng cổng 3000 nếu đang có ứng dụng khác sử dụng. Mở **http://localhost:3000/auth/sign-in** và đăng nhập bằng tài khoản đã tạo ở bước 4. CORS mặc định cho phép `http://localhost:3000`. `http://127.0.0.1:3000` và cổng khác là origin khác. Sau khi đổi cấu hình Frontend, khởi động lại máy chủ React hoặc build lại bản tĩnh. Script `preinstall` gọi `npm-force-resolutions` và có thể ghi lại lockfile trong checkout local. Kiểm tra diff trước khi đưa thay đổi lockfile vào Git.

Có thể tạo căn hộ và hồ sơ cư dân, gắn cư dân vào hộ, rồi tạo đợt thu, phát hành khoản thu, lập hóa đơn và ghi nhận thanh toán.

### 6. Cấu hình tùy chọn

| Nhóm | Biến và cách dùng |
| --- | --- |
| Cookie và dữ liệu mẫu | `COOKIE_SAME_SITE=lax`, `COOKIE_SECURE=false` phù hợp với HTTP local. `DEMO_SEED_APARTMENTS` và `DEMO_SEED_BUSINESS` mặc định tắt. Chỉ bật seed trên database thử nghiệm. |
| SMTP | Điền `MAIL_HOST` (mặc định `smtp.gmail.com`), `MAIL_PORT` (mặc định `587`), `MAIL_USERNAME`, `MAIL_PASSWORD` để gửi email qua STARTTLS, gồm email OTP. Khi dùng Gmail, dùng mật khẩu ứng dụng được cấp cho tài khoản gửi. Đăng nhập Admin và smoke local chạy được khi để trống thông tin SMTP. |
| VietQR | `PAYMENT_QR_ENABLED` mặc định tắt. Cấu hình qua `PAYMENT_BANK_BIN`, `PAYMENT_BANK_NAME`, `PAYMENT_BANK_ACCOUNT`, `PAYMENT_BANK_ACCOUNT_NAME`. Admin đối soát giao dịch thật trước khi ghi nhận. |
| QR Demo | `SPRING_PROFILES_ACTIVE=qr-demo`, `PAYMENT_DEMO_ENABLED=true` và `PAYMENT_DEMO_FRONTEND_ORIGIN` là origin HTTP(S) của Frontend, gồm cổng nếu có và bỏ dấu gạch chéo cuối. Dùng schema local `bluemoon_qr_demo` cùng tài khoản `bluemoon_qr_demo_app`. Nếu dùng schema local `bluemoon_db` chứa dữ liệu thử nghiệm, đặt thêm `PAYMENT_DEMO_TEST_DATABASE=true`. |

QR Demo mô phỏng thanh toán hóa đơn và đóng góp tự nguyện. Khi tạo MySQL riêng cho Demo từ tệp mẫu, đặt `MYSQL_DATABASE` và `MYSQL_USER` theo cặp dành riêng rồi đồng bộ `DB_URL` và `DB_USERNAME`. Backend từ chối profile `prod` hoặc `production` khi QR Demo bật. Giữ `PAYMENT_QR_ENABLED=false` và để trống BIN, số tài khoản ngân hàng cùng `SEPAY_WEBHOOK_SECRET` trong môi trường Demo. Chế độ Demo chỉ cho phép origin đã khai báo qua CORS. Xem [hướng dẫn demo trên máy tính và điện thoại](docs/testing/qr-demo-payment.md).

## Kiểm thử

Khi hai ứng dụng đang chạy, mở terminal tại thư mục gốc và chạy smoke test. Runner đọc cấu hình Admin local. Dùng `-AdminCredential (Get-Credential)` nếu mật khẩu hiện tại khác cấu hình bootstrap.

```powershell
powershell -NoProfile -File .\scripts\smoke-test.ps1
$LASTEXITCODE
```

Mã thoát `0` là đạt, `1` là có lỗi và `2` là có kiểm tra bị chặn. Để chạy test Backend, mở PowerShell riêng, đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` cho một MySQL thử nghiệm riêng và đặt `JWT_SECRET` theo bước 4. Wrapper không tự đọc tệp env. Test tích hợp đọc và ghi dữ liệu, nên dành schema hoặc container riêng cho lần chạy.

```powershell
Set-Location .\Backend
.\mvnw.cmd package
```

```powershell
Set-Location .\FrontEnd
npm.cmd test -- --watchAll=false --runInBand --testTimeout=30000
npm.cmd run build
```

## Phiên bản

Phiên bản được phát hành qua GitHub Releases. Xem [V2.0.0](https://github.com/baopnb06/bluemoon-apartment-management/releases/tag/v2.0.0) để tải mã nguồn và đọc ghi chú phát hành.

## Tài liệu

Xem [danh mục tài liệu](docs/README.md) để tra cứu tài liệu yêu cầu, thiết kế, kiểm thử và triển khai được lưu trong repository.

## Phạm vi sử dụng

Đây là dự án học phần Công nghệ phần mềm. Trước khi đưa vào vận hành thực tế cần rà soát bảo mật, quyền truy cập, cấu hình triển khai, sao lưu dữ liệu và các tích hợp bên ngoài. Giấy phép MIT của Horizon UI Chakra được lưu cùng Frontend. Phạm vi giấy phép của toàn bộ dự án phụ thuộc vào các giấy phép tương ứng của dự án, template và thư viện. [Giấy phép Frontend](FrontEnd/LICENSE)

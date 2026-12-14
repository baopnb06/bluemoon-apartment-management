<p align="center">
  <img src="FrontEnd-V2/public/bluemoon.svg" width="76" height="76" alt="Logo BlueMoon">
</p>

<h1 align="center">BlueMoon Apartment Management System</h1>

<p align="center"><strong>V2.1.0 · Modern UI Edition</strong></p>

<p align="center">
  Hệ thống quản lý chung cư, thu phí và dịch vụ cư dân dành cho chung cư BlueMoon tại Văn Phú.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-437291" alt="Java 17">
  <img src="https://img.shields.io/badge/Spring_Boot-3.4.3-6DB33F" alt="Spring Boot 3.4.3">
  <img src="https://img.shields.io/badge/React-19.2.5-149ECA" alt="React 19.2.5">
  <img src="https://img.shields.io/badge/Vite-8.1.6-646CFF" alt="Vite 8.1.6">
  <img src="https://img.shields.io/badge/MySQL-8.4-4479A1" alt="MySQL 8.4">
</p>

<p align="center">
  <a href="#giao-diện">Giao diện</a> ·
  <a href="#chức-năng">Chức năng</a> ·
  <a href="#cài-đặt-và-khởi-chạy">Khởi chạy</a> ·
  <a href="#thanh-toán-qr-mô-phỏng">QR mô phỏng</a> ·
  <a href="#kiểm-thử-và-nghiệm-thu">Kiểm thử</a> ·
  <a href="#tài-liệu">Tài liệu</a>
</p>

## Giới thiệu

BlueMoon là dự án học phần Công nghệ phần mềm (IT3180). Bài toán đặt tại chung cư BlueMoon ở Văn Phú, với **30 tầng**. Tầng 1 dành cho ki-ốt, tầng 2–5 là khối đế, tầng 6–29 là căn hộ và tầng 30 là penthouse.

Ứng dụng tập trung hồ sơ cư trú, dữ liệu vận hành, khoản phải thu và chứng từ thanh toán. Ban quản trị quản lý dữ liệu và xử lý yêu cầu, còn cư dân tra cứu thông tin và hóa đơn của hộ mình, thanh toán trong phạm vi hệ thống hỗ trợ và gửi phản ánh.

## Giao diện

**FrontEnd-V2** là giao diện được khuyến nghị cho quản trị viên và cư dân. Các ảnh dưới đây được chụp từ ứng dụng chạy với dữ liệu QA tổng hợp. Ảnh danh sách nhân khẩu đã che thông tin liên hệ.

<p align="center">
  <img src="docs/testing/final-system-qa-retest/evidence/screenshots/v2-final-dashboard.png" width="880" alt="Dashboard quản trị BlueMoon với các chỉ số cư trú và tài chính">
</p>

| Đăng nhập | Căn hộ |
| --- | --- |
| ![Màn hình đăng nhập](docs/testing/final-system-qa-retest/evidence/screenshots/v2-login-1440.png) | ![Quản lý căn hộ](docs/screenshots/admin-apartments.png) |
| **Hộ gia đình** | **Nhân khẩu và cư trú** |
| ![Danh sách hộ gia đình](docs/screenshots/admin-households.png) | ![Danh sách nhân khẩu đã che liên hệ](docs/screenshots/admin-residents.png) |
| **Khoản thu và hóa đơn** | **Thêm căn hộ hàng loạt** |
| ![Màn hình quản trị khoản thu và hóa đơn](docs/screenshots/admin-invoices.png) | ![Biểu mẫu thêm căn hộ hàng loạt có lỗi tầng tại dòng nhập](docs/testing/final-system-qa-retest/evidence/screenshots/bulk-floor-row-error.png) |

<p align="center">
  <img src="docs/testing/final-system-qa-retest/evidence/screenshots/v2-invoices-390.png" width="235" alt="Cổng cư dân trên điện thoại với danh sách hóa đơn">
  &nbsp;&nbsp;
  <img src="docs/testing/final-system-qa-retest/evidence/screenshots/v2-qr-phone-receipt.png" width="235" alt="Biên nhận thanh toán QR mô phỏng trên điện thoại">
</p>
<p align="center"><em>Cổng cư dân và biên nhận QR mô phỏng</em></p>

## Chức năng

| Phân hệ | Nghiệp vụ |
| --- | --- |
| Xác thực và tài khoản | Đăng nhập, quản lý tài khoản, đăng ký và khôi phục mật khẩu qua email OTP. Spring Security kiểm tra JWT và vai trò `ROLE_ADMIN` hoặc `ROLE_USER`. Quyền truy cập cư dân còn phụ thuộc dữ liệu của hộ. |
| Căn hộ và phòng | Quản lý căn hộ, phòng, diện tích, tầng và trạng thái sử dụng. Tạo và sửa căn hộ chỉ chấp nhận tầng nguyên từ 1 đến 30. |
| Hộ gia đình và nhân khẩu | Quản lý chủ hộ, thành viên, hồ sơ cư dân, thời gian hiệu lực và lịch sử cư trú. Ghi nhận chuyển đến, chuyển đi, tạm trú, tạm vắng và các biến động được hỗ trợ. |
| Phương tiện và chỗ đỗ | Đăng ký xe máy, ô tô, quản lý vị trí đỗ và hợp đồng thuê. Tính phí gửi xe theo kỳ và điều kiện hiệu lực vào ngày chốt. |
| Khoản thu và tiện ích | Quản lý loại phí, đợt thu, khoản thu riêng theo hộ và khoản thu hộ điện, nước, Internet theo số tiền nhà cung cấp thông báo. |
| Hóa đơn và thanh toán | Lập hóa đơn từ khoản bắt buộc đủ điều kiện, phát hành cho cư dân, ghi nhận tiền mặt và theo dõi trạng thái, công nợ, biên nhận. Có QR mô phỏng cho dữ liệu kiểm thử và cấu hình VietQR để hỗ trợ đối soát thủ công. |
| Đóng góp tự nguyện | Cư dân xem đợt đang mở, chọn số tiền đóng góp và xác nhận qua QR mô phỏng khi chế độ này được bật. Quản trị viên theo dõi khoản đã thu theo đợt và theo hộ. |
| Vận hành và báo cáo | Gửi thông báo, tiếp nhận và xử lý yêu cầu hoặc phản ánh của cư dân. Dashboard và báo cáo tổng hợp dữ liệu cư trú, phải thu, thực thu và công nợ. |

**Khoản bắt buộc** có số tiền phải thu và có thể được lập hóa đơn gắn với hộ. Phí dịch vụ và quản lý căn hộ có thể tính theo diện tích. **Đóng góp tự nguyện** do cư dân lựa chọn và được theo dõi riêng, không làm phát sinh công nợ bắt buộc. Vòng đời phát hành khoản thu và phát hành hóa đơn là hai bước nghiệp vụ riêng.

### Thao tác hàng loạt

| Thao tác | Dữ liệu xử lý |
| --- | --- |
| Thêm căn hộ | Tạo nhiều căn hộ trong một lô. |
| Thêm phòng | Thêm nhiều phòng vào một căn hộ đã chọn. |
| Thêm nhân khẩu | Tạo nhiều hồ sơ cư dân. |
| Tạo khoản thu riêng | Áp dụng khoản thu riêng cho nhiều hộ đã chọn. |
| Tạo hóa đơn | Nhóm khoản thu đủ điều kiện theo hộ để tạo bản nháp hoặc phát hành ngay. |
| Đăng ký phương tiện | Đăng ký nhiều xe với thông tin hộ, loại xe và thời gian hiệu lực. |
| Tạo vị trí đỗ | Tạo nhiều vị trí đỗ theo mã, khu vực và loại xe. |

Các biểu mẫu hỗ trợ kiểm tra trước và xác nhận lô. Với thao tác tài chính, bản xem trước lấy số tiền và cách nhóm từ backend. [Báo cáo thao tác hàng loạt](docs/testing/bulk-operations-report.md)

## Công nghệ

| Thành phần | Phiên bản và thư viện |
| --- | --- |
| Backend | Java 17, Spring Boot 3.4.3, Spring MVC, Spring Data JPA, Spring Security 6.4.3, JJWT 0.12.3 và BCrypt. Maven Wrapper tải Maven 3.9.9. |
| Cơ sở dữ liệu | MySQL 8.4 chạy qua Docker Compose. Flyway 10.20.1 áp dụng migration, Hibernate kiểm tra schema khi khởi động. |
| FrontEnd-V2 | React 19.2.5, Vite 8.1.6, TypeScript 6.0.3, Tailwind CSS 4.2.2, Shadcn Admin và Radix UI. |
| Điều hướng và dữ liệu V2 | TanStack Router 1.168.22, TanStack Query 5.99.0 cho cache API, TanStack Table 8.21.3 và Axios 1.20.0. Phiên đăng nhập BlueMoon dùng JWT lưu trên trình duyệt. Template có store Zustand 5.0.12. |
| Biểu mẫu và biểu đồ V2 | React Hook Form 7.72.1, Zod 4.3.6 và Recharts 3.8.1. |
| FrontEnd legacy | React 18.3.1, Create React App với React Scripts 5.0.1, Horizon UI Chakra, Chakra UI 2.6.1, React Router DOM 7.18.7 và Axios 1.21.1. |
| Kiểm thử | JUnit 5 và Spring Boot Test cho backend. Jest và React Testing Library cho frontend legacy. Vitest Browser Mode 4.1.4 và Playwright 1.65.1 cho FrontEnd-V2. |

Phiên bản frontend được đối chiếu từ [lockfile V2](FrontEnd-V2/pnpm-lock.yaml) và [lockfile legacy](FrontEnd/package-lock.json). Phiên bản Spring Boot và cấu hình build nằm trong [pom.xml](Backend/pom.xml).

## Kiến trúc

```mermaid
flowchart LR
    Admin["Ban quản trị"] --> Modern["FrontEnd-V2 · React"]
    Resident["Cư dân"] --> Modern
    Admin -.-> Legacy["FrontEnd · legacy"]
    Resident -.-> Legacy

    Modern -->|"/api cùng origin"| Proxy["Vite Proxy · dev/preview"]
    Proxy --> API["Spring Boot REST API"]
    Legacy -->|"HTTP trực tiếp · CORS"| API

    API --> Auth["Spring Security · JWT · vai trò và phạm vi hộ"]
    Auth --> Services["Dịch vụ cư trú, tài chính và vận hành"]
    Services --> DB[("MySQL 8.4")]
    Flyway["Flyway V1–V4"] --> DB
    Services -->|"SMTP STARTTLS"| Gmail["Gmail · email OTP"]
    Services --> Demo["QR mô phỏng · xác nhận cư dân"]
    Demo -->|"Ghi nhận thanh toán thử nghiệm"| DB
    Demo -.->|"URL xác nhận"| Modern
```

`FrontEnd-V2` gửi yêu cầu đến `/api` trên cùng origin. Vite chuyển tiếp đến backend cục bộ khi chạy dev hoặc preview. Với bản build tĩnh, web server phục vụ `index.html` cho các route của SPA và chuyển tiếp `/api/*` đến backend. `FrontEnd` được giữ làm giao diện legacy và gọi backend theo URL cấu hình của Create React App.

## Cấu trúc repository

```text
bluemoon-apartment-management/
├── Backend/             REST API, dịch vụ nghiệp vụ, kiểm thử Java
│   └── src/main/resources/db/migration/
├── FrontEnd/            Giao diện legacy và kiểm thử Jest
├── FrontEnd-V2/         Giao diện hiện đại, Vite và kiểm thử trình duyệt
│   └── src/bluemoon/    Route, API client và màn hình nghiệp vụ
├── mysql/              Docker Compose và cấu hình mẫu MySQL
├── scripts/            Smoke test và script hỗ trợ
├── docs/
│   ├── project/        Đề bài, baseline và ghi chú nghiệp vụ
│   ├── design/         Thiết kế và hợp đồng dữ liệu
│   ├── testing/        Hồ sơ QA và bằng chứng kiểm thử
│   └── screenshots/    Ảnh giao diện bổ sung
└── README.md
```

## Cài đặt và khởi chạy

### 1. Chuẩn bị môi trường

Dùng Git, **JDK 17**, **Node.js 22.13+ trong dòng 22**, npm đi kèm Node.js và **Docker Desktop** với Linux containers. Node.js 22.13 đáp ứng cả Vite và ESLint hiện tại. FrontEnd-V2 khai báo **pnpm 12.23.0** trong `packageManager`. Cài đúng phiên bản nếu máy chưa có. [Hướng dẫn cài pnpm](https://pnpm.io/installation)

```powershell
git --version
java -version
node --version
npm.cmd --version
docker compose version
docker info --format '{{.ServerVersion}}'

npm.cmd install --global pnpm@12.23.0
pnpm --version
```

Trỏ `JAVA_HOME` đến JDK 17 và đặt thư mục `bin` của JDK đó trong `PATH`. Lần cài đầu cần truy cập Maven Central và npm registry. Maven Wrapper tải Maven theo cấu hình repository.

### 2. Clone và tạo cấu hình local

```powershell
git clone https://github.com/baopnb06/bluemoon-apartment-management.git
cd bluemoon-apartment-management

if (-not (Test-Path .\mysql\.env)) { Copy-Item .\mysql\.env.example .\mysql\.env }
if (-not (Test-Path .\Backend\.env.local)) { Copy-Item .\Backend\.env.example .\Backend\.env.local }
```

Để tái lập đúng bản mã nguồn tại mốc V2.1.0, dùng `git switch --detach v2.1.0` sau khi clone. Các tệp cấu hình local được Git bỏ qua.

### 3. Khởi động MySQL

Trong `mysql/.env`, đặt mật khẩu riêng cho `MYSQL_ROOT_PASSWORD` và `MYSQL_PASSWORD`. Cấu hình mẫu dùng `MYSQL_DATABASE=bluemoon_db`, `MYSQL_USER=bluemoon_app` và `MYSQL_PORT=3307`.

```powershell
cd mysql
docker compose config --quiet
docker compose up -d --wait
docker compose ps
cd ..
```

MySQL lắng nghe trên loopback. Volume `bluemoon_mysql_data` giữ dữ liệu giữa các lần chạy. Các biến tạo tài khoản và schema được áp dụng khi MySQL khởi tạo volume mới. Với volume đã có dữ liệu, dùng thông tin đăng nhập hiện hành. `docker compose stop` dừng dịch vụ và giữ volume.

### 4. Cấu hình Backend và tạo quản trị viên

Sửa `Backend/.env.local` theo bảng dưới. Mỗi biến nằm trên một dòng `TÊN=giá_trị`.

| Biến | Cách điền |
| --- | --- |
| `DB_URL` | Theo cấu hình mẫu, `jdbc:mysql://127.0.0.1:3307/bluemoon_db`. Điều chỉnh cổng hoặc tên schema theo MySQL. |
| `DB_USERNAME`, `DB_PASSWORD` | Dùng tài khoản ứng dụng khớp với `MYSQL_USER` và `MYSQL_PASSWORD`. |
| `JWT_SECRET`, `JWT_EXPIRATION` | Dùng Base64 của ít nhất 32 byte ngẫu nhiên. Thời hạn JWT mặc định là `3600000` mili giây. |
| `SERVER_ADDRESS`, `SERVER_PORT` | Dùng `127.0.0.1` cho thiết lập proxy cục bộ và cổng mặc định `9090`. |
| `ADMIN_BOOTSTRAP_ENABLED` | Đặt `true` khi tạo quản trị viên đầu tiên trên database mới. |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | Đặt tên đăng nhập và mật khẩu riêng. Mật khẩu bootstrap tối thiểu 12 ký tự. |
| `ADMIN_FULL_NAME`, `ADMIN_PHONE`, `ADMIN_EMAIL` | Điền hồ sơ quản trị viên. Dùng dữ liệu tổng hợp cho môi trường thử nghiệm. |

Tạo giá trị cho `JWT_SECRET` bằng PowerShell, sau đó dán kết quả vào tệp local.

```powershell
$jwtBytes = New-Object byte[] 32
$jwtRng = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $jwtRng.GetBytes($jwtBytes) } finally { $jwtRng.Dispose() }
[Convert]::ToBase64String($jwtBytes)
```

Từ thư mục gốc, chạy script khởi động hiện có.

```powershell
Push-Location .\Backend
.\mvnw.cmd --version
Pop-Location

.\Backend\start-local.ps1
```

`start-local.ps1` đọc `Backend/.env.local` và gọi `mvnw.cmd spring-boot:run`. Sau khi thấy log `Initial admin account created.`, đặt lại `ADMIN_BOOTSTRAP_ENABLED=false` cho những lần chạy sau. Tài khoản đã tạo được lưu trong MySQL.

### Đồng bộ schema với Flyway

Backend tự áp dụng **V1–V4** trên schema rỗng khi khởi động và chạy Hibernate với `ddl-auto=validate`. Các migration đã áp dụng được kiểm tra qua lịch sử Flyway. Trước khi nâng cấp database cũ, sao lưu và thử trên bản sao. Với schema đã có bảng mà chưa có lịch sử Flyway, đối chiếu DDL theo [hợp đồng dữ liệu](docs/design/database-contract.md) trước khi áp dụng migration.

### 5. Chạy FrontEnd-V2

Mở PowerShell thứ hai tại thư mục gốc. Lệnh dưới đây cho phép máy khác trong LAN truy cập Vite. Khi chỉ chạy trên cùng máy, có thể thay `0.0.0.0` bằng `127.0.0.1`.

```powershell
cd FrontEnd-V2
pnpm install
pnpm run dev --host 0.0.0.0 --port 3001 --strictPort
```

Mở **[localhost:3001/auth/sign-in](http://localhost:3001/auth/sign-in)**. Theo mặc định, Vite proxy `/api` đến `http://localhost:9090`, nên FrontEnd-V2 không cần cấu hình IP API riêng.

Nếu backend dùng cổng khác, sao chép [FrontEnd-V2/.env.example](FrontEnd-V2/.env.example) thành `.env.local`, chỉnh `BLUEMOON_API_TARGET` rồi khởi động lại Vite. Giữ `VITE_API_ORIGIN` trống cho luồng proxy cùng origin. Chỉ đặt biến này khi cần truy cập backend qua origin riêng và backend đã cấu hình CORS cho origin frontend.

### 6. Chạy FrontEnd legacy nếu cần

Trong cửa sổ PowerShell khác, từ thư mục gốc:

```powershell
cd FrontEnd
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
npm.cmd ci
npm.cmd start
```

Mở **[localhost:3000/auth/sign-in](http://localhost:3000/auth/sign-in)**. Frontend legacy nối `/api` vào `REACT_APP_API_BASE_URL`, mặc định là `http://localhost:9090`. Dùng origin `http://localhost:3000` với CORS mặc định. Script `preinstall` chạy `npm-force-resolutions` và có thể cập nhật lockfile trong checkout local.

| Dịch vụ | Cổng mặc định trong hướng dẫn |
| --- | --- |
| FrontEnd-V2 dev hoặc preview | `3001` |
| FrontEnd legacy | `3000` |
| Spring Boot REST API | `9090` |
| MySQL trên host | `3307` theo `mysql/.env.example`, ánh xạ vào `3306` trong container |

## Thanh toán QR mô phỏng

**QR mô phỏng chỉ dùng với dữ liệu kiểm thử và không phát sinh giao dịch ngân hàng thật.** Dùng schema MySQL cục bộ riêng `bluemoon_qr_demo` với tài khoản `bluemoon_qr_demo_app`. Với Docker, có thể sao chép `mysql/.env.example` thành `mysql/.env.qr`, điền cặp schema/tài khoản này và mật khẩu kiểm thử riêng. Từ thư mục gốc dự án, tạo container và volume tách biệt trên cổng `3308`.

```powershell
docker run -d --name bluemoon-qr-mysql --env-file .\mysql\.env.qr -p 127.0.0.1:3308:3306 -v bluemoon_qr_demo_data:/var/lib/mysql mysql:8.4
```

Trong cấu hình backend dành cho demo, đồng bộ `DB_PASSWORD` với mật khẩu ứng dụng của database thử nghiệm và thực hiện bootstrap một lần nếu cần. Từ PowerShell, chạy `ipconfig` và lấy **IPv4** của card Wi-Fi hoặc Ethernet đang kết nối cùng mạng với điện thoại. Thay `IP_LAN_CUA_MAY_CHU` bằng địa chỉ đó.

```dotenv
DB_URL=jdbc:mysql://127.0.0.1:3308/bluemoon_qr_demo
DB_USERNAME=bluemoon_qr_demo_app
SERVER_ADDRESS=127.0.0.1
SERVER_PORT=9090

SPRING_PROFILES_ACTIVE=qr-demo
PAYMENT_DEMO_ENABLED=true
PAYMENT_DEMO_TEST_DATABASE=false
PAYMENT_DEMO_FRONTEND_ORIGIN=http://IP_LAN_CUA_MAY_CHU:3001
PAYMENT_QR_ENABLED=false
PAYMENT_BANK_BIN=
PAYMENT_BANK_NAME=
PAYMENT_BANK_ACCOUNT=
PAYMENT_BANK_ACCOUNT_NAME=
SEPAY_WEBHOOK_SECRET=
```

`PAYMENT_DEMO_TEST_DATABASE` chỉ cần `true` cho phương án dùng schema cục bộ có tên `bluemoon_db` **đã được xác nhận chỉ chứa dữ liệu thử nghiệm**. Backend chặn chế độ demo trong profile `prod` hoặc `production`, và chặn cấu hình thanh toán thật đang bật. Origin gồm giao thức, hostname hoặc IP và cổng, không có đường dẫn hay dấu gạch chéo cuối. Nếu chỉ thử trên máy tính, dùng `http://localhost:3001`.

1. Khởi động lại backend qua `start-local.ps1` và chạy FrontEnd-V2 với `pnpm run dev --host 0.0.0.0 --port 3001 --strictPort`. Giữ `VITE_API_ORIGIN` trống để Vite chuyển tiếp API đến backend loopback.
2. Mở `http://IP_LAN_CUA_MAY_CHU:3001` trên cả máy tính và điện thoại. Nếu điện thoại không kết nối được, kiểm tra hai thiết bị có cùng LAN và mạng không cô lập thiết bị. Nếu cần mở firewall, chỉ cho phép TCP `3001` trên mạng riêng hoặc subnet được phép. Backend và MySQL vẫn duy trì loopback trong cấu hình proxy này.
3. Đăng nhập bằng tài khoản cư dân của hộ có hóa đơn **Đã phát hành**. Chọn **Thanh toán QR**, mở liên kết hoặc quét mã bằng điện thoại, rồi đăng nhập trên điện thoại nếu được yêu cầu. Đối chiếu hóa đơn và số tiền trước khi xác nhận mô phỏng.
4. Với đóng góp tự nguyện, mở đợt đang hoạt động, nhập số VND nguyên dương và tạo QR Demo. Khi cư dân xác nhận, khoản tiền được ghi vào lịch sử đóng góp. Liên kết demo có hiệu lực 10 phút và cần tạo lại sau khi backend khởi động lại.
5. Sau khi thử xong, đặt `PAYMENT_DEMO_ENABLED=false`, bỏ profile `qr-demo` và xóa giá trị origin demo. Khởi động lại backend, dừng Vite đang mở cho LAN và thu hồi rule firewall đã tạo riêng cho buổi thử nếu có.

### VietQR và ghi nhận chuyển khoản

VietQR là cấu hình riêng dành cho chuyển khoản theo hóa đơn. Các biến gồm `PAYMENT_QR_ENABLED`, `PAYMENT_BANK_BIN`, `PAYMENT_BANK_NAME`, `PAYMENT_BANK_ACCOUNT` và `PAYMENT_BANK_ACCOUNT_NAME`. Quản trị viên đối chiếu giao dịch trước khi ghi nhận. Kết quả QR mô phỏng trong tài liệu kiểm thử chỉ chứng minh luồng xác nhận và ghi sổ thử nghiệm.

## Gmail SMTP cho đăng ký và khôi phục mật khẩu

Hồ sơ cư dân cần có email do Ban quản trị khai báo. Khi đăng ký, cư dân nhập đúng email của hồ sơ chưa liên kết với tài khoản, chọn tên đăng nhập và mật khẩu, rồi xác minh OTP qua email. Duy trì cùng phiên trình duyệt xuyên suốt luồng xác minh. Hệ thống cũng dùng OTP cho khôi phục mật khẩu.

Cấu hình `MAIL_HOST=smtp.gmail.com`, `MAIL_PORT=587`, `MAIL_USERNAME` là địa chỉ gửi đầy đủ và `MAIL_PASSWORD` là Google App Password trong `Backend/.env.local`. Spring Mail sử dụng SMTP AUTH và STARTTLS. Có thể để thông tin SMTP trống khi chỉ thử đăng nhập bằng tài khoản quản trị đã tạo. Kiểm thử tự động OTP dùng môi trường kiểm thử. Gửi thư qua Gmail đến hộp thư được cấp quyền là bước nghiệm thu riêng và vẫn chưa được xác minh trong báo cáo mới nhất.

## Kiểm thử và nghiệm thu

Báo cáo retest ghi nhận **288 ca tự động đạt** trên bản đã kiểm thử, gồm **200 Maven**, **80 FrontEnd-V2** và **8 FrontEnd legacy**. Có thêm **129 kiểm tra hồi quy và nghiệm thu ngoài bộ tự động đạt**. Trong **52 ca còn mở từ đợt trước**, 17 ca đạt, 6 ca bị chặn và 29 ca chưa chạy. Nhóm 52 ca này là một phần của phạm vi retest.

| Hạng mục | Kết quả được ghi nhận |
| --- | --- |
| API và trình duyệt | Kiểm tra quyền theo hộ, phát hành hóa đơn, theo dõi QR trên Chrome và thao tác qua giao diện cho cả bảy API hàng loạt. |
| Ba lỗi hồi quy | Hóa đơn tự xuất hiện trong màn hình cư dân đang mở sau phát hành, kiểm tra tầng 1–30 và nhãn trợ năng nút hiện/ẩn mật khẩu tiếng Việt. |
| Đối soát tài chính | SQL, API và Dashboard khớp **32.314.300 đ** phải thu bắt buộc, **28.794.300 đ** công nợ và **3.622.000 đ** thực thu trên bộ dữ liệu QA. Không có thanh toán hóa đơn thành công bị trùng trong bộ dữ liệu đó. |
| Hạn chế | Chưa hoàn tất nghiệm thu xuyên suốt toàn bộ nghiệp vụ, đối chiếu mọi thao tác giữa hai frontend, Gmail thật, quét QR bằng điện thoại trên LAN, đối soát ngân hàng và đánh giá mức ảnh hưởng của toàn bộ cảnh báo thư viện. |

**Quyết định nghiệm thu mới nhất: NO-GO.** Các số liệu trên thuộc đợt retest được lưu trong repository. Các thay đổi phiên bản phụ thuộc sau đợt retest cần được xác minh riêng. [Tóm tắt retest](docs/testing/final-system-qa-retest/00-executive-summary.md) · [Đối soát tài chính](docs/testing/final-system-qa-retest/05-financial-reconciliation.md) · [Tiêu chí bàn giao](docs/testing/final-system-qa-retest/07-release-readiness.md)

<a name="8-database-demo-và-chạy-test-riêng"></a>
<a name="đồng-bộ-nhánh-và-database-thử-nghiệm"></a>

### Lệnh kiểm thử trên database riêng

Với Maven, mở PowerShell riêng và đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` cho database kiểm thử. Maven Wrapper không tự nạp `.env.local`. Bộ test tích hợp ghi dữ liệu thử, nên dùng schema dành riêng. Các nhóm QR có điều kiện `RUN_QR_DEMO_QA=true` dùng cấu hình QR và database dành cho demo.

```powershell
# Backend
cd Backend
.\mvnw.cmd test
.\mvnw.cmd package
```

```powershell
# FrontEnd-V2
cd FrontEnd-V2
pnpm exec playwright install chromium
pnpm lint
pnpm test
pnpm build
```

```powershell
# FrontEnd legacy
cd FrontEnd
npm.cmd test -- --watchAll=false --runInBand
npm.cmd run build
```

Bản build V2 nằm trong `FrontEnd-V2/dist/`. Có thể chạy `pnpm preview` để xem bản build cục bộ. Xem [kế hoạch smoke test](docs/testing/smoke-test-plan.md) và [script smoke test](scripts/smoke-test.ps1) để biết điều kiện và cách chạy.

## Tài liệu

| Chủ đề | Tài liệu |
| --- | --- |
| Yêu cầu | [Đề bài BlueMoon](docs/project/Tai%20lieu%20bai%20tap%20%282%29.pdf) · [Ma trận truy vết retest](docs/testing/final-system-qa-retest/04-final-requirements-traceability.md) |
| Thiết kế hệ thống | [Báo cáo thiết kế lại frontend](FrontEnd-V2/docs/redesign-report.md) · [Danh mục tài liệu](docs/README.md) |
| Thiết kế database | [ERD](docs/design/erd-to-be.md) · [Kiểm kê cấu trúc vật lý](docs/design/database-physical-inventory.md) · [Migration](Backend/src/main/resources/db/migration/) |
| Hợp đồng dữ liệu | [Quy tắc dữ liệu và nghiệp vụ](docs/design/database-contract.md) |
| Hướng dẫn sử dụng | [Khởi chạy FrontEnd-V2](FrontEnd-V2/README.md) · [QR qua Wi-Fi với frontend legacy](docs/testing/qr-demo-payment.md) |
| Báo cáo kiểm thử | [QA hệ thống ban đầu](docs/testing/final-system-qa/13-final-qa-report.md) · [Kết quả hồi quy](docs/testing/final-system-qa-retest/02-regression-results.md) · [Phạm vi còn lại](docs/testing/final-system-qa-retest/03-remaining-test-results.md) |
| Nghiệm thu | [Báo cáo nghiệm thu tiếng Việt](docs/testing/final-system-qa-retest/08-final-acceptance-report.md) · [Biên bản xử lý lỗi](docs/testing/final-system-qa-retest/01-defect-resolution.md) |

## Phiên bản và lộ trình

Bốn tag từ `v0.1.0` đến `v2.1.0` đã được xác minh trên remote `origin`.

| Phiên bản | Trạng thái | Nội dung |
| --- | --- | --- |
| V0.1.0 | Tag `v0.1.0` | Khởi tạo và chuẩn hóa baseline phát triển. |
| V1.0.0 | Tag `v1.0.0` | MVP quản lý căn hộ, cư dân và thu phí. |
| V2.0.0 | Tag `v2.0.0` | Mở rộng nghiệp vụ phương tiện, chỗ đỗ, tiện ích, hóa đơn và thao tác hàng loạt. |
| V2.1.0 | Tag `v2.1.0` · Modern UI Edition | Giao diện FrontEnd-V2, cổng cư dân mới và các sửa lỗi từ đợt QA. Quyết định nghiệm thu được theo dõi riêng trong hồ sơ retest. |
| V3.0.0 | Dự kiến | Mở rộng mô hình phân quyền dựa trên vai trò (RBAC). |

## Giấy phép và ghi công

FrontEnd-V2 dựa trên [Shadcn Admin của Sat Naing](https://github.com/satnaing/shadcn-admin), với [giấy phép MIT của template](FrontEnd-V2/LICENSE). Frontend legacy dựa trên Horizon UI Chakra và giữ [giấy phép MIT của Horizon UI](FrontEnd/LICENSE). Bản ghi công Horizon UI trong giao diện mới và giấy phép phông chữ được lưu kèm nguồn. Phạm vi áp dụng theo từng tệp giấy phép. [Horizon UI attribution](FrontEnd-V2/docs/Horizon-UI-LICENSE) · [Be Vietnam Pro OFL](FrontEnd-V2/public/fonts/OFL.txt)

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

### 1. Yêu cầu môi trường

- Git (nếu clone mã nguồn).
- JDK tương thích với `Backend/pom.xml`.
- Node.js LTS và npm tương thích với `FrontEnd/package.json`.
- Docker và Docker Compose.

Các lệnh bên dưới sử dụng PowerShell trên Windows. Kiểm tra các tệp cấu hình của phiên bản đang sử dụng trước khi khởi chạy.

### 2. Tải mã nguồn

Có thể tải từ [trang Releases](https://github.com/baopnb06/bluemoon-apartment-management/releases) hoặc clone phiên bản V2.0.0:

```powershell
git clone --branch v2.0.0 https://github.com/baopnb06/bluemoon-apartment-management.git
cd bluemoon-apartment-management
```

Nếu repository đang ở chế độ Private, cần được cấp quyền truy cập GitHub trước khi tải hoặc clone. Khi tải Source code (zip), giải nén và mở terminal tại thư mục gốc thay cho lệnh clone.

### 3. Khởi động MySQL

Kiểm tra cấu hình Docker Compose trong `mysql/`, đặt mật khẩu riêng theo các biến môi trường mà Compose sử dụng. Không dùng thông tin xác thực thật của người khác.

```powershell
cd mysql
docker compose up -d
docker compose ps
cd ..
```

Cấu hình phát triển dự kiến: MySQL trên máy host tại `127.0.0.1:3307`, database `bluemoon_db`. Nếu cấu hình Compose khác, cập nhật URL Backend tương ứng. Chờ MySQL sẵn sàng trước khi khởi động Backend.

### 4. Khởi động Backend

Mở terminal tại thư mục gốc:

```powershell
cd Backend
$env:DB_URL = 'jdbc:mysql://localhost:3307/bluemoon_db'
$env:DB_USERNAME = 'bluemoon_app'
$env:DB_PASSWORD = Read-Host 'MySQL application password'
$env:JWT_SECRET = Read-Host 'JWT signing secret'
.\mvnw.cmd spring-boot:run
```

Đảm bảo tài khoản MySQL và mật khẩu khớp với Docker Compose; JWT secret phải đủ mạnh và phù hợp với cấu hình xác thực. Flyway quản lý migration theo cấu hình của ứng dụng. Không chạy lại SQL thủ công hoặc xóa database nếu đã có dữ liệu.

Backend mặc định: `http://localhost:9090`.

### 5. Khởi động Frontend

Mở terminal khác tại thư mục gốc:

```powershell
cd FrontEnd
npm install
npm start
```

Nếu repository có `package-lock.json` hợp lệ, ưu tiên `npm ci` thay cho `npm install` để tái lập phụ thuộc.

Frontend mặc định: http://localhost:3000. Cấu hình địa chỉ API theo tệp môi trường hoặc proxy của Frontend nếu cần; không sử dụng địa chỉ IP LAN của máy phát triển cũ.

### 6. Đăng nhập và sử dụng

Kiểm tra cơ chế khởi tạo tài khoản quản trị trong Backend và sử dụng thông tin đăng nhập được cấu hình cho môi trường hiện tại. Không đưa mật khẩu quản trị vào README hoặc commit Git.

Luồng sử dụng đề xuất: đăng nhập quản trị → tạo căn hộ, hộ gia đình và cư dân → cấu hình đợt thu → xem trước và phát hành khoản thu → lập hóa đơn → ghi nhận thanh toán. Tạo tài khoản cư dân theo luồng quản lý tài khoản của hệ thống để kiểm tra cổng cư dân.

### QR Demo và email (tùy chọn)

QR Demo chỉ mô phỏng thanh toán, không thực hiện giao dịch ngân hàng thật. Chỉ bật ở môi trường phát triển hoặc kiểm thử theo cấu hình Backend. Khi thử trên điện thoại, máy tính và điện thoại phải truy cập được nhau; sử dụng địa chỉ LAN hợp lệ và cấu hình origin phù hợp. Tắt chế độ mô phỏng ở môi trường triển khai thực tế.

SMTP cần thông tin xác thực riêng nếu sử dụng chức năng email. Không commit secrets hoặc dữ liệu cá nhân. Tham khảo cấu hình trong `Backend/src/main/resources/application.properties` và các tệp môi trường mẫu nếu có.

## Kiểm thử

Backend (Windows):

```powershell
cd Backend
.\mvnw.cmd test
.\mvnw.cmd package
```

Frontend (mở terminal riêng tại thư mục gốc):

```powershell
cd FrontEnd
$env:CI = 'true'
npm test -- --watchAll=false
npm run build
```

Sử dụng database kiểm thử riêng theo cấu hình test của dự án. Không chạy bài kiểm thử thay đổi dữ liệu trên database đang sử dụng.

## Phiên bản

Phiên bản được phát hành qua GitHub Releases. Xem [V2.0.0](https://github.com/baopnb06/bluemoon-apartment-management/releases/tag/v2.0.0) để tải mã nguồn và đọc ghi chú phát hành.

## Tài liệu

Xem thư mục [`docs/`](docs/) để tra cứu tài liệu yêu cầu, thiết kế, kiểm thử và triển khai được lưu trong repository.

## Phạm vi sử dụng

Đây là dự án học phần Công nghệ phần mềm. QR Demo không kết nối thanh toán ngân hàng thật. Trước khi đưa vào vận hành thực tế cần rà soát bảo mật, quyền truy cập, cấu hình triển khai, sao lưu dữ liệu và các tích hợp bên ngoài. Quyền sử dụng và phân phối mã nguồn phụ thuộc vào giấy phép của dự án và các thư viện/template liên quan; không mặc định coi repository là mã nguồn mở nếu chưa có giấy phép phù hợp.

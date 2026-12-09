# AUTH-05 · Hồi quy xác thực, phân quyền và tích hợp

Nhánh `test/auth-05-security` chạy trên `origin/main` tại `2cfcd45` cộng với commit AUTH-04 `12bdff4` [Git]. AUTH-04 đang ở nhánh riêng, vì vậy kết quả này là của tổ hợp kiểm thử trước khi tích hợp vào `main`. Phạm vi theo [phân công AUTH-05](../assignments/13-phan-cong-khoi-auth.md#auth-05-security-regression-and-integration-testing) và [ma trận nghiệm thu liên module](../assignments/team-integration-contract.md#9-ma-trận-nghiệm-thu-liên-module-int-01qa-01).

## Môi trường và lệnh

- Backend Java mục tiêu 17, chạy bằng JDK 21 và Maven Wrapper trên Windows. MySQL Community 8.0.44 sandbox riêng, Flyway V1–V3, Hibernate validate, tắt bootstrap và seed [LOG].
- Fixture tài khoản và cư dân được tạo trong sandbox. Các ca mail dùng mail giả lập. Cấu hình DB, JWT và mail được nạp từ môi trường local theo [README mục 8](../../README.md#8-database-demo-và-chạy-test-riêng).
- Frontend build production và kiểm tra trên Chrome 158 headless với API, dữ liệu và tài khoản giả lập [LOG].

Từ `Backend/` chạy toàn bộ suite, hoặc chỉ chạy ma trận AUTH-05 và các ca xác thực liên quan.

```powershell
.\mvnw.cmd -B test
.\mvnw.cmd -B '-Dtest=AuthenticationSecurityRegressionTests,LoginHttpTests,AccountAdministrationHttpTests,AccountProfileHttpTests,ResidentRegistrationHttpTests,RegistrationOtpTests,SensitiveAuthenticationLoggingTests,Res04HttpTests,ResAuth02IntegrationTests,Fee05IntegrationTests' test
```

Từ `FrontEnd/` chạy `npm.cmd run build`. Khi tái kiểm trình duyệt bằng mock API, đặt `REACT_APP_API_BASE_URL` thành địa chỉ server mock trước khi build. Kiểm tra đăng nhập sai, đăng nhập cư dân, mở trực tiếp trang admin, đăng xuất, mở lại trang hồ sơ và đăng nhập admin.

## Kết quả theo luồng

Toàn bộ Backend đạt **145/145 ca**, gồm **16 ca AUTH-05**, với **0 lỗi, 0 bỏ qua**. Chạy riêng bản cuối của ma trận AUTH-05 đạt **16/16 ca** [LOG].

| Hạng mục | Kiểm tra | Bằng chứng |
| --- | --- | --- |
| Đăng nhập và JWT | Đăng nhập hợp lệ trả đúng role. Mật khẩu sai bị từ chối. JWT sai chữ ký, hết hạn hoặc có role khác DB bị từ chối. JWT đang dùng mất quyền khi tài khoản bị vô hiệu. | `LoginHttpTests`, `AuthenticationSecurityRegressionTests`, `AccountAdministrationHttpTests` |
| Phiên trình duyệt | Đăng nhập điều hướng theo role. Sau đăng xuất, mở URL cần xác thực quay về trang đăng nhập. Ca HTTP dùng cookie phiên đăng ký xác nhận API hồ sơ vẫn yêu cầu JWT. | `AuthenticationSecurityRegressionTests`, [ảnh Chromium sau đăng xuất](evidence/auth-05-logout.png) [LOG] |
| Đăng ký, hồ sơ và OTP | Đăng ký theo email do RES quản lý. Dữ liệu role/resident ID từ request không thay đổi danh tính được cấp. Hồ sơ chính chủ và đổi/khôi phục mật khẩu có kiểm tra chéo, hết hạn và dùng lại mã. | `ResidentRegistrationHttpTests`, `RegistrationOtpTests`, `ResAuth02IntegrationTests`, `AccountProfileHttpTests` |
| Quyền admin RES/FEE/VEH/UTL | Ma trận gửi yêu cầu không đăng nhập, với token cư dân và với token admin tới danh sách cư dân/yêu cầu, loại phí/đợt thu/thống kê/thanh toán, xe/chỗ đỗ/hợp đồng đỗ và tiện ích. | `AuthenticationSecurityRegressionTests` |
| Quyền sở hữu RES/FEE | Yêu cầu cư dân, bill, invoice, payment và thông báo của hộ khác bị từ chối. Kiểm tra quyền căn hộ theo membership V3 và dữ liệu legacy. | `Res04HttpTests`, `Fee05IntegrationTests`, `AccountAdministrationHttpTests` |
| CORS và dữ liệu nhạy cảm | HTTP preflight cho origin và method đã cấu hình. Origin ngoài danh sách và method chưa cấu hình bị từ chối. Preflight thành công không cấp quyền API. Response tài khoản và log xác thực được kiểm tra với dữ liệu giả lập. | `AuthenticationSecurityRegressionTests`, `SensitiveAuthenticationLoggingTests`, `AccountProfileHttpTests` |

## Phạm vi xác nhận

- Frontend build thành công với cảnh báo sẵn có. Chromium smoke đạt với API giả lập. Ảnh chụp sau đăng xuất chỉ có form trống [LOG].
- Đã rà tệp AUTH-05 để loại thông tin xác thực khỏi các tệp bàn giao. Tệp cấu hình sandbox nằm trong thư mục local được Git bỏ qua [Git].
- Đăng xuất hiện xóa token trong trình duyệt. JWT đã cấp vẫn theo thời hạn và điều kiện thu hồi phía server. Khôi/Leader cần chốt chính sách nếu yêu cầu đăng xuất thu hồi JWT ngay.
- Docker MySQL 8.4, SMTP thật và callback thanh toán thật còn chờ nghiệm thu môi trường tương ứng.
- Sau khi AUTH-04 vào `main`, đồng bộ nền AUTH-05 theo quy trình nhóm rồi chạy lại suite trên mốc gửi PR.

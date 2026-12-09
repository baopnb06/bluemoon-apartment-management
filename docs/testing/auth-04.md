# Kiểm thử AUTH-04 · Hồ sơ và khôi phục mật khẩu

Yêu cầu nghiệp vụ theo [phân công AUTH-04](../assignments/13-phan-cong-khoi-auth.md) và [hợp đồng tích hợp AUTH–RES](../assignments/team-integration-contract.md#51-auth--res-đăng-ký-hồ-sơ-định-danh).

## Hồ sơ và xác thực

- `GET /api/user/profile` trả tên đăng nhập và hồ sơ cư dân từ `AccountPrincipal`. `PUT /api/user/profile` cho cư dân có liên kết định danh V3 đổi tên đăng nhập bằng mật khẩu hiện tại. Server kiểm tra cả tên tài khoản legacy và dùng ràng buộc V3 để xử lý tên trùng khi ghi đồng thời. Thông tin nhân khẩu và email tiếp tục do RES quản lý.
- `POST /api/user/change-password` yêu cầu mật khẩu hiện tại và áp dụng quy tắc mật khẩu của đăng ký. Route đổi mật khẩu cũ của admin dùng cùng kiểm tra.
- `POST /api/auth/forgot-password` nhận tên đăng nhập và luôn trả phản hồi chung cho yêu cầu hợp lệ. Mã chỉ gửi tới `residents.email` của tài khoản cư dân đang hoạt động có liên kết duy nhất. Tài khoản admin và liên kết legacy không xác định được chủ sở hữu cần xử lý ngoài luồng tự khôi phục này.
- `POST /api/auth/reset-password` nhận `username`, `otp` và `newPassword`. Mã có hiệu lực 5 phút, dùng một lần và cho tối đa 5 lần nhập sai. Giới hạn gửi lại là 60 giây và 3 lượt trong 15 phút theo địa chỉ nhận [MÃ NGUỒN]. Khi lưu mật khẩu, server đối chiếu lại tài khoản, liên kết cư dân, email và thông tin xác thực đã dùng lúc cấp mã.
- Mỗi JWT mang dấu xác thực HMAC gắn với ID tài khoản và hash mật khẩu hiện tại. Đổi tên đăng nhập, đổi mật khẩu hoặc đặt lại mật khẩu làm JWT đã cấp mất hiệu lực. JWT phát hành trước AUTH-04 thiếu dấu này nên người dùng cần đăng nhập lại một lần khi triển khai. Schema Flyway V1–V3 được giữ nguyên.

## Kiểm thử trên nhánh

Backend dùng MySQL Community 8.0.44 sandbox trên Windows, áp dụng Flyway V1–V3, tắt seed và bootstrap [LOG]. Cấu hình kết nối sandbox theo [README mục 8](../../README.md#8-database-demo-và-chạy-test-riêng), rồi chạy từ `Backend/`.

```powershell
.\mvnw.cmd -B '-Dtest=AccountProfileHttpTests,AccountAdministrationHttpTests,LoginHttpTests,SensitiveAuthenticationLoggingTests,ResidentRegistrationHttpTests,RegistrationOtpTests' test
```

Nhóm xác thực qua **35 ca**, gồm **6 ca AUTH-04** [LOG]. Các ca AUTH-04 chạy qua MockMvc với Spring Security và MySQL, bao phủ truy cập hồ sơ chéo, quyền sửa tên đăng nhập, mật khẩu hiện tại sai, mật khẩu mới yếu, phản hồi khôi phục chung, OTP hết hạn, nhập sai vượt giới hạn, dùng lại hoặc gửi yêu cầu đồng thời, thay đổi email sau khi cấp mã và JWT bị thu hồi.

Chạy toàn bộ Backend bằng `.\mvnw.cmd -B test`. Kết quả cuối **129 ca PASS, 0 lỗi, 0 bỏ qua** [LOG].

Từ `FrontEnd/`, `npm.cmd run build` thành công với cảnh báo có sẵn [LOG]. Kiểm tra bản build bằng jsdom và API giả lập trên `/user/profile-user` và `/auth/forgot-password` xác nhận giao diện tải hồ sơ, đổi tên đăng nhập, hiển thị lỗi mật khẩu/OTP, về trang đăng nhập và xóa token trong trình duyệt sau thay đổi thành công hoặc khi API hồ sơ trả 401 [LOG].

## Phạm vi nghiệm thu

SMTP dùng mail giả lập trong kiểm thử. Gửi mail thật và Docker MySQL 8.4 còn chờ kiểm tra. Trạng thái OTP và giới hạn gửi nằm trong bộ nhớ của tiến trình Backend, phù hợp với triển khai một instance.

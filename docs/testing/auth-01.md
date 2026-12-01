# Kiểm thử AUTH-01 · Đăng nhập

Ngày 01/12/2026. Phạm vi theo [issue #5](https://github.com/baopnb06/bluemoon-apartment-management/issues/5) và [phân công AUTH-01](../assignments/13-phan-cong-khoi-auth.md#auth-01--fix-invalid-login-http-500). Thay đổi được gửi qua [PR #27](https://github.com/baopnb06/bluemoon-apartment-management/pull/27).

## Backend

Từ `Backend/`, chạy Maven Wrapper với JDK 21, biên dịch target Java 17 [LOG].

```powershell
.\mvnw.cmd -B '-Dtest=LoginHttpTests,SensitiveAuthenticationLoggingTests' test
```

Kết quả cuối theo Maven Surefire là **13 ca PASS, 0 lỗi, 0 bỏ qua** [LOG]. `LoginHttpTests` dùng MockMvc, Spring Security với tài khoản thử in-memory và JWT ký bằng khóa sinh trong lúc chạy. Test JWT gọi filter và kiểm tra security context.

| Tình huống | Kết quả [LOG] |
| --- | --- |
| Admin và cư dân đăng nhập đúng | HTTP 200. Xác minh được chữ ký, username và role tương ứng. |
| Sai mật khẩu, username không tồn tại, tài khoản bị vô hiệu hóa | HTTP 401, cùng thông báo chung. |
| JSON hỏng, body rỗng dạng `{}`, thiếu mật khẩu hoặc username toàn khoảng trắng | HTTP 400. |
| Dịch vụ xác thực lỗi | HTTP 500. Phản hồi dùng thông báo chung. |
| JWT sai định dạng hoặc hết hạn | Filter không cấp xác thực. |
| Log xác thực và gửi lại OTP | Test kiểm tra log không ghi token, thông tin parser, session ID hoặc email thử. |

## Frontend

Từ `FrontEnd/`, chạy `npm.cmd ci` và `npm.cmd run build` với Node 24.13.1, npm 11.8.0 [LOG]. Build thành công với cảnh báo lint sẵn có. Kiểm tra bản build bằng jsdom với API giả lập cho thấy 401 hiển thị lỗi và không lưu JWT, 500 không hiển thị chi tiết nội bộ, 200 lưu token và chuyển admin đến dashboard [LOG].

## Giới hạn

Phiên này chưa chạy toàn bộ ứng dụng với MySQL Docker hoặc trình duyệt thật. Kết quả ở trên dựa trên kiểm thử MVC, filter và giao diện dùng phản hồi API giả lập. Dữ liệu kiểm thử là fixture.

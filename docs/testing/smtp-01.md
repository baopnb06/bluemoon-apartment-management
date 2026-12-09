# SMTP-01 — OTP đăng ký và khôi phục mật khẩu

Phạm vi kiểm thử trên nhánh `feature/v1.1.0-enhancements`, HEAD `cc196e1`. SMTP qua Gmail thật **BLOCKED**. Cấu hình local hiện có là dữ liệu mẫu. Chưa kết nối Gmail, nhận thư hoặc xác minh bằng mã từ hộp thư thật.

## Luồng xử lý

- AUTH-02 chuẩn hóa email người dùng nhập để tra đúng một hồ sơ đủ điều kiện. Mã được gửi đến giá trị `residents.email` của hồ sơ, sau đó hệ thống kiểm tra lại hồ sơ trước khi tạo tài khoản `USER`.
- AUTH-04 nhận username, tìm tài khoản cư dân đang hoạt động và lấy email từ hồ sơ được liên kết. Khi đổi mật khẩu, hệ thống kiểm tra lại tài khoản, email và dấu vân tay thông tin xác thực. Mật khẩu mới làm JWT cũ không còn hợp lệ.
- Hai luồng dùng OTP hiện có. Mã có sáu chữ số, hiệu lực 5 phút, dùng một lần, tối đa 5 lần nhập sai. Giới hạn gửi được tính theo địa chỉ và mục đích, cách ít nhất 60 giây và tối đa 3 lần trong 15 phút.
- Gmail dùng `smtp.gmail.com:587` với SMTP AUTH, STARTTLS bắt buộc, xác thực tên máy chủ và timeout kết nối/đọc/ghi. Địa chỉ người gửi lấy từ `MAIL_USERNAME`. File mẫu để trống username và password. [Cấu hình Gmail](../../README.md#gmail-smtp-cho-đăng-ký-và-khôi-phục-mật-khẩu)

## Phản hồi lỗi và bảo mật

| Tình huống | Kết quả mong đợi |
|---|---|
| Thiếu cấu hình hoặc hàng đợi đầy | API trả `503` trước khi chạy tác vụ gửi, độc lập với điều kiện tài khoản hoặc hồ sơ. UI báo dịch vụ gửi mã tạm thời không khả dụng. |
| Yêu cầu đã được tiếp nhận | API trả `202`. Khôi phục trả `accepted: true` để biểu thị tiếp nhận. Người dùng được hướng dẫn kiểm tra hộp thư đã đăng ký nếu đủ điều kiện. |
| SMTP báo lỗi xác thực hoặc gửi sau khi tiếp nhận | Log vận hành phân biệt nhóm lỗi. Log không chứa nội dung exception của provider, địa chỉ email, mật khẩu hoặc OTP. Mã mới chỉ được lưu để xác minh sau khi hàm gửi trả về thành công. |
| Hồ sơ không đủ điều kiện hoặc tài khoản không tồn tại | Phản hồi tiếp nhận giống hồ sơ đủ điều kiện. Việc xử lý bất đồng bộ tránh tiết lộ trạng thái của hồ sơ qua lỗi gửi riêng từng người nhận. |

## Kiểm thử tự động

- `npm.cmd run build` **PASS**, còn cảnh báo ESLint hiện có. Frontend có xử lý riêng phản hồi `503` trong đăng ký, gửi lại và khôi phục.
- Surefire ở lượt chạy lại trên schema MySQL 8.4.13 mới ghi **159/159 PASS** qua 34 suite, 0 lỗi và 0 bỏ qua. Flyway xác nhận V1–V3 đều thành công. Lượt đầu gặp lỗi kết nối khi khởi tạo một Spring context. Số liệu lượt chạy lại lấy trực tiếp từ XML Surefire vì PowerShell ghi dòng thông báo JVM trên stderr thành `NativeCommandError`.
- Các ca trọng tâm **25/25 PASS** trên MySQL 8.4.13 riêng. Gồm `OtpMailDeliveryTests` 3, `RegistrationOtpTests` 5, `ResidentRegistrationHttpTests` 7, `AccountProfileHttpTests` 7, `ResAuth02IntegrationTests` 1 và `SensitiveAuthenticationLoggingTests` 2.
- Các ca AUTH-02/AUTH-04 dùng mail stub hoặc lỗi SMTP do test tạo ra. Đã xác minh đích nhận theo hồ sơ, hạn mã, giới hạn gửi/nhập, dùng một lần, JWT cũ trả `401` sau đổi mật khẩu và JWT mới dùng được. Khi gửi lỗi, mã mới không kích hoạt. Khôi phục thất bại giữ nguyên mật khẩu và JWT hiện tại.

Để chạy riêng các ca trên, nạp cấu hình MySQL sandbox theo README rồi chạy trong `Backend/`.

```powershell
.\mvnw.cmd '-Dtest=OtpMailDeliveryTests,RegistrationOtpTests,ResidentRegistrationHttpTests,AccountProfileHttpTests,ResAuth02IntegrationTests,SensitiveAuthenticationLoggingTests' test
```

## Nghiệm thu với hộp thư thật

1. Điền Gmail và App Password trực tiếp vào `Backend/.env.local` trên máy của người vận hành. Khởi động lại Backend với MySQL riêng. [Thiết lập cấu hình local](../../README.md#gmail-smtp-cho-đăng-ký-và-khôi-phục-mật-khẩu)
2. Tạo hồ sơ cư dân chưa liên kết với hộp thư thử được phép sử dụng. Đăng ký, nhận thư, xác minh bằng mã trong thư và đăng nhập bằng tài khoản mới.
3. Giữ một phiên đăng nhập cũ, yêu cầu khôi phục theo username, nhận thư, đổi mật khẩu bằng OTP rồi xác nhận phiên cũ bị từ chối. Kiểm tra lần dùng lại mã thất bại và đăng nhập mới thành công.
4. Chỉ ghi **PASS** sau khi cả hai lượt thư đã đến hộp thư và mã đã xác minh thành công. Bằng chứng chỉ ghi thời điểm, luồng và kết quả đã che thông tin nhận dạng. Không đưa OTP, JWT hay thông tin cấu hình vào tài liệu.

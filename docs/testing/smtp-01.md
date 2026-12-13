# SMTP-01 — OTP đăng ký và khôi phục mật khẩu

## Kiểm tra lại với cấu hình Gmail thật

Kiểm tra trên `feature/v1.1.0-enhancements`, HEAD `05657a6`. JDK bắt tay STARTTLS với `smtp.gmail.com:587` qua TLS 1.3, xác thực chứng chỉ theo tên máy chủ và nhận mã SMTP `235`. Cả giá trị App Password theo định dạng đã lưu lẫn dạng bỏ khoảng trắng đều được Gmail chấp nhận. `start-local.ps1` nạp các giá trị vào môi trường của Backend. Không cần sửa launcher hoặc hạ yêu cầu kiểm tra TLS.

**Nguyên nhân cho địa chỉ Gmail đã cấu hình.** Truy vấn chỉ đọc trên MySQL local cho thấy `residents.email` có **0** hồ sơ trùng địa chỉ này. Nếu dùng địa chỉ đó để đăng ký, API vẫn tiếp nhận yêu cầu với `202` theo chính sách bảo vệ danh tính, nhưng không đưa thư vào luồng gửi vì hồ sơ không đủ điều kiện. Địa chỉ người gửi SMTP và địa chỉ cư dân là hai cấu hình độc lập. Kết quả này áp dụng cho địa chỉ đã đối chiếu. Nếu lần đăng ký ban đầu dùng hộp thư khác, cần kiểm tra riêng hồ sơ đó.

Đã tạo một hồ sơ QA đủ điều kiện với hộp thư đã cấu hình trên `bm_smtp_complete`, database MySQL chạy riêng ở cổng `33402`. Backend QA dùng cổng `19092`, Frontend dùng `http://localhost:3000`. Database chính không bị sửa. Người giữ hộp thư nhập mã nhận được trực tiếp trên UI.

Hai màn hình nhập mã dùng chung bộ đếm gửi lại 60 giây và khóa các thao tác trong lúc request đang chờ. Khôi phục có nút gửi lại ngay trên màn nhập mã. Chrome với production bundle và Backend thật xác nhận cả hai luồng nhận `202`, nút gửi lại bị khóa và đếm ngược, API từ chối mã không hợp lệ bằng `400` và UI hiển thị lỗi. Hai ca Chrome này dùng đối tượng không có hồ sơ để tránh phát thư rác và chưa được tính là nghiệm thu gửi thư.

Regression Authentication **57/57 PASS** theo Surefire trên MySQL 8.4.13 riêng, gồm đăng nhập, quản trị tài khoản, AUTH-05, xác minh/khôi phục và thu hồi JWT sau đổi mật khẩu. Các ca hết hạn, giới hạn gửi/nhập và dùng một lần tiếp tục đạt. Lượt đóng gói đồng thời với Backend QA báo lỗi đổi tên JAR trên Windows. Đã đóng gói lại thành công, khởi động QA từ bản JAR tách riêng và xác nhận `202` cho đăng ký/gửi lại, `400` cho mã không hợp lệ ở cả hai luồng. Frontend production build **PASS** với cảnh báo ESLint hiện có. Kiểm thử launcher xác nhận tiến trình con nhận nguyên vẹn biến SMTP từ file local.

**Trạng thái nghiệm thu OTP qua Gmail: BLOCKED** cho đến khi người giữ hộp thư nhận hai thư và dùng mã hoàn tất đăng ký lẫn khôi phục. Xác thực SMTP `235` chỉ xác nhận kết nối và tài khoản gửi.

## Mốc triển khai SMTP-01

Lượt triển khai ban đầu được kiểm thử tại `cc196e1` khi cấu hình local còn là dữ liệu mẫu. Nghiệm thu hộp thư thật lúc đó ở trạng thái BLOCKED.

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

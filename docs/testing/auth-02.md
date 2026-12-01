# Kiểm thử AUTH-02 · Đăng ký tài khoản cư dân

Ngày 01/12/2026. Phạm vi theo [issue #14](https://github.com/baopnb06/bluemoon-apartment-management/issues/14) và [hợp đồng AUTH ↔ RES](../assignments/team-integration-contract.md#51-auth--res-đăng-ký-hồ-sơ-định-danh) đã được Leader chốt [NGƯỜI DÙNG BÁO].

## Luồng API

| API | Kết quả |
| --- | --- |
| `POST /api/auth/register` | Nhận `name`, `email`, `password`. Tạo phiên đăng ký và trả 202 với thông báo chung cho hồ sơ đủ hoặc thiếu điều kiện. Input sai định dạng trả 400. |
| `POST /api/auth/resend-otp` | Đưa yêu cầu gửi vào hàng đợi và trả 202 với thông báo chung. Server chỉ gửi tới email từ hồ sơ V3 còn hợp lệ, cách lần gửi trước ít nhất 60 giây, tối đa 3 lần trong cửa sổ 15 phút theo email. Budget tính cả yêu cầu gửi gặp lỗi SMTP. |
| `POST /api/auth/verify-otp` | Nhận `otp`. Mã hết hạn sau 5 phút, tối đa 5 lần nhập sai cho mỗi mã và chỉ dùng thành công một lần. HTTP 200 khi đã tạo `ROLE_USER`. Mã sai, hồ sơ đổi, username trùng hoặc tài khoản đã liên kết dùng chung phản hồi 400. |

Khi hoàn tất, transaction khóa bản ghi cư dân, kiểm tra lại địa chỉ email và liên kết, kể cả các tài khoản legacy. Unique key `registered_name` và `verified_resident_id` của V3 xử lý xung đột ghi đồng thời. AUTH-02 chỉ ghi vào `users`. Phiên lưu hash mật khẩu và challenge OTP ở server. Hàng đợi và bộ đếm gửi dùng bộ nhớ của tiến trình ứng dụng.

## Môi trường và lệnh

Sandbox MySQL 8.0.44 chạy riêng trên Windows, từ schema trống. Flyway áp V1–V3, Hibernate validate và tắt demo/bootstrap [LOG]. Maven Wrapper chạy trên JDK 21 và biên dịch target Java 17. Các test HTTP dùng Spring Boot, MockMvc và tài khoản fixture. Mail sender và đồng hồ được giả lập.

Từ `Backend/`, sau khi đặt biến kết nối và JWT trỏ tới sandbox theo [README](../../README.md):

```powershell
.\mvnw.cmd -B test
```

Kết quả cuối Maven Surefire là **47 ca PASS, 0 lỗi, 0 bỏ qua**, gồm 6 ca tích hợp HTTP AUTH-02 và 5 ca riêng cho OTP [LOG].

| Tình huống | Bằng chứng kiểm thử |
| --- | --- |
| Đăng ký với email khác hoa/thường và có khoảng trắng | Gửi đúng email lưu trong DB. Tạo một tài khoản active, `ROLE_USER`, hash kiểm được và cột identity do V3 sinh. Hồ sơ cư dân giữ nguyên. |
| Request gửi thêm role, resident ID và địa chỉ nhận OTP | Tài khoản dùng role và resident ID từ server. Mail chỉ tới địa chỉ của hồ sơ. |
| Hồ sơ không tồn tại, thiếu email, nhiều hồ sơ trùng sau chuẩn hóa, hồ sơ admin hoặc đã liên kết legacy | Phản hồi chung, không tạo tài khoản mới. Trường hợp đã liên kết legacy được kiểm thử cả khi tài khoản đã vô hiệu. |
| Email hồ sơ đổi hoặc có tài khoản mới sau khi đã cấp mã | Mã cũ không tạo tài khoản. Email cũ không nhận mã gửi lại. |
| Hai phiên hoàn tất đồng thời cho cùng cư dân hoặc cùng username | Một phiên thành công và một phiên bị từ chối. DB có đúng một tài khoản từ mỗi cuộc đua. |
| Hết hạn, dùng lại, mã sai, gửi lại trước 60 giây và giới hạn gửi | Test OTP dùng đồng hồ giả lập để kiểm tra các mốc. Test hai yêu cầu xác minh đồng thời chỉ tiêu thụ mã một lần. |
| Log | Test xác nhận OTP và mật khẩu fixture không xuất hiện trong output luồng đăng ký. |

Từ `FrontEnd/`, chạy `npm.cmd run build` [LOG]. Build thành công với cảnh báo lint có sẵn. Kiểm tra bản build bằng jsdom cùng API giả lập đã qua các bước gửi đúng ba trường đăng ký, hiển thị hướng dẫn chung, khóa nút gửi lại trong thời gian chờ và chuyển về trang đăng nhập khi xác minh thành công [LOG].

## Giới hạn

Chưa kiểm thử gửi email qua SMTP thật hoặc triển khai nhiều instance. Test DB dùng MySQL 8.0.44 đã cài local. Chưa chạy lại trên image Docker 8.4 mặc định của repo.

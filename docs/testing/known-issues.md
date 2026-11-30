# G01.01.11 — Known issues

Các mục dưới đây là đề xuất GitHub Issue. Chưa tạo issue ngoài workspace.

| ID | Tiêu đề đề xuất | Bằng chứng và ảnh hưởng | Tiêu chí sửa |
|---|---|---|---|
| KI-01 | Trả HTTP 401 khi thông tin đăng nhập không hợp lệ | **Xác nhận runtime.** `POST /api/auth/login` trả HTTP 500 khi gửi credential sai. `GlobalExceptionHandler` hiện ánh xạ `RuntimeException` sang 500 và ghép nội dung exception vào response. Login đúng trả 200 trong cùng lần chạy. | Credential sai trả 401 và thông báo chung cho client. Lỗi server thực sự tiếp tục trả 5xx. Thêm regression test cho cả hai. |
| KI-02 | Loại bỏ password và JWT khỏi log | **Đã khắc phục trong G01.01.12.** Loại raw auth payload, JWT, Bearer header, OTP, session ID và email khỏi các điểm log xác nhận. Chrome headless kiểm tra 28 console events sau login đúng/sai, đọc API và logout. | Duy trì regression cho log auth và tránh ghi raw request/response. |
| KI-03 | Đồng bộ API thông báo của navbar với Backend | **Xác nhận runtime.** Dashboard render nhưng `GET /api/notifications/check` trả HTTP 404 sau khi login. Navbar gọi route này, còn Backend hiện có `GET /api/admin/notifications/manual` với mục đích khác. | Thống nhất API và quyền truy cập, kiểm tra response và trạng thái rỗng trên Dashboard, tránh request 404. |
| KI-04 | Rà soát DTO và phân quyền các endpoint Backend cũ | **Khảo sát source.** `GET /admin/home` trả trực tiếp `List<User>`, entity có `getPassword()` và không có annotation loại trường này. `GET /api/residents/admin/filter` trả thông tin liên hệ và rơi vào rule `authenticated()` thay vì prefix `/api/admin/**`. Smoke chỉ dùng admin và không thu thập payload từ `/admin/home`. | Dùng DTO loại trường nhạy cảm, xác định quyền cần thiết cho cả hai endpoint và bổ sung regression test theo role. |
| KI-05 | Giảm cảnh báo lint Frontend | **Xác nhận build.** `npm run build` exit 0 và báo 123 dòng chẩn đoán ESLint, gồm biến và import chưa dùng. | Dọn cảnh báo theo module và giữ production build chạy thành công. |
| KI-06 | Rà soát OTP và password recovery | **Khảo sát source.** `OTPService` dùng `Random` và key đọc/ghi cho bộ đếm gửi OTP chưa nhất quán. Chưa xác minh SMTP hoặc giới hạn thử OTP trong môi trường chạy. | Dùng randomness phù hợp cho OTP, thống nhất key, kiểm soát lượt gửi/xác minh, rà scope OTP và thêm test TTL/rate limit. |
| KI-07 | Tách chính sách bảo mật local và production | **Khảo sát source.** CORS allowlist chứa origin local và origin ngoài local. JWT nằm trong localStorage và logout phía client. Flow OTP dùng session, cookie secure mặc định false và CSRF đang tắt. | Cấu hình origin theo môi trường, bật HTTPS/cookie secure và xác minh CSRF cho session flow. Định nghĩa expiry và thu hồi JWT theo yêu cầu. |
| KI-08 | Lập kế hoạch nâng cấp dependency bảo mật | **Đối chiếu advisory.** Có version match đối với Spring Security, Tomcat, Spring Boot SMTP và một số tooling CRA. Full advisory scan còn thiếu. | Chạy SCA có thẩm quyền trên SBOM hoặc inventory được phép chia sẻ, xử lý runtime trước production và kiểm thử tương thích toolchain. |


SMTP chưa có thông tin xác thực thật theo mô tả môi trường. Tác vụ này không gọi OTP, reset password hay gửi thư.


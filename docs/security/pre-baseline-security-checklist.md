# G01.01.12 — Pre-baseline security checklist

## Trước khi tạo commit đầu tiên

- [ ] Người phụ trách Git chọn các file baseline, cập nhật nội dung bốn mục intent-to-add và kiểm tra lại `git diff --cached --stat`, `git ls-files --stage` và `git ls-files -ci --exclude-standard` trước khi commit. Tại thời điểm review, Git có 0 commit và bốn blob rỗng trong index. Tác vụ QA không thay đổi index.
- [x] Các đường dẫn môi trường local được ignore. Ba `.env.example`, source, docs, lockfile và Maven Wrapper hiện có đều đủ điều kiện đưa vào Git.
- [x] Quét text trong candidate Git, kiểm tra Git index và phân loại các kết quả khớp. Tập bằng chứng chỉ lưu đường dẫn, số dòng và loại phát hiện.
- [x] Rà soát các log xác thực, OTP, request/response được xác nhận chứa credential hoặc PII. Chỉ ghi HTTP status và thông báo theo thao tác nếu cần chẩn đoán.
- [x] Không gửi source, lockfile hay credentials ra dịch vụ scan. Không đổi mật khẩu, JWT key, dependency, database volume hoặc Git history.
- [ ] Chạy lại secret scan trên index đúng trước khi commit. Nếu phát hiện secret hoạt động, cô lập file/commit liên quan và yêu cầu chủ sở hữu phê duyệt thu hồi hoặc xoay vòng. Sau khi xoay vòng, cập nhật cấu hình local/production và kiểm tra lại nơi secret từng xuất hiện.

## Local development

- Dùng bản sao `.env.example` theo hướng dẫn startup. Giá trị cần thiết nằm ngoài Git. Chỉ chạy dev servers với dữ liệu local và bind loopback. Database Compose đã bind loopback.
- Giữ Docker volume hiện có. Với smoke QA và Spring Boot context test chỉ đọc trên DB local, dùng schema đã đồng bộ Flyway, JDBC session chỉ đọc, `ADMIN_BOOTSTRAP_ENABLED=false` và `DEMO_SEED_APARTMENTS=false`. Hibernate dùng `ddl-auto=validate` và SQL init tắt theo cấu hình ứng dụng.
- Chỉ sử dụng profile trình duyệt tạm cho xác minh log. Bằng chứng ghi nhận trạng thái, số lượng và kiểm tra có/không. Tránh export HAR, nội dung storage hoặc raw console.

## Trước production deployment

- [ ] Ưu tiên các issue authorization/DTO và password recovery. Thêm test theo role và theo đối tượng dữ liệu.
- [ ] Deploy qua HTTPS, chỉ cho phép CORS từ origin đã phê duyệt, đặt `COOKIE_SECURE=true` với session flow và xác nhận `SameSite`, `HttpOnly` cùng CSRF policy phù hợp.
- [ ] Cấp JWT signing key và DB credential qua secret store. Chỉ bật admin bootstrap trong lần cấp tài khoản được kiểm soát. Xác định thời hạn JWT, xử lý thu hồi và hành vi logout production.
- [ ] Đối chiếu toàn bộ dependency và image với advisory cập nhật bằng công cụ được nhóm phê duyệt. Cập nhật runtime lên bản được hỗ trợ, kiểm thử lại migration, auth, build và SMTP trước khi mở dịch vụ.
- [ ] Triển khai static production build, giữ CRA dev server ngoài đường truy cập production.

Xem [security review](security-review-report.md) và [dependency audit](dependency-audit.md).


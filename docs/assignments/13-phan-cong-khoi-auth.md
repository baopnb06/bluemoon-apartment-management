# Phân công Khôi — Authentication & Account Management

Dự án BlueMoon | Epic #1 | Assignee: nguyenhongkhoi

## 1. Kế hoạch

| Mã | Sprint | Deadline (2026) | Priority | SP | Branch |
|---|---|---|---|---|---|---|
| AUTH-01 | 1 | 01/12 | P0 | 2 | fix/5-invalid-login (Issue #5 đã có) |
| AUTH-02 | 1 | 03/12 | P0 | 5 | feature/auth-02-registration |
| AUTH-03 | 1 | 04/12 | P0 | 3 | feature/auth-03-accounts |
| AUTH-04 | 2 | 06/12 | P1 | 5 | feature/auth-04-profile |
| AUTH-05 | 2 | 08/12 | P0 | 3 | test/auth-05-security |

Mốc thời gian và SP là đề xuất, điều chỉnh theo tiến độ thực tế. Sprint 1: 30/11–04/12; Sprint 2: 05–09/12. Không tạo lại AUTH-01. Issue chưa bắt đầu đặt Ready (nếu đủ phụ thuộc) hoặc Backlog; chỉ Issue đang làm đặt In Progress.

## 2. Điều kiện chung

Đọc README, docs/design/database-contract.md và source hiện tại. Đồng bộ origin/main vào branch đang làm sau khi lưu thay đổi. MySQL Docker riêng, Flyway V3, Hibernate validate. Không sửa migration đã áp dụng, không reset DB chính, không commit secret. Mỗi Issue có PR riêng, liên kết Issue thực tế, reviewer Leader, báo cáo docs/testing/auth-XX.md. Kiểm thử trên DB riêng ưu tiên MySQL 8.4, chạy Maven test và frontend build nếu thay đổi UI. Không ghi kết quả PASS nếu chưa chạy.

## 3. Issue descriptions (copy vào GitHub)

### AUTH-01 — Fix invalid login HTTP 500

Issue #5 đã có; kiểm tra tiến độ trước khi tiếp tục.
- [ ] Đăng nhập hợp lệ nhận JWT theo contract hiện tại.
- [ ] Sai tài khoản/mật khẩu trả 401 hoặc mã 4xx đã thống nhất, không 500, thông báo chung không tiết lộ tài khoản tồn tại.
- [ ] Input không hợp lệ trả 400; tài khoản vô hiệu hóa không được đăng nhập.
- [ ] Frontend hiển thị lỗi và không lưu token khi thất bại.
- [ ] Regression đăng nhập admin/cư dân, token sai/hết hạn; báo cáo thực tế.

### [AUTH-02] Implement resident registration and identity verification

Leader chốt dùng [email trong hồ sơ cư dân V3](team-integration-contract.md#51-auth--res-đăng-ký-hồ-sơ-định-danh) do ban quản lý khai báo. Tra email chuẩn hóa và yêu cầu đúng một hồ sơ chưa có tài khoản, kể cả legacy. OTP chỉ gửi tới địa chỉ từ DB. Mọi trường hợp hồ sơ không đủ điều kiện trả thông báo chung kèm hướng dẫn liên hệ ban quản lý. Hoàng Anh sở hữu dữ liệu hồ sơ. AUTH-02 chỉ tạo tài khoản và không ghi vào `residents`.

- [ ] Đăng ký tài khoản cư dân từ danh tính đã được xác minh theo nghiệp vụ hiện tại; không cho tự gán ADMIN hoặc chiếm danh tính người khác.
- [ ] Đọc contract V3: identity_enforced, registered_name, verified_resident_id; kiểm tra cả tài khoản legacy, không tự động gán danh tính chưa xác minh.
- [ ] Chặn trùng username và liên kết resident; xử lý concurrent registration và lỗi constraint an toàn.
- [ ] Mật khẩu hash bằng PasswordEncoder hiện có; DTO không trả password/hash/OTP.
- [ ] Bắt buộc OTP đăng ký gắn với hồ sơ và email, hết hạn sau 5 phút, dùng một lần, tối đa 5 lần nhập sai. Gửi lại cách ít nhất 60 giây và giới hạn tần suất tổng. Dùng mail giả lập khi test thiếu SMTP. Môi trường thật vẫn yêu cầu OTP.
- [ ] UI đăng ký, validation và thông báo lỗi; test thành công, trùng, giả mạo, role injection, concurrent.
- [ ] Phối hợp Hoàng Anh về nguồn resident và quy tắc xác minh; không tự sửa module nhân khẩu.

Deliverable: API, UI, tests, docs/testing/auth-02.md. AUTH-01 là điều kiện trước. Nguồn danh tính đã được Leader chốt, không cần chờ RES-01. Hoàn tất bằng transaction kiểm tra lại hồ sơ, email, username và liên kết tài khoản trước khi tạo `ROLE_USER`.

### [AUTH-03] Implement account administration and role-based authorization

- [ ] Admin xem/tìm kiếm danh sách tài khoản, xem trạng thái, kích hoạt/vô hiệu hóa theo nghiệp vụ.
- [ ] Kiểm tra quyền ở Backend, không chỉ ẩn menu Frontend; cư dân không truy cập admin API hoặc dữ liệu cư dân khác.
- [ ] Quản lý role theo chính sách đã thống nhất; không tự nâng quyền, không vô hiệu hóa admin cuối cùng; không xóa cứng lịch sử tài khoản.
- [ ] Token của tài khoản bị vô hiệu hóa không tiếp tục cấp quyền; kiểm thử thực tế cơ chế hiện có và sửa phù hợp.
- [ ] UI quản trị, DTO an toàn, validation, test 401/403 theo contract.

Deliverable: API, UI, tests, docs/testing/auth-03.md. Depends on AUTH-02; không sửa routes của module khác ngoài phần tích hợp cần thiết.

### [AUTH-04] Implement account profile and password recovery

- [ ] Cư dân xem hồ sơ của chính mình; cập nhật trường tài khoản được phép, không sửa trực tiếp thông tin nhân khẩu cần duyệt (phối hợp RES).
- [ ] Đổi mật khẩu yêu cầu mật khẩu hiện tại; kiểm tra mật khẩu mới và hash đúng.
- [ ] Quên mật khẩu theo cơ chế email/OTP hoặc token hiện có, hết hạn, một lần, giới hạn thử; phản hồi không làm lộ tài khoản tồn tại.
- [ ] Sau đặt lại mật khẩu, xử lý phiên/token cũ theo chính sách bảo mật thống nhất và kiểm thử.
- [ ] Không gửi hoặc log mật khẩu, OTP hay token. SMTP thật chưa có thì test mail giả lập và ghi rõ chưa nghiệm thu gửi mail thật.
- [ ] UI hồ sơ, đổi/quên mật khẩu; test truy cập chéo, token hết hạn, dùng lại, mật khẩu sai.

Deliverable: API, UI, tests, docs/testing/auth-04.md. Depends on AUTH-02/03.

### [AUTH-05] Security regression and integration testing

- [ ] Kiểm thử login/logout, registration, admin/user, JWT sai/hết hạn, tài khoản disabled, truy cập chéo và role injection.
- [ ] Kiểm tra các API của RES/FEE/VEH/UTL đã merge: quyền admin và quyền sở hữu dữ liệu cư dân theo contract từng module.
- [ ] Kiểm tra không trả hash/secret/OTP; không commit credential; kiểm tra CORS theo origin cấu hình.
- [ ] Báo lỗi phát hiện cho chủ module, không tự sửa diện rộng; regression sau fix.
- [ ] Báo cáo môi trường, lệnh, số test, PASS/FAIL, hạn chế và ảnh minh chứng đã che dữ liệu nhạy cảm.

Deliverable: tests, docs/testing/auth-05.md. Depends on các module đã tích hợp.

## 4. Workflow

Mỗi Issue bắt đầu từ main mới nhất sau khi PR tiền nhiệm đã merge (nếu phụ thuộc). Không commit trực tiếp main. Kiểm tra git status, git diff --cached --stat và nội dung staged; PR base main, reviewer Leader, ghi Closes #<issue thực tế>. Chuyển In Review, Testing, Done sau review và merge. Cập nhật comment mỗi ngày: Done / Next / Blockers / Evidence.

## 5. Prompt Coding Agent dùng cho từng Issue

Đọc README, database contract V3, source Auth/Security/User/Resident hiện có và acceptance criteria của Issue đang thực hiện trong tài liệu này. Triển khai đúng phạm vi Issue từ Backend đến Frontend, tái sử dụng kiến trúc hiện tại. Không thay đổi schema/migration, không tự sửa module khác; báo blocker nếu cần thay đổi chung. Kiểm thử API, UI, phân quyền, regression và các tình huống lỗi đã nêu. Dùng DB thử riêng, không reset DB chính. Ghi báo cáo docs/testing/auth-XX.md với kết quả thực tế. Không commit, push hoặc merge. Không triển khai Issue tiếp theo trong cùng PR.

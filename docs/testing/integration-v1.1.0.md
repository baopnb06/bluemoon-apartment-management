# Kiểm thử tích hợp BlueMoon v1.1.0

Ngày kiểm thử **10/12/2026**. Nhánh đích `feature/v1.1.0-enhancements` ở `90b80cb` trước khi tích hợp `origin/fix-frontend` ở `c7e4f77`. Khi bắt đầu, Git đã có `MERGE_HEAD` và đúng một tệp chưa giải quyết là `AdminFeePayments.jsx`.

## Giải quyết xung đột và lỗi liên module

- Màn thu phí kết hợp thao tác chuyển từ khoản thu sang hóa đơn hoặc thanh toán, định dạng VND và sao chép mã biên nhận của Hiếu với tra cứu nội dung `BMHD…`, ngày thanh toán thực tế, tham chiếu ngân hàng và hộp thoại xác nhận VietQR.
- Khoản bắt buộc chưa lập hóa đơn từng có thể hiện nút ghi nhận trực tiếp. Danh sách khoản thu hiện dùng cùng điều kiện với Payment Service để chỉ hiện nút cho khoản tự nguyện đủ điều kiện. Khoản đóng góp mở vẫn có thể nhận nhiều lần. Khi chuyển sang một khoản tự nguyện mới, form xóa thông tin người nộp và chuyển khoản của giao dịch trước.
- Các tab khoản thu, hóa đơn và thanh toán làm mới dữ liệu khi được mở. Chrome kiểm tra hóa đơn vừa phát hành xuất hiện trong màn thu tiền, rồi khoản thu hiển thị đã thanh toán sau khi quay lại tab. Ô tìm hộ cũng xóa nhãn đã chọn khi bộ lọc được đặt lại.

## Kết quả

| Phạm vi | Kết quả | Kiểm tra đã thực hiện |
| --- | --- | --- |
| Maven | **165/165 PASS** | Toàn bộ Surefire trên MySQL 8.4.13, không có lỗi hoặc ca bỏ qua. Lượt `verify` đầu hoàn tất test, sau đó gặp lỗi đổi tên JAR tại bước `repackage` trên Windows. Đóng gói lại thành công ở thư mục QA riêng và dùng JAR đó chạy kiểm thử trực tiếp. |
| Frontend production | **PASS** | `npm.cmd run build` tạo bundle production. ESLint vẫn có cảnh báo, chủ yếu về mã không dùng và dependencies của hook. |
| API và MySQL | **17/17 nhóm PASS** | Căn hộ và phòng, hộ và thành viên, phương tiện, hợp đồng và phí gửi xe, điện/nước/Internet, đợt thu bắt buộc, đóng góp tự nguyện, UC004, hóa đơn, thông báo, yêu cầu cư dân, phân quyền và báo cáo. Đối chiếu kết quả với SQL trên schema QA. |
| Chrome | **43/43 ca sau kiểm tra lại** | 37 ca đạt trong lượt tổng hợp, 1 ca chuỗi thu tiền mặt đạt khi kiểm tra lại và 5 ca VietQR đạt trong lượt cuối. Hai bộ chọn kiểm thử ban đầu phải cập nhật để đọc nhãn Chakra và giới hạn nút theo tab đang hiển thị. |
| SMTP và OTP | **PASS với SMTP cục bộ** | Từ Chrome, đăng ký và yêu cầu khôi phục đều nhận mã qua SMTP QA. Đã kiểm nút gửi lại đếm ngược, mã sai bị từ chối, mã đúng tạo tài khoản và đổi mật khẩu. Sau khi khôi phục, mật khẩu cũ nhận 401, mật khẩu mới đăng nhập được. |
| Thanh toán liên module | **PASS** | Từ màn khoản thu, mở chi tiết hóa đơn liên kết và chuyển sang ghi nhận đóng góp tự nguyện. Tạo khoản UC004, lập hóa đơn nháp, phát hành, thu tiền mặt và thấy trạng thái khoản thu làm mới. Kiểm tra bộ lọc hộ ở phương tiện, hợp đồng gửi xe, tiện ích và số thực thu theo ngày. |
| VietQR và ghi nhận chuyển khoản | **PASS với dữ liệu QA** | Chrome desktop và mobile tải QR, sao chép thông tin, tải PNG và thử lại sau lỗi. Giải mã PNG bằng ZXing và kiểm CRC độc lập. Admin tra sao kê giả, nhập ngày và tham chiếu ngân hàng, xác nhận đúng một POST khi nhấp đúp. Kiểm thêm JWT, chéo hộ, số tiền, ngày sai, tài khoản nhận chưa cấu hình và yêu cầu đồng thời. |
| Dữ liệu sau xác nhận VietQR | **PASS** | Hóa đơn và khoản thu chuyển `PAID`, một dòng payment và một thông báo. Công nợ hộ QA giảm **252.000 ₫ → 72.000 ₫**, thực thu **180.000 ₫** vào ngày thanh toán. Cư dân thấy biên nhận trong lịch sử. |
| Gmail thực tế và ngân hàng thực tế | **CHƯA THỰC HIỆN** | OTP dùng SMTP cục bộ. VietQR dùng dữ liệu tài khoản giả. Chưa quét bằng app ngân hàng, chưa đối chiếu sao kê thật hoặc chuyển tiền thật trong lượt này. |

Maven và kiểm thử trực tiếp chạy trên MySQL **8.4.13** độc lập, lần lượt dùng `bm_v11_tests` và `bm_v11_qa`. Flyway xác thực checksum V1–V3. Hash `Backend/.env.local` trước và sau kiểm thử giống nhau. Cấu hình QA được truyền riêng qua môi trường.

## Minh chứng Chrome

- [OTP sai và bộ đếm gửi lại](../evidence/integration-v1.1.0/otp-invalid.png)
- [Phí gửi xe theo ngày chốt](../evidence/integration-v1.1.0/admin-parking-at-cutoff.png)
- [Tạo khoản riêng UC004](../evidence/integration-v1.1.0/admin-uc004-issued.png)
- [Ghi nhận tiền mặt từ hóa đơn](../evidence/integration-v1.1.0/bill-cash-paid.png)
- [Báo cáo thực thu theo ngày và theo hộ](../evidence/integration-v1.1.0/statistics.png)
- [VietQR trên viewport mobile](../evidence/integration-v1.1.0/qr-01-mobile.png)
- [Hộp thoại xác nhận chuyển khoản](../evidence/integration-v1.1.0/qr-02-admin-confirm.png)
- [Lịch sử thanh toán cư dân](../evidence/integration-v1.1.0/qr-02-resident-history.png)

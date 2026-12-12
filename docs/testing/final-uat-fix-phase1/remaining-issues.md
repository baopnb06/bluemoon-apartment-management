# Công việc còn lại · Phase 1

- **UAT-010 · quyết định dữ liệu.** Mã đã loại hồ sơ bootstrap khỏi thống kê, lựa chọn và thông báo tài chính theo hộ. Cần xác nhận ngày hiệu lực để xử lý một membership lịch sử sau khi đối chiếu thống kê và tài chính. [Tác động schema](schema-impact.md)
- **UAT-023, 028–030, 032, 033 · PENDING FINAL QA.** Kiểm tra độ phủ tiếng Việt, lựa chọn theo ID, đặt lại bộ lọc, định dạng và bố cục trên Admin/cư dân, gồm báo cáo, màn khoản thu, hóa đơn và nộp tự nguyện. Các breakpoint cần kiểm là 1366×768, tablet và mobile. [Sổ UAT](uat-issue-register.md)
- **UAT-034–036 · IMPLEMENTED.** Kiểm thử tập trung và nâng cấp V3 → V4 trên MySQL QA riêng đã xác nhận hai khoản cùng loại, retry, hủy khoản, gửi thông báo một lần, giữ lịch sử hóa đơn và lập lại hóa đơn. Chờ FINAL QA sau tích hợp hai phase.
- **Dữ liệu phí và triển khai.** Một đợt ô tô cũ ở DB cấu hình local có đơn giá 10.000 đ. Giữ dữ liệu, xác minh với nghiệp vụ trước khi điều chỉnh. DB chính chưa chạy V4.
- **Nghiệm thu còn hoãn.** Full Maven, API và Chrome, Gmail OTP thật, quét VietQR bằng ứng dụng ngân hàng và chuyển tiền thật. ACCEPTED giữ baseline 24/34.

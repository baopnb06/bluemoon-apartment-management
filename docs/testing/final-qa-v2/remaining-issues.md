# Các mục còn mở · BlueMoon V2.0

| Mục | Bằng chứng và điều kiện đóng |
| --- | --- |
| Gmail OTP thật | Kiểm tra đăng ký và khôi phục qua hai yêu cầu đơn lẻ tới hộp thư do quản lý kiểm soát. Quan sát thư đến và thử mã đúng, mã sai và mã đã dùng. Suite hiện chạy fixture và stub, không xác minh giao thư Gmail thật. |
| VietQR thật | Trên cấu hình tài khoản đã được quản lý xác nhận, quét PNG bằng ứng dụng ngân hàng và đối chiếu người nhận, số tiền, mã BMHD. QA dùng tài khoản giả và không thực hiện chuyển tiền thật. Kiểm tra giao dịch thật cần người có quyền xác nhận riêng. |
| Dữ liệu hồ sơ hệ thống | Một tư cách thành viên cũ của hồ sơ kỹ thuật cần xác nhận mốc hiệu lực và ảnh hưởng báo cáo trước mọi thay đổi. |
| Đơn giá ô tô cũ | Một đợt lưu đơn giá 10.000 đ cần quản lý đối soát riêng trước mọi điều chỉnh. Đơn giá và lịch sử hiện có được giữ nguyên. |
| Định danh FR | Xác nhận bảng FR-01–FR-11 chính thức. Ánh xạ trong báo cáo là ánh xạ QA dựa trên đặc tả và ma trận repo. |
| Các luồng chỉ được kiểm tra một phần | Các dòng NOT TESTED trong sổ UAT nêu điều kiện kiểm tra còn thiếu, gồm kiểm độ phủ tiếng Việt và bố cục nếu chưa xác nhận trên toàn bộ tổ hợp thiết bị. |

[Tác động dữ liệu đã ghi nhận](../final-uat-fix-phase1/schema-impact.md) · [Sổ UAT](uat-final-results.md)


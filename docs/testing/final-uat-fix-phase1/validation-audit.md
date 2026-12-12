# Kiểm kê validation · Phase 1

`BusinessInput.java` và `businessInput.js` chứa quy tắc dùng chung. Backend giữ vai trò quyết định. Các kiểu DTO số nguyên dùng Jackson strict float-to-int. Hộ, thành viên và biến động dùng khoảng nửa mở. Các bộ lọc thống kê ngày dùng hai đầu mút.

| Biểu mẫu và trường | Contract và kiểm tra | Kết quả triển khai |
| --- | --- | --- |
| Căn hộ thêm/sửa · mã, số phòng, tầng, diện tích, trạng thái, loại | Mã chữ/số và gạch ngang phân cách, ≤50. Số phòng 0–2.147.483.647, tầng từ 1. Diện tích ≥1 với tối đa hai chữ số thập phân. Giữ V1 DOUBLE và kiểm tổng bằng BigDecimal. | Backend và form. Loại căn chưa xác định vẫn biểu diễn được. |
| Căn hộ · lọc, phân trang, đổi trạng thái và xóa | Tầng nguyên, min/max hữu hạn, thứ tự min ≤ max, page/size. Xóa hàng loạt khóa ID theo thứ tự và báo lý do theo căn. | Backend và form. |
| Phòng thêm/sửa · mã, loại, diện tích | Mã ≤32, chữ/số và dấu phân cách. Loại là văn bản ≤40, hỗ trợ khoảng trắng. Diện tích tùy chọn, DECIMAL(10,2), tối thiểu 0,10 theo quy tắc hiện hành. | Backend và form. Phòng chưa có diện tích được đếm riêng. |
| Hồ sơ nhân khẩu · tên, email, điện thoại | Tên Unicode, khoảng trắng thu gọn, dấu nháy và gạch nối. Email tùy chọn, trim, so trùng không phân biệt hoa thường, giữ chữ hoa/thường địa chỉ lưu để gửi OTP đúng địa chỉ được đăng ký. SĐT tùy chọn, hỗ trợ di động và bàn, chuẩn hóa về đầu 0. | Backend và form. Chỉ mục duy nhất email từ V1 tiếp tục áp dụng theo collation, V3 cho phép nhiều hồ sơ không có email. |
| Hồ sơ nhân khẩu · ngày/năm sinh, giới tính, cư trú | Ngày hiện tại theo Việt Nam, từ năm 1900, năm sinh nguyên và khớp ngày sinh. Tuổi hiển thị suy ra từ ngày hoặc năm sinh. Giới tính và trạng thái giữ DTO hiện tại. | Backend và form. |
| Hộ tạo/sửa · căn hộ, mã hộ, chủ hộ, quan hệ, ngày, SĐT | ID nội bộ, mã có gạch ngang ≤32, quan hệ tự do. SĐT tùy chọn theo V3. Kết thúc trống hợp lệ; nếu có phải sau bắt đầu. | Backend và form chính. |
| Thành viên · hồ sơ, quan hệ, nơi ở chính, bắt đầu/kết thúc, chuyển chủ | ID nội bộ, quan hệ riêng khỏi vai trò. Ràng buộc thời gian hộ, chống overlap và bảo toàn vai trò chủ hộ. | Giữ kiểm tra Backend hiện có và thêm kiểm thời gian khi tạo. Kiểm UI lỗi sát trường ở mọi luồng sửa còn thiếu. |
| Biến động · cư dân, membership, loại, thời gian, quan hệ, nơi đến, ghi chú | Chọn theo ID và hủy request thành viên cũ khi đổi cư dân. Kiểm khoảng nửa mở và tư cách thành viên ở Backend. | Tìm theo tên, SĐT, email. UI vẫn dựa trên membership hiện hành. Cần kiểm thêm biến động hồi tố. |
| Thống kê cư trú · ngày hiệu lực, từ/đến | Cùng ngày được phép. Thống kê loại hồ sơ bootstrap. | Đã áp dụng Backend. |
| Tài khoản Admin · nhân khẩu, username, mật khẩu, vai trò, kích hoạt | Hồ sơ có sẵn, khóa bản ghi resident, kiểm trùng liên kết và username, username trim, giữ chính sách mật khẩu hiện có. Chỉ đổi vai trò ở luồng sửa. | Backend và form. |
| Hồ sơ tài khoản · đổi username, mật khẩu hiện tại/mới | Username và xác thực theo contract. Mật khẩu không hiển thị trong view. | Chuẩn hóa username và thông báo. |
| Đăng ký · username, email, mật khẩu, OTP | Username, email và mật khẩu kiểm tra trước khi mở phiên. OTP giữ bộ kiểm tra và trình tự gửi/xác minh hiện có. | Có test dùng mail stub. |
| Khoản riêng · căn/hộ, loại, mô tả, số tiền, hạn | Mã căn dùng quy tắc căn hộ. VND nguyên dương 1–15 chữ số. Hạn sau ngày hiện tại. UUID idempotency. | Có test API và kiểm hợp đồng nguồn. |
| Hóa đơn · hộ, căn, bill, kỳ, tổng, trạng thái | Kiểm cùng hộ/căn, khoản đủ điều kiện, tổng BigDecimal tối đa 15 chữ số, khóa trạng thái khi hủy. | Bổ sung giới hạn và dedup retry. |
| Ghi nhận thanh toán · mục trả, người trả, số tiền, ngày, phương thức, tham chiếu | Contract ledger hiện có kiểm VND, ngày tương lai và idempotency. VietQR giữ nguyên tham chiếu. | Kiểm ở Maven. Còn kiểm thao tác UI toàn bộ kênh. |
| Phương tiện, bãi đỗ, điện nước Internet, đợt thu, báo cáo | Tác động dùng chung với JSON số nguyên và định dạng chọn hộ. | Hồi quy Maven. Các biểu mẫu riêng thuộc phần nghiệm thu của nhóm phụ trách. |

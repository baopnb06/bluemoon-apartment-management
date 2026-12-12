# BlueMoon V2.0 · Thao tác hàng loạt

Nhánh `feature/bulk-operations`. Tất cả đường dẫn bên dưới dùng tiền tố `POST /api/admin/bulk`. `?preview=true` chạy kiểm tra và trả dữ liệu xem trước. Bỏ tham số hoặc dùng `preview=false` để lưu.

| Mã | Vị trí và nút | API | Trường và hành vi |
| --- | --- | --- | --- |
| BULK-01 | Căn hộ → **Thêm nhiều căn hộ** | `/apartments` | Mã, tầng, loại, diện tích, số phòng, trạng thái. Sinh mã theo tiền tố và dải số. |
| BULK-02 | Chi tiết căn hộ → **Thêm nhiều phòng** | `/apartments/{id}/rooms` | Mã, loại phòng dạng văn bản và diện tích tùy chọn. Hiển thị số phòng và phần diện tích còn lại theo dữ liệu đã khai báo. |
| BULK-03 | Hồ sơ nhân khẩu → **Thêm nhiều nhân khẩu** | `/residents` | Họ tên, giới tính, ngày/năm sinh, điện thoại, email và tình trạng cư trú. Tạo hồ sơ riêng. |
| BULK-04 | Khoản thu → **Tạo khoản thu hàng loạt** | `/apartment-charges` | Chọn hộ theo mã hộ/căn và nhập loại khoản thu riêng, nội dung, VND, hạn nộp dùng chung. Số tiền mỗi hộ và tổng lấy từ kết quả kiểm tra Backend. |
| BULK-05 | Hóa đơn → **Tạo hóa đơn hàng loạt** | `/invoices` | Chọn kỳ, hộ và từng khoản. Xem chi tiết theo hộ/căn, tạo bản nháp hoặc xác nhận phát hành ngay. `GET /api/admin/bulk/invoices/available` tải khoản hợp lệ cho các hộ đã chọn. |
| BULK-06 | Phương tiện → **Đăng ký nhiều phương tiện** | `/vehicles` | Hộ, biển số, loại xe, khoảng hiệu lực và tư cách thành viên đăng ký tùy chọn. Trạng thái suy ra từ đăng ký hiện tại. |
| BULK-07 | Bãi đỗ xe → Vị trí đỗ xe → **Tạo nhiều vị trí** | `/parking-lots` | Sinh mã theo tiền tố, số bắt đầu, số lượng và độ dài. Khu vực là trường mô tả hiện có. Chọn loại xe và trạng thái vận hành. |

## Validation và toàn vẹn

- Các lô có tối đa 100 dòng. Lập hóa đơn giới hạn thêm 100 khoản thu trong toàn lô. API yêu cầu ADMIN. Các bảng sửa trực tiếp từng dòng và giữ dữ liệu nhập nếu lỗi. Phần xem trước tài chính được tính lại tại Backend.
- Lưu theo nguyên tắc toàn bộ hoặc rollback. Backend kiểm kiểu và DTO trước khi ghi, sau đó kiểm khóa và điều kiện nghiệp vụ trong transaction. Lỗi dữ liệu trả theo dòng/trường. Lỗi giới hạn diện tích hoặc số phòng áp dụng cho toàn lô. Bulk phòng khóa căn cha chung với thao tác thêm/sửa phòng và kiểm tổng diện tích đã biết của phòng cũ và mới.
- Lô khoản thu dùng khóa ổn định theo lô và hộ trong khóa nguồn UC004 của V4. Hóa đơn dùng khóa theo lô, hộ và thao tác nháp/phát hành. Retry cùng payload tài chính giữ kết quả hiện có. Việc hủy, lưu lịch sử và lập lại hóa đơn theo V4. Quy tắc phát hành và gửi thông báo dùng service hiện có.
- Các xác nhận lô dùng lại service nghiệp vụ của từng module. Loại căn hộ và số tầng giữ quy tắc hiện có, gồm việc nhập tầng theo thực tế BlueMoon. Mã căn, phòng và vị trí dựa trên uniqueness hiện có. Gửi lại các dòng có mã đã tồn tại báo lỗi trùng và giữ dữ liệu đã lưu.

## Giới hạn và nghiệm thu

- BULK-03 tạo hồ sơ nhân khẩu. Thêm membership, vai trò chủ hộ và tài khoản là thao tác riêng trong các module nghiệp vụ tương ứng.
- Lô phương tiện và vị trí chưa tạo hợp đồng đỗ xe. Khoản thu và hóa đơn chưa tạo payment. Hồ sơ không email được xử lý như hồ sơ tạo lẻ, nên hai hồ sơ không email có thể có cùng tên.
- Preview phản ánh dữ liệu tại lần kiểm tra. Nếu dữ liệu thay đổi trước lúc lưu, Backend kiểm tra lại và trả lỗi để Admin kiểm tra lại lô.

### Thao tác thử

1. Mở từng vị trí trong bảng. Nhập vài dòng, thử thêm, nhân bản, xóa và áp dụng giá trị chung. Với căn hộ, phòng và chỗ đỗ, sinh mã rồi sửa một mã trước khi lưu.
2. Thử một mã trùng hoặc một dòng sai. Chọn **Kiểm tra / Xem trước**, sửa dòng lỗi, sau đó chọn **Lưu tất cả → Xác nhận**. Xem danh sách cập nhật và đối chiếu số dòng.
3. Tạo khoản thu 200.000 đ cho hai hộ và kiểm tổng 400.000 đ. Tại hóa đơn, chọn khoản thu theo hộ, xem tổng rồi xác nhận phát hành. Thử lại khoản đã thuộc hóa đơn và xem hệ thống từ chối.
4. Trên môi trường QR demo đã cấu hình, đăng nhập cư dân của một hộ rồi thanh toán hóa đơn vừa phát hành. Đối chiếu công nợ, hóa đơn và giao dịch trong ledger.

## Kết quả kiểm thử

- **Maven trên MySQL 8.4 QA:** 4/4 ca tích hợp đạt cho bảy API bulk và QR mô phỏng. Đã kiểm tra tạo nhiều bản ghi, việc từ chối mã trùng và lô sai, hai yêu cầu phòng đồng thời, giới hạn diện tích/số phòng, chặn USER trên bảy endpoint, retry khoản thu/hóa đơn, khoản đã hủy/đã gắn hóa đơn và snapshot khi hủy. SQL xác nhận lô cho hai hộ tạo hai khoản 200.000 đ độc lập, hai hóa đơn phát hành và đúng một giao dịch demo khi xác nhận hóa đơn hai lần.
- **Hồi quy Maven tập trung:** 31/31 ca đạt cho các luồng căn/phòng, nhân khẩu, khoản thu, hóa đơn, phương tiện và bãi đỗ trong các suite liên quan. Bộ 232 ca Final QA được hoãn theo phạm vi lượt này.
- **Jest:** 1/1 ca đạt, gồm sinh mã, giữ dòng lỗi, sửa, xem trước và xác nhận trước khi lưu.
- **Chrome:** 8/8 ca smoke đạt. Đã mở cả bảy thao tác, kiểm tra hạn mức phòng, sinh mã căn/vị trí, gửi xem trước căn hộ và kiểm tra không có ngoại lệ JavaScript chưa xử lý. Phạm vi này dùng Chrome desktop, chưa nghiệm thu đầy đủ các kích thước màn hình hoặc thao tác lưu toàn tuyến trong Chrome.
- **Frontend production:** build thành công với cảnh báo ESLint.

Kiểm thử tập trung dùng các schema QA riêng. V1–V4, database chính, cấu hình QR/OTP/VietQR và quyền ADMIN/USER giữ nguyên.


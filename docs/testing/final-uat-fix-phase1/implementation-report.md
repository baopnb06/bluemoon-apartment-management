# Báo cáo triển khai · BlueMoon v1.1.0

## Nhánh và dữ liệu

Đã kiểm tra `git branch --show-current` trước khi sửa. Nhánh `fix/uat-phase1` và `feature/v1.1.0-enhancements` cùng ở commit `cbeb085` tại thời điểm kiểm tra. Worktree đã có thay đổi từ UAT căn hộ, gồm hợp nhất UI và gỡ API/tab legacy. Các thay đổi đó được giữ lại. Công việc không tạo commit, push, merge hay nhánh mới.

Đã đọc hợp đồng database, migration V1–V3, tài liệu phân công và các báo cáo UAT/QA trước. Đối chiếu nguồn dữ liệu chính là `apartments` và `apartment_rooms` cho căn/phòng, `households` và `memberships` cho cư trú, `residents` cho hồ sơ và `users` cho tài khoản. Khoản phải thu nằm ở `bills`, giấy báo thanh toán ở `invoices` và tiền thực thu đã xác nhận ở `payments`.

Bản QA trước sửa trả HTTP 201 cho mã căn `@@@`, số phòng `2.5` và nhân khẩu tên `1111` có SĐT `111`. Các ca mới trả HTTP 400. Lỗi chuyển trạng thái form tài khoản được tái hiện bằng regression component và kiểm lại trên Chrome.

## Tiến độ theo phase

| Phase | Đã thực hiện | Kiểm tra và phần còn lại |
| --- | --- | --- |
| A | Thêm validation dùng chung cho tên, mã, điện thoại, email, số đếm, diện tích và khoảng thời gian. Chặn ép JSON số thập phân sang nguyên. Chuẩn hóa lỗi request và không để lỗi ngoài dự kiến trả thông tin kỹ thuật. | API validation và Maven. Kiểm kê các trường còn thiếu lỗi sát trường trong [validation-audit.md](validation-audit.md). |
| B | Xóa căn hàng loạt theo transaction, khóa căn cha khi sửa giới hạn hoặc thêm/sửa phòng và hiển thị diện tích đã biết. Tái sử dụng form nhân khẩu trong hộ. Nhận diện hồ sơ bootstrap theo tài khoản và resident ID. Thêm lựa chọn tìm kiếm và phân biệt lịch sử thành viên. | API và SQL xác nhận nguyên tử. Maven kiểm yêu cầu cạnh tranh. Đọc database local thấy một membership đang hiệu lực cần duyệt trước khi xử lý lịch sử. |
| C | Thay luồng tạo tài khoản bằng chọn hồ sơ. Chặn liên kết trùng, bảo vệ tài khoản bootstrap, chỉ đổi vai trò qua API sửa. Tuổi từ ngày/năm sinh và căn hiện hành từ V3. | Maven quyền Admin/Bearer, Jest kiểm chuyển mode và mở lại; Chrome kiểm trường hợp form mở lặp. |
| D | V4 hỗ trợ nhiều khoản riêng cùng loại, hủy khoản có audit và thông báo, lưu snapshot hóa đơn đã hủy và lập lại từ khoản còn hiệu lực. | QA tạo hai khoản 500.000 đ và 150.000 đ. Hủy hóa đơn giữ công nợ 650.000 đ, hủy khoản giảm còn 500.000 đ, thanh toán hóa đơn lập lại đưa công nợ về 0 đ và tạo đúng một payment. [Tác động schema](schema-impact.md) |
| E | Việt hóa màn tài khoản, hồ sơ, đăng nhập/đăng ký/xác minh và phần giao diện tài chính được sửa. Dùng danh sách tìm kiếm có ID nội bộ. Thêm định dạng ngày/kỳ/VND, mã hóa đơn rút gọn và thao tác sao chép mã đủ. | Build, Chrome và trạng thái từng mục trong [uat-issue-register.md](uat-issue-register.md). |
| F | Thay nội dung mẫu của Dashboard Admin bằng thẻ chỉ số, biểu đồ, yêu cầu chờ và khoản thu gần đến hạn từ các API hiện hành. Phân biệt công nợ bắt buộc, đóng góp tự nguyện và thực thu đã đối soát. | Chrome gọi API thật và dữ liệu khớp SQL, gồm khoản 150.000 đ của hộ QA thứ hai sắp đến hạn. |
| G | Maven verify đầy đủ, build production, Jest, API và đối chiếu QA riêng. | Kết quả chi tiết trong [regression-report.md](regression-report.md). |

## Các lựa chọn triển khai

- Mã căn hộ cho chữ, số và dấu gạch ngang phân cách để hỗ trợ mã hiện hữu. Phòng hỗ trợ thêm gạch dưới. Mã hộ hỗ trợ TH-36. Mã đã lưu không được đổi hàng loạt.
- SĐT liên hệ áp dụng cả di động và điện thoại bàn có đầu 02. Lưu số nội địa đầu 0. Địa chỉ email lưu sau khi trim và giữ cách viết của địa chỉ được cung cấp để bảo toàn hành vi gửi OTP tới email đã đăng ký; tìm và kiểm trùng theo dạng không phân biệt hoa thường.
- Hồ sơ vừa tạo trong luồng hộ hoặc tài khoản là một bản ghi độc lập. Hủy luồng đang nhập vẫn giữ hồ sơ đã tạo và UI có thông báo trước khi lưu.
- Dashboard dùng quy tắc đối soát hiện có trong module báo cáo tài chính. Biểu đồ nhóm theo kỳ lập khoản thu và dùng số đã đối soát, không cộng số tiền trên hóa đơn với khoản thu.

## Trạng thái bàn giao

**NO-GO** cho toàn bộ Phase 1. Sổ UAT có **24/34 mục PASS** và **10/34 mục chưa đủ điều kiện nghiệm thu**. Các trường hợp cần schema và phần kiểm thử còn lại có mô tả, đầu vào, kỳ vọng và bằng chứng hiện có trong hồ sơ liên kết.

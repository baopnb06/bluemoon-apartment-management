# Kết quả UAT · BlueMoon V2.0

PASS ở bảng dưới là bằng chứng chạy trong vòng QA này đối với tiêu chí được nêu. NOT TESTED dùng khi kịch bản bắt buộc chưa có đủ kiểm thử, kể cả khi một phần đã đạt. Baseline Phase 1 có 24/34 mục đã nghiệm thu trước đó. Bảng này ghi bằng chứng mới từ [sổ Phase 1](../final-uat-fix-phase1/uat-issue-register.md). UAT-012, UAT-016 và UAT-022 thuộc ngoài phạm vi và không tính vào 34 mục.

## Phase 1

**30/34 PASS, 4 NOT TESTED, 0 FAIL.**

| Mã | Nội dung | Kết quả | Bằng chứng |
| --- | --- | --- | --- |
| UAT-001 | Dashboard | PASS | SQL khớp tổng căn, hộ hoạt động, phải thu, đã thu và công nợ. |
| UAT-002 | Xóa nhiều căn hộ | PASS | API từ chối lô có căn bị chặn và cập nhật số liệu sau xóa hợp lệ. |
| UAT-003 | Tạo căn với 2,5 phòng | PASS | API từ chối số lẻ. |
| UAT-004 | Sửa số phòng và mã căn | PASS | Res02 và API kiểm tra mã, số nguyên cả khi cập nhật. |
| UAT-005 | Mã phòng vô nghĩa | PASS | API từ chối mã sai khi tạo và sửa. |
| UAT-006 | Mã phòng có khoảng trắng | PASS | API từ chối mã chứa khoảng trắng bên trong. |
| UAT-007 | Số phòng con | PASS | Res02 và API kiểm tra giới hạn, gồm ghi đồng thời. |
| UAT-008 | Diện tích phòng | PASS | API kiểm tổng diện tích khi ghi hoặc giảm giới hạn của căn. |
| UAT-009 | Tạo nhân khẩu trong luồng tạo hộ | PASS | Chrome tạo nhân khẩu, giữ thông tin hộ và giữ hồ sơ mới khi hủy hộ. |
| UAT-010 | Hồ sơ quản trị kỹ thuật | PASS | HouseholdHttp và NotificationAndResidentPortal kiểm loại khỏi nghiệp vụ, giữ membership. |
| UAT-011 | Tìm chủ hộ | PASS | Chrome tìm hồ sơ sẵn có theo email và tự chọn đúng hồ sơ. |
| UAT-013 | Mã hộ | PASS | HouseholdHttp kiểm chuẩn hóa, giá trị sai và vòng đời. |
| UAT-014 | Số điện thoại hộ | PASS | API trả 400 cho số quá ngắn. |
| UAT-015 | Điện thoại hộ tùy chọn | PASS | API tạo hộ thành công, điện thoại lưu NULL. |
| UAT-017 | Khoảng thời gian hộ và thành viên | PASS | HouseholdHttp và API kiểm biên nửa mở, trùng khoảng. |
| UAT-018 | Thành viên hiện tại và lịch sử | PASS | HouseholdHttp kiểm lịch sử và số đếm sau khi loại hồ sơ kỹ thuật. |
| UAT-019 | Tên nhân khẩu | PASS | API kiểm số và ký tự vô nghĩa. |
| UAT-020 | Chuẩn hóa tên và SĐT | PASS | API xác nhận Unicode, khoảng trắng và số điện thoại +84. |
| UAT-021 | Tìm cư dân tại biến động | PASS | Chrome đổi cư dân và xác nhận tư cách thành viên cũ được xóa. |
| UAT-023 | Việt hóa | NOT TESTED | Kiểm tra các màn chính. Chưa nghiệm thu mọi chuỗi và mẫu in/email. |
| UAT-024 | Nguồn dữ liệu tài khoản | PASS | AccountAdministration và API liên kết hồ sơ theo ID. |
| UAT-025 | Liên kết và quyền tài khoản | PASS | AccountAdministration và AuthenticationSecurityRegression chặn trùng, khóa quyền. |
| UAT-026 | Validation tài khoản | PASS | Login, AccountAdministration và ResidentRegistration kiểm dữ liệu biên. |
| UAT-027 | Form tài khoản không lỗi trim | PASS | Jest UserModal kiểm luồng chuyển chế độ, dữ liệu thiếu và mở lại. |
| UAT-028 | Searchable select | NOT TESTED | Jest kiểm trường hộ và người nộp. Độ phủ toàn hệ thống còn giới hạn. |
| UAT-029 | Áp dụng và đặt lại lọc | PASS | Jest kiểm truy vấn ID và đặt lại về mặc định trên khoản thu. |
| UAT-030 | Định dạng ngày, kỳ và VND | NOT TESTED | Jest kiểm ngày và tiền ở danh sách khoản thu. Chưa kiểm mọi màn và bản in. |
| UAT-031 | Mã hóa đơn dài | PASS | Chrome tìm mã đầy đủ, sao chép đúng và xác nhận mã đầy đủ khi in. |
| UAT-032 | Bố cục responsive | NOT TESTED | Chrome xác nhận Dashboard 1366 px, màn thanh toán tablet và cổng cư dân 390 × 844. Chưa kiểm hết mọi modal và bảng. |
| UAT-033 | Tìm đối tượng tài chính theo ID | PASS | Jest kiểm ID người nộp và ngày thu. Chrome tìm theo BMHD và tự chọn người nộp từ API. |
| UAT-034 | Nhiều khoản riêng cùng loại | PASS | API ghi 500.000 đ và 150.000 đ, cùng đợt. Replay giữ ID. |
| UAT-035 | Hủy khoản thu và lập lại hóa đơn | PASS | API và SQL kiểm giảm nợ 150.000 đ, giữ lịch sử và payment duy nhất. |
| UAT-036 | Thông báo hủy | PASS | API xác nhận một thông báo mỗi loại sau khi gọi lặp. Maven kiểm hộ và quyền. |
| UAT-037 | Phân biệt công nợ và hóa đơn | PASS | API và Jest xác nhận hóa đơn hủy còn lịch sử, khoản hủy giảm nợ. |

## Phase 2

Không tìm thấy sổ đánh số UAT Phase 2 riêng trong repo. Bảng này truy vết các nhóm thay đổi từ `f46b226`, `3d3d44f`, `437487f` và merge `890ce57`.

| Nhóm | Kết quả | Bằng chứng |
| --- | --- | --- |
| Validation vị trí đỗ và vòng đời hợp đồng | PASS | ParkingHttp kiểm mã, khoảng hiệu lực và quyền. Chrome kiểm cú pháp pattern V-set sau sửa. |
| Phương tiện và phí xe đầu kỳ | PASS | VehicleHttp và ParkingFeeHttp kiểm đăng ký, số lượng, mốc đầu kỳ và giá fixture. |
| Điện, nước, Internet | PASS sau sửa | 11/11 ca Maven đạt. Chrome xác nhận form chấp nhận 0 đ. |
| Chọn hộ theo căn/mã, lọc đợt theo nghĩa vụ | PASS | Chrome chọn đúng hộ trên phương tiện, hợp đồng gửi xe và tiện ích. Đổi sang nghĩa vụ tự nguyện làm rỗng loại đã chọn và loại phí bắt buộc biến mất khỏi bộ chọn. |
| Validation loại và đợt thu | PASS | FeeTypeAndCampaign, FeeCampaignIssuance và FeeContribution kiểm danh mục, kỳ, đơn giá và khoản tự nguyện. |
| Thanh toán VietQR và đối soát | PASS với fixture | API trả PNG và BMHD. VietQrService kiểm dữ liệu NAPAS, PaymentLedger kiểm quy tắc ghi nhận. Quét ngân hàng/chuyển thật NOT TESTED. |
| Tách màn thanh toán và thông báo cư dân | PASS | Chrome mở riêng hai trang. Jest xác nhận QR và công nợ. API kiểm quyền theo principal. |
| Báo cáo tài chính và Dashboard | PASS | 11 kiểm tra đối chiếu SQL/API, không nhân đôi công nợ và ledger khi lập lại. |


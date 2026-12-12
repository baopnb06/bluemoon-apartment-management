# Final Integration QA · BlueMoon V2.0

QA trên `fix/uat-phase1`, mốc tích hợp `890ce57` và các bản sửa cục bộ ghi bên dưới. MySQL QA 8.4.13 chạy riêng trên loopback. DB chính và migration đã commit giữ nguyên.

## Kết quả kiểm thử

| Bộ kiểm thử | PASS | FAIL | NOT TESTED | Ghi chú |
| --- | ---: | ---: | ---: | --- |
| Full Maven · lượt đầu | 174 | 2 | 0 | Cả hai lỗi thuộc chứng từ tiện ích 0 đ. |
| Maven · retest tiện ích | 11 | 0 | 0 | 11 ca liên quan, không chạy lại toàn bộ. |
| Full Jest | 4 | 0 | 0 | 4 suite, gồm tài khoản, khoản thu, chọn người nộp và VietQR/công nợ cư dân. |
| Frontend production build cuối | 1 | 0 | 0 | Cảnh báo ESLint được ghi trong log. |
| API trực tiếp QA | 5 | 0 | 0 | Validation, xóa lô, hồ sơ và toàn bộ vòng đời tài chính V4. |
| Chrome | 33 | 0 | 0 | Gồm ca điều hướng, tải trang và các thao tác riêng được ghi ở dưới. |
| SQL và migration | 13 | 0 | 0 | 11 đối soát, 2 kịch bản migration. |
| Tích hợp bên ngoài | 0 | 0 | 3 | Gmail OTP thật, quét ứng dụng ngân hàng, giao dịch thật. |

Đếm từng ca/nhóm theo đơn vị trong bảng. Các ca Maven retest là ca đã có trong lượt đầu. Kết luận số ca sau retest dùng kết quả mới nhất cho từng ca. Tổng kết quả mới nhất là **232 PASS**, **0 FAIL**, **3 NOT TESTED** cho tích hợp thật. Số mục UAT chưa đủ bằng chứng được đếm riêng. Hai lỗi Maven ban đầu đã đạt sau retest, còn các ca Chrome bị vướng bộ chọn và trạng thái tải đã được chạy lại theo từng luồng.

## Các module Admin

Cả 12 module đạt các kịch bản nghiệp vụ liệt kê dưới đây. Phạm vi chưa nghiệm thu đủ theo từng tiêu chí giao diện được ghi riêng trong sổ UAT.

| Module | Kiểm thử nghiệp vụ trong lượt này |
| --- | --- |
| Tổng quan | Số căn, hộ hoạt động, phải thu, thực thu và công nợ khớp SQL. |
| Hồ sơ cá nhân | AccountProfileHttp kiểm đọc, cập nhật, mật khẩu và dữ liệu xác thực. |
| Căn hộ và phòng | Res02 và API kiểm CRUD, validation, giới hạn số lượng/diện tích, hiệu lực xóa lô và concurrent room overfill. |
| Hộ gia đình | HouseholdHttp và API kiểm CRUD, chủ hộ, biên hiệu lực và nghiệp vụ chuyển hộ. |
| Nhân khẩu và cư trú | Res02/03/05 kiểm hồ sơ, biến động, thống kê và loại hồ sơ quản trị kỹ thuật. |
| Tài khoản | AccountAdministration, AuthenticationSecurityRegression và Jest UserModal kiểm liên kết, phân quyền và khởi tạo form. |
| Khoản thu, hóa đơn, thanh toán | Kiểm tạo khoản riêng, hủy, lập lại hóa đơn, đối soát, lịch sử, retry và quyền theo hộ. |
| Phương tiện | VehicleHttp kiểm biển số, hộ, hiệu lực và ghi đồng thời. |
| Bãi đỗ xe | ParkingHttp và ParkingFeeHttp kiểm mã, hợp đồng, tranh chấp chỗ và đếm xe đầu kỳ. |
| Điện, nước và Internet | UtilityChargeHttp kiểm chứng từ, tiền nhà cung cấp, số tiền 0 đ, khóa sửa sau phát hành và chống trùng. |
| Đợt thu phí | Kiểm diện tích, đơn giá, kỳ, loại khoản và xử lý đóng góp tự nguyện. |
| Báo cáo tài chính | FeeStatistics và SQL đối chiếu toàn cục và theo hộ. |

## Chức năng cư dân

Maven kiểm đăng nhập, đăng ký, OTP đúng/sai/hết hạn và thu hồi JWT, hồ sơ, đổi và khôi phục mật khẩu, truy cập theo hộ, đóng góp, thông báo, yêu cầu và phản ánh. API QA trả PNG VietQR cùng mã BMHD cho hóa đơn phát hành. Tài khoản nhận và thanh toán dùng dữ liệu giả. [Nghiệm thu tích hợp thật](remaining-issues.md)

## Migration và số liệu

- Cài mới V1–V4 trên schema trắng. Checksum V1–V3 là `33931021`, `2054242632`, `-459997647`. V4 là `1432440466`.
- Nâng schema V3 có hóa đơn đã hủy 500.000 đ và hóa đơn đã thu 400.000 đ. Số bill, số hóa đơn và tổng 900.000 đ giữ nguyên. Giao dịch 400.000 đ giữ nguyên. V4 lưu snapshot 500.000 đ và giải phóng khoản chưa nộp để lập lại hóa đơn.
- QA có 10 mã nền tảng. Cơ sở giá và dữ liệu tự động được kiểm bằng nhóm AREA, ParkingFeeHttp, UtilityChargeHttp và FeeContribution. Đối soát nhóm trùng định kỳ trả 0.
- Trước/sau luồng API trực tiếp, công nợ của hai khoản độc lập là 650.000 đ, giảm xuống 500.000 đ sau khi hủy khoản 150.000 đ và về 0 đ sau khi thanh toán. Ledger giữ một payment 500.000 đ. Sau khi thêm hóa đơn chờ thanh toán 200.000 đ phục vụ Chrome, nợ theo hộ là 200.000 đ, thực thu vẫn 500.000 đ.
- Đối soát toàn QA tại thời điểm kiểm tra ghi nhận phải thu 1.850.000 đ, công nợ 850.000 đ, thực thu 1.000.000 đ, 8 căn và 3 hộ hoạt động. Truy vấn dùng snapshot khoản thu và ledger đã tất toán. Kịch bản tạo nhân khẩu lồng thêm một căn QA trống, nên ảnh Dashboard chụp sau đó hiển thị 9 căn với số liệu tài chính giữ nguyên.

## Lỗi phát hiện và sửa

1. Phase 2 siết chứng từ điện/nước/Internet thành số tiền dương, trái contract lưu số tiền nhà cung cấp không âm. Hai ca hồi quy phát hiện luồng cập nhật và phát hành 0 đ bị từ chối. Khôi phục ngưỡng 0 ở Backend và Frontend, giữ trần và yêu cầu VND nguyên. Assertions gốc giữ nguyên.
2. Pattern mã vị trí đỗ chứa gạch chéo và gạch ngang chưa escape trong nhóm ký tự theo cờ `v` của HTML. Đã escape cả hai ký tự, giữ nguyên tập mã cho phép của Backend.

3. Tab trình duyệt còn tiêu đề mẫu Horizon và ngôn ngữ HTML mặc định là tiếng Anh. Đã cập nhật tiêu đề BlueMoon, ngôn ngữ và nội dung khi JavaScript bị tắt.

## Chrome và minh chứng

Chrome kiểm 12 trang Admin, đăng nhập và bảo vệ route hai role. Kịch bản thao tác kiểm báo cáo áp dụng/đặt lại bộ lọc, mã vị trí đỗ, chứng từ 0 đ, tạo nhân khẩu lồng trong hộ, tìm chủ hộ có sẵn theo email, đổi cư dân ở biến động, tìm hóa đơn/người nộp, sao chép và in mã hóa đơn, công nợ cư dân và tải PNG VietQR. Bố cục thanh toán trên 390 × 844 giữ KPI trong viewport, xác nhận sau khi tải dữ liệu. Các ca mở trang là smoke và phần kiểm nghiệp vụ dựa thêm trên HTTP và SQL.

[Dashboard](screenshots/dashboard.png) · [Tạo nhân khẩu trong hộ](screenshots/household-inline.png) · [Thanh toán trên tablet](screenshots/payment-selectors-tablet.png) · [Bản in hóa đơn](screenshots/invoice-print.png) · [Thanh toán cư dân trên mobile](screenshots/resident-billing-mobile.png)

[Ánh xạ FR-01–FR-11](requirements-traceability.md) · [34 mục UAT và Phase 2](uat-final-results.md) · [Quyết định NO-GO](release-readiness.md)


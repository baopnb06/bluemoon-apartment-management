# Báo cáo kiểm thử và nghiệm thu hệ thống BlueMoon

## 1. Giới thiệu

Kiểm thử ngày 14/12/2026 trên nhánh feature/ui-redesign, commit 28ce37f4fc3e7b75fda9d32fb42d8be6fa26adf9. Bản kiểm thử kế thừa mốc v2.0.0 và các thay đổi về hoá đơn, thanh toán và đóng góp. Trạng thái đầu kỳ của cây làm việc sạch.

## 2. Mục tiêu kiểm thử

Đánh giá khả năng bàn giao bằng kết quả thực tế của nghiệp vụ, phân quyền, số liệu tài chính và trải nghiệm giao diện. Báo cáo lưu lỗi và bằng chứng để xử lý ở giai đoạn tiếp theo.

## 3. Phạm vi kiểm thử

Đối chiếu đề bài V1/V2, hợp đồng dữ liệu, mã nguồn và báo cáo UAT cũ. Mã FR-01–FR-11 là ánh xạ kiểm thử theo tài liệu hiện có. Chưa tìm thấy bảng mã yêu cầu chính thức hoặc tài liệu SRS độc lập trong Git. RBAC mở rộng V3 nằm ngoài phạm vi. [Ma trận yêu cầu](02-requirements-traceability.md)

## 4. Môi trường kiểm thử

Windows, JDK 17.0.12, Maven 3.9.13, Node 22.17.0, pnpm 10.34.10, Chrome 158, MySQL 8.4.13. BackEnd chạy loopback cổng 19090 với qr-demo; frontend dùng bản build tại các cổng 3300 và 3301. Ba tiến trình MySQL riêng tách dữ liệu nghiệp vụ, bộ kiểm thử và nâng cấp. [Kế hoạch và cấu hình](01-test-plan.md)

## 5. Phương pháp kiểm thử

Chạy bộ kiểm thử hiện có trước. Sau đó dựng dữ liệu tổng hợp qua API, dùng Chrome cho thao tác nghiệp vụ, chạy truy vấn SQL độc lập và đối chiếu bằng chứng. Số liệu cũ chỉ được dùng để xác định ca hồi quy.

## 6. Kịch bản kiểm thử nghiệp vụ

Tạo 20 căn, 45 hồ sơ cư dân, 15 hộ và tám tài khoản ban đầu. Ghi nhận tạm vắng, đăng ký 28 phương tiện, tạo vị trí và kích hoạt thuê chỗ, tạo đợt phí và phát hành khoản thu cho ba tiện ích. Tạo lô khoản thu và hoá đơn, phát hành, mở hoá đơn cư dân qua trình duyệt, thực hiện QR mô phỏng và đối chiếu thanh toán tiền mặt qua API. Cư dân đóng góp tự nguyện qua QR, một hộ đối chứng có số dư bắt buộc bằng 0. Kịch bản kết hợp API với Chrome. Một số bước quản trị và lịch sử được kiểm tra độc lập, nên kịch bản 30 bước đầy đủ chưa đạt nghiệm thu.

## 7. Kết quả kiểm thử theo module

| Layer | PASS | FAIL | BLOCKED | NOT RUN | N/A |
| --- | --- | --- | --- | --- | --- |
| Maven | 199 | 0 | 0 | 0 | 0 |
| Frontend automated | 88 | 0 | 0 | 0 | 0 |
| API | 47 | 1 | 1 | 13 | 0 |
| Browser | 47 | 2 | 0 | 31 | 0 |
| Database | 6 | 0 | 0 | 3 | 0 |
| Build | 5 | 0 | 0 | 0 | 0 |
| Static | 1 | 0 | 1 | 0 | 1 |
| Manual | 1 | 0 | 1 | 2 | 0 |
| Total | 394 | 3 | 3 | 49 | 1 |

Đã thực thi **397** ca, đạt **394** ca, không đạt **3** ca. Tỷ lệ đạt **99.2%** tính trên các ca đã thực thi. Các ca BLOCKED, NOT RUN và NOT APPLICABLE được ghi riêng. [Chi tiết theo module](03-test-cases.md)

## 8. Kiểm thử tài chính

Bảy khoản thu của căn 80 m² cộng thành **3.470.000 đ**, khớp với SQL, API và màn hình chi tiết. Tổng phải thu **32.284.300 đ**, công nợ bắt buộc **28.764.300 đ**, thực thu có chứng từ **3.622.000 đ**, trong đó đóng góp tự nguyện **102.000 đ**. Không phát hiện nhóm hoá đơn có hai bút toán PAID trong dữ liệu kiểm thử. [Đối soát](06-financial-reconciliation.md)

## 9. Kiểm thử bảo mật

Các ca quyền truy cập theo hộ đã chạy cho hoá đơn, khoản thu, chứng từ, yêu cầu và QR đều bị từ chối đúng phạm vi. Cổng quét thư viện npm/pnpm không trả kết quả. Rà soát mục tiêu nhận diện phiên bản có cảnh báo từ nhà cung cấp và điều kiện ảnh hưởng. Gửi Gmail thực tế, ngân hàng và quét điện thoại qua LAN chưa được kiểm chứng. [Báo cáo bảo mật](07-security-audit.md)

## 10. Kiểm thử giao diện

Bốn kích thước 1920×1080, 1440×900, 1024×768 và 390×844 hiển thị được các màn đã kiểm tra. Hoá đơn chỉ có một dạng hiển thị đang hoạt động ở mỗi kích thước. Mở chi tiết, sao chép mã, chuyển giao diện tối và xác nhận lô căn hộ đã được quan sát. Nhãn trợ năng tiếng Việt trên nút mật khẩu bị lỗi. [Báo cáo giao diện](08-ui-ux-audit.md)

## 11. Kiểm thử tích hợp

Backend chạy trên schema mới sau Flyway và Hibernate validate. Nâng cấp tuần tự V1–V4 giữ bản ghi căn hộ cũ. Maven đạt 199 ca duy nhất qua hai lần chạy theo profile, Jest đạt 8 và Vitest đạt 80. Cả hai frontend có bản build sản xuất. API sử dụng đủ bảy endpoint lô, với thao tác lô căn hộ được thực hiện trên trình duyệt.

## 12. Tổng hợp lỗi

Có **3** lỗi mở gồm **0 S1, 1 S2, 2 S3, 0 S4**. BUG-INV-002 làm màn đang mở giữ dữ liệu trước phát hành. BUG-APT-001 chấp nhận tầng 31. BUG-UI-002 ảnh hưởng nhãn đọc màn hình khi hiển thị hoặc ẩn mật khẩu. [Sổ lỗi](05-defect-register.md)

## 13. Đánh giá mức độ đáp ứng yêu cầu

Các luồng nghiệp vụ chính đã có bằng chứng chạy thật trong phạm vi dữ liệu kiểm thử. Khả năng tương đương toàn bộ thao tác giữa hai giao diện vẫn ở mức một phần, đặc biệt với bộ lọc, biểu mẫu quản trị, lịch sử và sáu hộp thoại lô còn lại. [So sánh frontend](09-frontend-feature-parity.md)

## 14. Đánh giá khả năng bàn giao

**NO-GO.** Chưa đạt tiêu chí hiển thị hoá đơn mới trong phiên cư dân đang mở. Độ phủ nghiệm thu quyền truy cập, phụ thuộc và hành vi trên trình duyệt còn các ca chưa thực thi. [Tiêu chí bàn giao](10-release-readiness.md)

## 15. Kết luận và đề xuất xử lý

Ưu tiên sửa làm mới hoá đơn và kiểm thử hồi quy giữa hai phiên. Sau đó xử lý kiểm tra giới hạn tầng và nhãn trợ năng, hoàn tất rà soát thư viện và các ca nghiệm thu còn mở. Mã ứng dụng, migration và cơ sở dữ liệu bluemoon_db không bị thay đổi trong đợt kiểm thử. [Danh sách xử lý](11-bugfix-backlog.md)

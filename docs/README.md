# Danh mục tài liệu BlueMoon

Hướng dẫn khởi chạy hiện hành nằm trong [README của repository](../README.md). Chọn tài liệu theo phiên bản khi đối chiếu với thiết kế hoặc kết quả kiểm thử.

## Tài liệu tra cứu

| Chủ đề | Tài liệu |
| --- | --- |
| Yêu cầu học phần và truy vết | [Đề bài môn học](project/Tai%20lieu%20bai%20tap%20%282%29.pdf), [ma trận truy vết V2.0](testing/final-qa-v2/requirements-traceability.md), [ma trận truy vết trước V2.0](testing/requirements-traceability.md). |
| Kiến trúc và thiết kế dữ liệu | [Kiến trúc ứng dụng](../README.md#kiến-trúc), [hợp đồng dữ liệu](design/database-contract.md), [ERD V3](design/erd-to-be.md), [kiểm kê cột và ràng buộc](design/database-physical-inventory.md), [migration V1–V4](../Backend/src/main/resources/db/migration). Đọc migration V4 và báo cáo UAT khi thiết kế V3 chưa phản ánh thay đổi chứng từ ở V2.0. |
| API | [Spring Controllers](../Backend/src/main/java/com/example/demo/controller), [DTO](../Backend/src/main/java/com/example/demo/dto), [hợp đồng nghiệp vụ](design/database-contract.md), [API thay đổi trong V2.0](uat/V2.0.0-FINAL-UAT-REPORT.md). |
| Cài đặt và vận hành | [README](../README.md#cài-đặt-và-khởi-chạy), [Docker Compose MySQL](../mysql/docker-compose.yml), [cấu hình Backend](../Backend/.env.example), [cấu hình Frontend](../FrontEnd/.env.example), [hướng dẫn QR Demo](testing/qr-demo-payment.md). |
| Kiểm thử | [Kế hoạch smoke test](testing/smoke-test-plan.md), [smoke runner](../scripts/smoke-test.ps1), [UAT cuối V2.0.0](uat/V2.0.0-FINAL-UAT-REPORT.md), [kiểm thử phí gửi xe](uat/V2.0.0-PARKING-FEE-TEST-REPORT.md), [kiểm thử phản ánh](uat/V2.0.0-RESIDENT-REQUEST-TEST-REPORT.md), [kiểm thử thay đổi thời hạn hộ](uat/V2.0.0-HOUSEHOLD-EXTENSION-TEST-REPORT.md). |
| Phát hành và bằng chứng | [Release V2.0.0](https://github.com/baopnb06/bluemoon-apartment-management/releases/tag/v2.0.0), [kết quả UAT V2.0](testing/final-qa-v2/uat-final-results.md), [đánh giá sẵn sàng](testing/final-qa-v2/release-readiness.md), [lịch sử V1.0.0](project/release-v1.0.0.md), [ảnh kiểm thử](evidence/). |
| Bảo mật | [Đánh giá bảo mật](security/security-review-report.md), [kiểm kê phụ thuộc thời điểm baseline](security/dependency-audit.md). |

## Đề xuất lưu trữ sau khi xác nhận

Các mục dưới đây thuộc hồ sơ triển khai và nghiệm thu từng giai đoạn. Chúng vẫn được giữ trong repository để đối chiếu báo cáo học phần. Trước khi di chuyển hoặc loại bỏ, cần đối chiếu liên kết từ báo cáo, lưu bản sao và xác nhận với nhóm.

| Tài liệu | Lý do đề xuất |
| --- | --- |
| [Phân công Authentication](assignments/13-phan-cong-khoi-auth.md), [Cư trú](assignments/hoang-anh-resident.md), [Thu phí](assignments/hieu-fee-payment.md) | Phân công và prompt triển khai theo người trong các đợt trước. |
| [Hợp đồng tích hợp của nhóm](assignments/team-integration-contract.md), [baseline v0.1.0](project/development-baseline.md), [checklist baseline](project/baseline-readiness-checklist.md), [checklist bảo mật baseline](security/pre-baseline-security-checklist.md) | Tài liệu điều phối và danh sách kiểm tra của giai đoạn baseline. |
| [DATABASE-02](project/09-database-02.md), [Database Final Audit](project/10-database-final-audit.md), [VEH-01](project/11-veh-01-implementation.md), [VEH-02](project/12-veh-02-parking.md), [VEH-03](project/14-veh-03-parking-fees.md), [UTL-01](project/15-utl-01-utilities.md) | Các bản giao việc kèm prompt AI hoặc ghi chú triển khai. Đối chiếu tiêu chí còn được trích trong báo cáo trước khi lưu trữ. |
| [ERD AS-IS](design/erd-as-is.md), [audit cơ sở dữ liệu V3](design/database-final-audit.md) | Ảnh chụp kiến trúc và schema tại các mốc cũ. |
| [QA audit](testing/final-qa-audit.md), [QA retest](testing/final-qa-retest.md), [tổng hợp lỗi cũ](testing/final-defect-list.md), [tích hợp V1.1.0](testing/integration-v1.1.0.md), [sửa lỗi UAT giai đoạn 1](testing/final-uat-fix-phase1/) | Báo cáo trung gian. Khi lưu trữ cần chuyển cùng ảnh minh chứng và các tệp kết quả được tham chiếu. |

Các báo cáo theo mã kiểm thử trong `testing/` vẫn cung cấp bằng chứng chi tiết cho ma trận truy vết. PDF đề bài và các báo cáo UAT được giữ làm hồ sơ học phần. Bản README được cung cấp ở thư mục gốc có thể lưu cùng hồ sơ soạn thảo sau khi xác nhận bản chính.

## Xác minh cài đặt sau V2.0.0

Đã mô phỏng bản tải xuống mới bằng archive của `main` tại commit phát hành `4b82e93`. Cấu hình được tạo từ các tệp mẫu và điền bằng dữ liệu thử nghiệm. Docker dùng project, container và volume riêng. Backend dùng JDK 17.0.18 cùng Maven Wrapper 3.9.9. Frontend dùng Node.js 22.17.0 và npm 10.9.2.

| Bước | Kết quả thực tế |
| --- | --- |
| Cơ sở dữ liệu | `docker compose config --quiet` thành công. Container MySQL 8.4.13 đạt `healthy`. Tài khoản ứng dụng kết nối được từ host. |
| Khởi động Backend | `start-local.ps1` nạp tệp env, Flyway áp dụng đủ V1–V4 và bootstrap tạo Admin. |
| Khởi động Frontend | `npm ci` cài 1.512 gói. `npm start` biên dịch thành công với cảnh báo của dự án. Dùng loopback IPv6 cho Frontend vì IPv4 cổng 3000 đang có tiến trình khác. Origin vẫn là `http://localhost:3000`. |
| Smoke và Chrome | Runner đạt 9/9 kiểm tra HTTP, gồm CORS, đăng nhập, phân quyền và API dữ liệu. Chrome xác nhận đăng nhập bằng giao diện và mở được danh sách hộ gia đình qua API có xác thực. |
| Backend test và build | Maven Wrapper đóng gói thành công trên MySQL kiểm thử riêng. Lần mặc định có 194 Pass, 0 Fail, 5 Skip do điều kiện bật nhóm demo. Cả 5 test này đã chạy trong dòng QR Demo bên dưới. |
| QR Demo | 9/9 test của nhóm cấu hình QR, HTTP QR Demo và thao tác hàng loạt đạt trên schema demo riêng. |
| Frontend test và build | Jest đạt 8/8 với thời hạn 30 giây mỗi test. Production build thành công và còn cảnh báo ESLint từ mã nguồn hiện tại. |

Quy trình cài đặt cơ bản chạy khi SMTP và VietQR thật tắt. Việc gửi email và chuyển khoản qua ngân hàng cần cấu hình riêng, nằm ngoài phép thử này.

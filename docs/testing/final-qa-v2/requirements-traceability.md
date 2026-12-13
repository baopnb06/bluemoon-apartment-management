# Đối chiếu yêu cầu · BlueMoon V2.0

Repo có [ma trận yêu cầu v1.0.0](../requirements-traceability.md), [tài liệu phân công](../../assignments/team-integration-contract.md) và [hợp đồng dữ liệu](../../design/database-contract.md). Chưa tìm thấy bảng định nghĩa chính thức gắn số FR-01 đến FR-11 trong Git. Các nhãn FR dưới đây là ánh xạ dùng cho lượt QA này, theo phạm vi người dùng và các nhóm AUTH, RES, FEE, VEH, UTL đã được tài liệu hóa. Cần chủ dự án xác nhận ánh xạ trước khi ký nghiệm thu.

| Mã đối chiếu | Phạm vi | Bằng chứng chính | Tình trạng |
| --- | --- | --- | --- |
| FR-01 | Đăng nhập, đăng ký, hồ sơ, mật khẩu | Login, ResidentRegistration, AccountProfile, RegistrationOtp và OtpMailDelivery. | Logic tự động đạt, Gmail thật NOT TESTED |
| FR-02 | Tài khoản và quyền ADMIN/USER | AccountAdministration, AuthenticationSecurityRegression, ResAuth02. | PASS |
| FR-03 | Căn hộ và phòng | Res02, API kiểm mã, số phòng, diện tích và xóa lô nguyên tử. | PASS |
| FR-04 | Hộ gia đình, nhân khẩu, cư trú | Household, Res02, Res03, Res05, API chuẩn hóa và biên hiệu lực. | PASS theo fixture QA |
| FR-05 | Loại phí, đợt thu và phí tính tự động | FeeTypeAndCampaign, FeeCampaignIssuance, FeeContribution, SQL có 10 mã nền tảng. | PASS |
| FR-06 | Khoản thu, hóa đơn và công nợ | ApartmentCharge, InvoiceServiceIntegration, API và SQL theo V4. | PASS |
| FR-07 | Thu tiền, biên nhận và VietQR | PaymentLedger, VietQrService, PNG máy chủ và luồng V4. | Logic tự động đạt, ứng dụng ngân hàng và giao dịch thật NOT TESTED |
| FR-08 | Thông báo, yêu cầu và phản ánh | NotificationAndResidentPortal, Res04, phạm vi theo principal. | PASS theo fixture QA |
| FR-09 | Phương tiện, bãi đỗ, phí gửi xe | VehicleHttp, ParkingHttp, ParkingFeeHttp, điều kiện phương tiện đầu kỳ. | PASS theo fixture QA |
| FR-10 | Điện, nước và Internet | UtilityChargeHttp, giá trị nhà cung cấp và chống trùng. | PASS sau retest 11/11 |
| FR-11 | Dashboard và báo cáo tài chính | FeeStatistics, SQL toàn hệ thống và theo hộ, dữ liệu nguồn của Dashboard. | PASS cho số liệu đối soát |

[Xem báo cáo tổng hợp và phạm vi Chrome](final-qa-report.md) · [Kết quả từng mục UAT](uat-final-results.md)


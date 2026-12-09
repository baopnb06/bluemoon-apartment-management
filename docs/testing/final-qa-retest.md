# BlueMoon — Final QA Retest v1.0.0

## Vòng 3 · UC004 / Bài 9.2

Đề bài trang 48–49 và 106–111 yêu cầu quản trị viên tạo một khoản thu gắn với căn hộ, gồm mã căn chỉ có chữ và số, mô tả, loại `FIXED_COST` hoặc `SERVICE_COST`, số VND nguyên dương và hạn nộp. Thành công phải lưu khoản và thông báo, còn dữ liệu sai phải có phản hồi và không tạo khoản. Hai bảng kiểm thử Bài 9.2 dùng chung các ca mã căn trống, căn không tồn tại, số tiền trống, hạn nộp trống và ca thành công. Bổ sung kiểm tra định dạng, ngày không hợp lệ, số tiền âm/lẻ, hộ không khớp và quyền. [PDF gốc](../project/Tai%20lieu%20bai%20tap%20%282%29.pdf)

### Thiết kế và giới hạn V3

- Nút **Tạo khoản thu riêng** nằm trong tab **Khoản thu (Bill)** ở `/admin/bill`. Danh sách chọn thể hiện căn và hộ hiệu lực. Biểu mẫu chọn hai loại phí, mô tả, số tiền và hạn nộp. Sau thành công, danh sách hiển thị bill, mô tả và hạn đã lưu.
- `POST /api/admin/bills/apartment-charges` chọn đúng một hộ hiệu lực ở căn và yêu cầu có cư dân nhận thông báo. `BillIssuanceService` phát hành bill và thông báo trong cùng transaction. Endpoint tạo bill legacy vẫn trả 405. Invoice, thanh toán và cổng cư dân sử dụng các endpoint V3 hiện có.
- V3 có nhánh lưu số tiền khai báo `PROVIDER_AMOUNT`. Hai loại phí UC004 riêng ghi số tiền do Admin nhập và không gắn chứng từ tiện ích. Không dùng diện tích hoặc số xe giả. Khóa V3 cho một đợt bắt buộc mỗi loại mỗi tháng và mỗi hộ một bill trong đợt. Vì vậy phạm vi được nghiệm thu là **một khoản riêng cho mỗi loại, mỗi hộ, mỗi tháng lập**. Yêu cầu thêm khoản độc lập cùng loại trong phạm vi đó trả 409. Để nới ràng buộc cần thiết kế schema được phê duyệt. [Database contract](../design/database-contract.md)
- UUID yêu cầu được giữ khi retry cùng nội dung. Phản hồi phát hành lại dùng chính bill và snapshot đã lưu. Cùng khóa với nội dung khác trả 409. Giao diện quản lý đợt thu chung không chỉnh sửa hay hủy các đợt do UC004 quản lý. Các luồng tính phí/tiện ích/đóng góp sẵn có giữ cách phát hành riêng theo nguồn nghiệp vụ của chúng.

### Phân loại nghiệm thu đề bài và MVP

| Phạm vi | Điều kiện |
| --- | --- |
| UC004 và Bài 9.2 | Kiểm thử tạo riêng cho một căn, đúng hai loại phí, phản hồi đầu vào và phân phối thông báo. Giới hạn số khoản cùng loại theo tháng là giới hạn V3. Việc chỉnh sửa hoặc xóa trực tiếp bill đã phát hành vẫn bị chặn để giữ chứng từ. |
| Đăng ký và khôi phục tài khoản qua email | Đăng ký là một luồng được nêu ở trang 8. PDF không chỉ định SMTP là giao thức bắt buộc. Phân công AUTH-02/AUTH-04 của dự án dùng OTP qua email và yêu cầu giao thư thật khi triển khai luồng đó. Trạng thái SMTP thật **BLOCKED**. Mail stub chỉ dùng để kiểm thử logic. Email thông báo khoản thu là phần mở rộng của thông báo trong ứng dụng theo FEE-05. |
| Thanh toán trực tiếp và QR | Trang 40 của đặc tả chung nêu cả nộp trực tiếp và quét QR. Bài 9.2 cũng có ví dụ tích hợp QR. FEE-04 thu hẹp phạm vi MVP xuống ledger tiền mặt/chuyển khoản đã đối soát, còn QR chờ provider và callback đã xác minh. QR thật **BLOCKED** khi nghiệm thu đầy đủ đề bài và là chức năng mở rộng so với MVP thu trực tiếp. |
| Các nhóm còn lại | Đối chiếu lại Admin/cư dân, hộ–căn–phòng–nhân khẩu và lịch sử cư trú, tìm kiếm/thống kê, phản ánh, các loại phí và đóng góp, xe/thuê chỗ, điện/nước/Internet, hóa đơn, ledger và thông báo qua ma trận truy vết và toàn bộ suite. |

### Nguồn thay đổi trong vòng 3

- Backend nhận và xác thực dữ liệu ở `AdminBillController`, `FeeExceptionHandler`, `ApartmentChargeRequest` và `ApartmentChargeType`. `ApartmentChargeService`, `HouseholdRepository`, `FeeTypeRepository` và `BillIssuanceServiceImpl` xử lý phát hành, khóa đối tượng và snapshot.
- `FeeTypeService` và `FeeCampaignService` bảo vệ danh mục và đợt thu do UC004 quản lý. `NotificationService`, `InvoiceDtos` và `InvoiceService` đưa mô tả và hạn nộp theo bill vào các luồng hiện có.
- Frontend thêm `ApartmentChargeDialog.jsx` vào `BillTable.js` và hiển thị mô tả khoản thu trong danh sách và chi tiết hóa đơn tại `views/user/billing/index.jsx`. Backend thêm `ApartmentChargeHttpTests.java`. Quy tắc về catalog, snapshot và giới hạn khóa được bổ sung vào database contract. [Database contract](../design/database-contract.md)

### Kết quả vòng 3

| Hạng mục | Kết quả |
| --- | --- |
| Maven và MySQL 8.4.13 | `mvn.cmd -o -B verify` **154/154 PASS**, 0 lỗi, 0 bỏ qua. `ApartmentChargeHttpTests` **3/3**. AUTH-05 **16/16**. Các nhóm AUTH, RES, FEE, VEH và UTL đều được chạy lại. |
| Frontend production | `npm.cmd run build` **PASS**, còn cảnh báo ESLint. Chrome dùng bundle này với API thật tại loopback. |
| Chrome | **36/36 PASS**, 0 lỗi. Gồm đủ 34 ca vòng 2 và hai ca UC004 trên Admin/cư dân. Ca mới quan sát HTTP 400 có chủ đích với ngày sai và HTTP 201 sau khi sửa. |
| HTTP và đối soát MySQL | **17/17 nhóm PASS**, 146 request và 33 khẳng định SQL trong bộ chạy chính và bổ sung. Sáu luồng tích hợp A–F, quyền chéo hộ, thông báo phí xe/tiện ích, thu lùi ngày và UC004 đều có kiểm chứng. |
| Cài mới và schema freeze | MySQL Community 8.4.13 riêng, schema trắng `bm_round3_accept`. Flyway áp đúng V1–V3 với checksum `33931021`, `2054242632`, `-459997647`. Hibernate validate qua. Trước nạp dữ liệu QA có 25 bảng, 51 căn seed, 10 loại phí seed và đúng một Admin có mật khẩu BCrypt. Git không ghi nhận thay đổi migration. |

Khởi động lại giữ nguyên số căn, loại phí, Admin, seed nghiệp vụ, payment, yêu cầu cư dân và lịch sử Flyway. Flyway không chạy migration lại. Sau Chrome, ledger tự nguyện của hộ QA có bốn giao dịch PAID tổng **72.000 ₫**. Bằng chứng có 22 ảnh mới. SHA-256 xác nhận cả 45 ảnh của các vòng trước còn nguyên. [Kết quả từng ca và đối soát sau Chrome](../evidence/final-qa-round3/results.json)

Vòng 2 chỉ có phát hành theo đợt, nên Admin không thể hoàn tất kịch bản nhập riêng Bài 9.2. Vòng 3 kiểm cả năm ca gốc và các biến thể. Tài khoản cư dân gọi API ghi nhận bị từ chối. Dữ liệu không hợp lệ không tạo bill hay danh mục dở dang. Gửi lại cùng UUID và nội dung trả đúng bill cũ. Khóa cũ với nội dung khác hoặc yêu cầu lập bill thứ hai cùng loại, hộ và tháng trả 409. Test ép lỗi sau khi ghi thông báo xác nhận rollback cả bill và thông báo, sau đó retry thành công.

- Phí cố định **500.000 ₫** của căn QA `FQAB`, hạn **27/12/2026**, được lập hóa đơn và ghi một payment PAID. SQL và dashboard lọc ngày **03/12/2026** cùng ghi **500.000 ₫** thực thu cho loại phí đó, không còn công nợ trên hóa đơn. Snapshot giữ loại, số tiền và hạn đã nhập. Hai thông báo đến hai thành viên đúng hộ, hộ còn lại không thấy bill hoặc thông báo. [Chi tiết hóa đơn trên cổng cư dân](../evidence/final-qa-round3/user-uc004-invoice.png)
- Chrome thử hạn quá khứ, sửa ngày và tạo phí dịch vụ **625.000 ₫**, hạn **28/12/2026**, cho cùng căn. Admin và cư dân đúng hộ thấy ngay mô tả đã lưu. Khoản mới còn UNPAID, chưa gộp hóa đơn. Hóa đơn vẫn do Admin lập và phát hành qua V3. [Phản hồi ngày sai](../evidence/final-qa-round3/admin-uc004-invalid.png) · [Danh sách Admin](../evidence/final-qa-round3/admin-uc004-issued.png) · [Danh sách cư dân](../evidence/final-qa-round3/user-uc004-bill.png)
- Các ca hồi quy xác nhận hóa đơn bắt buộc của hộ A vẫn là **1.200.000 ₫**, phí xe theo đăng ký hiệu lực và ba khoản tiện ích vẫn phát hành, thông báo đúng hộ. Lọc riêng hộ A theo ngày **03/12/2026** trong Chrome cho **12.000 ₫** thực thu từ ledger. [Dashboard theo ngày thu](../evidence/final-qa-round3/admin-collection-date.png)

### Kết luận vòng 3

- **Đáp ứng đầy đủ đề bài: NO-GO.** UC004 và các ca tạo khoản của Bài 9.2 đã đạt trong phạm vi trên. V3 giới hạn một khoản riêng mỗi loại, hộ và tháng lập. Giao dịch QR trong đặc tả chung và việc giao OTP thật cho luồng tài khoản chưa được nghiệm thu. Chứng từ đã phát hành giữ snapshot và không có thao tác sửa hoặc xóa trực tiếp như màn legacy.
- **Bàn giao MVP: GO cho quản trị, thu trực tiếp và cổng tra cứu với tài khoản đã cấp.** Phạm vi này chấp nhận giới hạn V3 và dùng thông báo trong ứng dụng. Triển khai đăng ký và khôi phục tự phục vụ vẫn cần nghiệm thu SMTP thật. QR thật và email nhắc phí tiếp tục **BLOCKED**.
- Cảnh báo Flyway/ESLint và các mục điều hướng, log đã ghi trong danh sách lỗi vẫn còn. Kiểm thử trao đổi tệp Import/Export giữ phạm vi kiểm tra màn hình, dữ liệu NULL và tìm kiếm của vòng trước. [Ma trận truy vết](requirements-traceability.md) · [Danh sách lỗi](final-defect-list.md)

## Vòng 2 · Bằng chứng lịch sử

### Phí xe, cổng thanh toán và ngày nộp

Vòng 2 giữ working tree vòng 1 trên `release/v1.0.0`, HEAD `84014f5`. Đối chiếu yêu cầu gốc trang 6–8, 40–50 và Bài 9.2–9.3 với các module, contract V3 và ma trận bên dưới. [Đề bài PDF](../project/Tai%20lieu%20bai%20tap%20%282%29.pdf) · [Ma trận truy vết](requirements-traceability.md) · [Danh sách lỗi](final-defect-list.md)

**Kết luận vòng 2: NO-GO cho nghiệm thu đầy đủ v1.0.0.** QA-03, QA-05 và QA-06 đã qua kiểm thử lại. Luồng khoản phí chung riêng cho một căn theo UC004/Bài 9.2 còn thiếu. Nghiệm thu SMTP và QR thật vẫn **BLOCKED**.

| Mã | Trước vòng 2 | Thay đổi vòng 2 |
| --- | --- | --- |
| QA-03 | PDF trang 8 quy định phí tháng theo thông tin phương tiện đăng ký. Bản đóng gói vòng 1 loại xe hộ B còn đăng ký hiệu lực vì truy vấn đếm yêu cầu hợp đồng thuê. | Đếm theo hiệu lực của hộ và đăng ký tại ngày đầu tháng theo giờ Việt Nam. Khoảng nửa mở xử lý chuyển hộ ở đúng ngày chốt. Với lịch sử trùng khoảng, lấy đăng ký hiệu lực mới nhất của biển số. Từ chối kết thúc đăng ký xuyên qua ngày chốt đã có bill cùng loại. Vẫn sử dụng giá từ campaign và phát hành bằng `BillIssuanceService`. [Quy tắc VEH-03](../project/14-veh-03-parking-fees.md) |
| QA-05 | Bản vòng 1 tái hiện `POST /api/payments/process` trả 404 từ luồng `Bill Payment Service`. Route backend cũ không có mapping. Hai endpoint xác nhận trực tiếp cũ vốn đã bị vô hiệu hóa. | Route `/user/payment` mở cổng V3 ở tab Hóa đơn, đọc qua `GET /api/user/billing/overview`. Màn v1 và mã submit cũ đã được gỡ. Cư dân thấy hướng dẫn đối soát và trạng thái QR chưa hỗ trợ. Ghi nhận vẫn qua `POST /api/admin/payments` với quyền Admin. Endpoint cũ tiếp tục được loại bỏ để mọi ghi nhận đi qua ledger. |
| QA-06 | Bài 9.3 yêu cầu chọn ngày nộp. Gửi `paidOn=2026-12-02` vào JAR vòng 1 vẫn lưu `paid_at` và `recorded_at` ngày 2026-12-09. | Trường ngày nộp mặc định theo ngày Việt Nam, có thể lùi ngày và từ chối ngày tương lai ở cả UI/API. Admin truyền `paidOn`, lưu đầu ngày đó trong `paid_at` và giữ giờ ghi nhận thực tế trong `recorded_at`. Replay cùng khóa với ngày khác trả 409. Client cũ bỏ trường vẫn nhận mặc định thời điểm hiện tại. API báo cáo/lịch sử và UI dùng đúng ngày nộp. |

### Kết quả thực tế vòng 2

| Kiểm tra | Kết quả |
| --- | --- |
| Maven `verify` | **151/151 PASS**, 0 failure, 0 error, 0 skipped, gồm **16 ca AUTH-05** và **9 ca ParkingFeeHttpTests**. Chạy toàn bộ suite trên MySQL Community 8.4.13, JDK 17.0.18, Maven 3.9.13. |
| Frontend và Chrome | `npm.cmd run build` **PASS** với cảnh báo ESLint. Chrome headless dùng bundle production và API thật, **34/34 PASS**, gồm 31 ca cũ và 3 ca mới. Không có phản hồi HTTP lỗi trong các ca trình duyệt. |
| HTTP/SQL trên bản đóng gói | **16/16 nhóm PASS**, 120 request và 29 đối soát SQL trong runner chính và bổ sung. Kiểm tra riêng năm route ghi legacy trả đúng 405/410. Cư dân đọc được cổng V3, thử ghi Admin nhận 403 và ledger giữ nguyên. |
| MySQL và schema | Datadir mới `.tmp/final-round2/mysql-data`, loopback 33393, schema riêng cho test, JAR vòng 1 và acceptance vòng 2. V1–V3 checksum `33931021`, `2054242632`, `-459997647`, đều `SQL` và thành công. Hibernate validate qua với 25 bảng kể cả Flyway history. Seed có 51 căn, 10 loại phí và một Admin bootstrap, đăng nhập thực tế thành công. Restart sau acceptance giữ nguyên 54 căn, 10 loại phí, một Admin bootstrap, một căn demo, 11 payment, ba yêu cầu và ba dòng history. Git diff migration rỗng. |

Trong kỳ 01/2027, hộ A có một xe kèm hợp đồng, phát hành một bill **70.000 ₫**. Xe hết hạn đúng ngày chốt của A bị loại. Hộ B có hai xe còn hiệu lực chưa thuê chỗ, gồm một xe chuyển từ A đúng ngày chốt, phát hành một bill **140.000 ₫**. Phát hành lại giữ nguyên số lượng và tiền. Maven kiểm tra từ chối chuyển đăng ký qua ngày chốt đã phát hành và giữ nguyên snapshot. Thông báo phí xe và tiện ích cùng qua kiểm tra đúng hộ và không trùng khi phát hành lại.

Invoice bắt buộc của hộ A có hai bill, tổng **1.200.000 ₫**. Cả invoice và hai bill chuyển PAID qua một payment với `paid_at` ngày **02/12/2026**, trước ngày hệ thống ghi nhận **09/12/2026**. Báo cáo ngày 02/12 và SQL cùng trả 1.200.000 ₫. Cùng khóa đổi sang ngày khác trả 409, ngày tương lai trả 400. Chrome tiếp tục ghi 12.000 ₫ đóng góp ngày **03/12/2026** và dashboard lọc đúng 12.000 ₫. MySQL có bốn payment đóng góp, tổng 72.000 ₫. Trước hai lượt thu UI, số liệu tháng 12 của hộ A khớp **1.548.456 ₫ phải thu**, **1.250.000 ₫ thực thu** và **348.456 ₫ nợ bắt buộc**. Sau Chrome và restart, API và SQL khớp **1.272.000 ₫ thực thu tháng** và **12.000 ₫ thực thu ngày 03/12**, với phải thu và công nợ giữ nguyên.

Các ca cư trú, yêu cầu cư dân, thông báo theo hộ, phí AREA và tiện ích tiếp tục qua. SMTP xác minh/khôi phục tài khoản và giao dịch QR thật chưa được xác minh. Bộ test OTP dùng mail stub. Các kiểm tra chéo hộ trong AUTH/RES/FEE và smoke V3 qua API thật được chạy lại.

Ảnh vòng 2 lưu riêng 18 tệp. Hash của 27 ảnh audit và vòng 1 được kiểm tra giữ nguyên. [Phí xe theo đăng ký](../evidence/final-qa-round2/admin-parking-at-cutoff.png) · [Cổng thanh toán V3](../evidence/final-qa-round2/user-payment-v3.png) · [Biên nhận ngày nộp](../evidence/final-qa-round2/admin-dated-payment.png) · [Dashboard theo ngày thu](../evidence/final-qa-round2/admin-collection-date.png)

Cơ sở dữ liệu chính, stash và các migration được giữ nguyên. Mọi thay đổi vẫn ở working tree nhánh hiện tại, chưa commit hoặc push.

### Rà soát điều kiện phát hành

| Phạm vi | Đối chiếu |
| --- | --- |
| Yêu cầu v1.0 trang 6–7 | Cư trú, tài khoản, quản trị, thu theo đợt, đóng góp, tìm kiếm và báo cáo có luồng V3. Luồng thu dịch vụ/quản lý, hóa đơn, tiền mặt và thông báo trong ứng dụng được đối soát cùng các regression vòng 1. |
| Quản lý một khoản riêng cho căn ở trang 45–50 và Bài 9.2 | **PARTIAL.** Đợt thu V3 hỗ trợ tạo/sửa/hủy trước phát hành. Yêu cầu chi tiết UC004/Bài 9.2 nhập trực tiếp mã căn, loại, số tiền và hạn để tạo một khoản độc lập chưa có luồng V3 tương đương cho loại phí chung. API tạo/sửa/xóa bill legacy trả 405. Giữ bất biến chứng từ đã phát hành là giới hạn MVP riêng. |
| Xe, điện/nước/Internet và Bài 9.3 | Đã có phí theo đăng ký, chứng từ tiện ích liên kết bill và form Admin chọn ngày nộp. Chốt đầu tháng, không chia tiền theo số ngày và thu hóa đơn toàn phần là quy tắc MVP đã ghi trong contract V3. |
| SMTP và QR | **BLOCKED** cho nghiệm thu tích hợp thật. Logic OTP dùng mail stub trong test. Cổng cư dân đọc V3, tiền mặt Admin qua ledger. QR thuộc yêu cầu mở rộng trang 40 và còn thiếu cấu hình provider cùng kiểm thử callback. |

### Phạm vi thay đổi

- Phí xe và khóa lịch sử đăng ký: `VehicleRepository`, `ParkingRentalRepository`, `BillRepository`, `ParkingFeeService`, `VehicleService`, `ParkingFees.jsx` và `ParkingFeeHttpTests`.
- Thanh toán cư dân: `routes.js`, `views/user/billing/index.jsx` và gỡ bốn file trong `views/user/payment/` sau khi đối chiếu import. Cổng V3 tiếp tục dùng cùng kiểm tra phạm vi hộ.
- Ngày nộp và thống kê: `RecordPaymentRequest`, `PaymentLedgerService`, `AdminPaymentController`, `PaymentHistoryItem`, `AdminInvoiceController`, `AdminFeeStatisticsController`, `FeeStatisticsService`, `AdminFeePayments.jsx`, `feeStatistics/index.jsx` và regression đóng góp ledger.
- Tài liệu: README, quy tắc VEH-03, hợp đồng V3 và hợp đồng nhóm, ma trận, danh sách lỗi và báo cáo này.

## Vòng 1 · Bằng chứng lịch sử

Ngày 09/12/2026, trên working tree của `release/v1.0.0` dựa trên `84014f5364ee28415c86f106c63d219a4453da3b`. Báo cáo audit và ảnh chụp mốc ban đầu được giữ làm đối chứng. [Audit ban đầu](final-qa-audit.md) · [Ma trận hiện tại](requirements-traceability.md) · [Danh sách lỗi](final-defect-list.md)

**Kết luận vòng 1: NO-GO.** P0 QA-01 và các lỗi QA-02, QA-04, QA-07, QA-12, QA-13 đã qua retest. QA-03 và QA-05 vẫn thất bại ở kiểm thử nghiệp vụ. QA-06 còn thiếu chọn ngày nộp. SMTP và QR thật vẫn **BLOCKED**.

## Sửa lỗi và bằng chứng trước khi sửa

| Mã | Nguyên nhân gốc | Thay đổi |
| --- | --- | --- |
| QA-01 · P0 | Hộ V3 được tạo trong transaction với chủ hộ, nhưng trạng thái căn vẫn là `VACANT`. Preview AREA loại theo trạng thái căn hiện tại. Truy vấn hộ theo ngày cũng dùng `end_date >= cutoff`, có thể đưa cả hộ cũ và hộ mới vào cùng ngày chuyển. Trên JAR `84014f5`, SQL xác nhận căn 80 m² có hộ hiệu lực, `VACANT` và 0 bill AREA. | Tính theo hộ hiệu lực ngày đầu kỳ với khoảng `[start_date, end_date)`. Chốt lại hiệu lực khi khóa hộ lúc ghi bill mới. Tạo/cập nhật/kết thúc hộ đồng bộ trạng thái hiện tại trong transaction. Thay căn giữ quy trình đóng hộ cũ, tạo hộ mới. V3 update và các đường cập nhật trạng thái legacy chặn `VACANT` khi hộ đang hiệu lực. Phí đã phát hành giữ nguyên snapshot và khóa nguồn. |
| QA-02 · P1 | Java Flight Recorder trên JAR đối chứng ghi `IllegalArgumentException` tại `PaymentLedgerService.recordVoluntaryBill:104` ← `record:65`. Ledger cũ đòi khớp tiền đóng với `amountOf(bill)` bằng 0 do `amount_due=NULL`. Exception được handler chung đổi thành 500, SQL ghi 0 payment. | Nhánh `OPEN_CONTRIBUTION` nhận VND nguyên dương từ cư dân hợp lệ của hộ, giữ `amount_due=NULL`, cho phép nhiều lượt đóng với khóa riêng. Ghi ledger và trạng thái trong cùng transaction. Cùng khóa và cùng nội dung trả bản ghi gốc, khóa cũ với dữ liệu khác trả 409. UI giữ khóa ở lần thử lại khi chưa nhận biên nhận. |
| QA-04 · P1 | `IllegalStateException` của ledger khi hóa đơn đã tất toán rơi vào handler RuntimeException và trả 500. | Controller trả 409 cho xung đột nghiệp vụ và 400 cho dữ liệu thu sai. Ledger bắt buộc vẫn giữ một giao dịch PAID cho mỗi invoice. |
| QA-07 · AUTH-05 | Ref `origin/test/auth-05-security` có duy nhất commit thiếu `55514cc17022ffc007289443202d0b3cdc31a3a7`. AUTH-04 `12bdff4` đã có trong HEAD. Commit AUTH-05 thêm đúng ba file, gồm suite 16 ca, báo cáo và ảnh logout. Diff không có mã bảo mật runtime. | Kiểm tra rồi áp patch vào working tree. Suite nguyên bản giữ các assertions về role, JWT, session, CORS, thông tin xác thực và quyền Admin liên module. |
| QA-12 · P1 | JAR đối chứng trả 500 tại `GET /api/apartments/list` do gọi `getType().name()` khi trường `type` tùy chọn là NULL. | Mapper list/filter giữ giá trị NULL. Tab legacy hiển thị **Chưa xác định**, phân biệt lỗi tải, đang tải và danh sách rỗng. DTO V3 và dữ liệu căn giữ nguyên khả năng lưu thiếu loại. |
| QA-13 · P2 | Mỗi phản hồi thông báo tạo mảng state mới, đổi dependency của callback và chạy lại effect fetch ngay. Audit trước đó ghi 47 request trong 2 giây. | Navbar so sánh ID đã thấy bằng ref. Callback ổn định và dùng khoảng polling 180 giây. |

## File thay đổi

| Phạm vi | File |
| --- | --- |
| AUTH-05 từ commit nguồn | `AuthenticationSecurityRegressionTests.java`, `docs/testing/auth-05.md`, `docs/testing/evidence/auth-05-logout.png` |
| Phí và cư trú | `BillRepository.java`, `HouseholdRepository.java`, `BillIssuanceServiceImpl.java`, `FeeCampaignIssuanceService.java`, `HouseholdService.java`, `HouseholdHttpTests.java`, `FeeCampaignIssuanceServiceTests.java` |
| Ledger | `RecordPaymentRequest.java`, `PaymentLedgerService.java`, `AdminPaymentController.java`, `FeeExceptionHandler.java`, `FeeContributionServiceIntegrationTests.java`, `AdminFeePayments.jsx` |
| Căn hộ | `ApartmentAPIController.java`, `GlobalExceptionHandler.java`, `ApartmentRepository.java`, `AdminApartmentRoomService.java`, `ApartmentService.java`, `Res02HttpTests.java`, `views/admin/apartment/index.jsx`, `ApartmentTable.js` |
| Thông báo | `NavbarLinksAdmin.js` |
| Bàn giao | Báo cáo này, ma trận truy vết, danh sách lỗi và ảnh mới trong `docs/evidence/final-qa-retest/` |

## Môi trường và số ca thực tế

| Kiểm tra | Trước sửa | Sau sửa |
| --- | --- | --- |
| Maven verify | Audit gốc 129 qua, 0 lỗi, 0 bỏ qua | **149 qua, 0 thất bại, 0 lỗi, 0 bỏ qua**, 32 lớp test. Gồm 16 ca AUTH-05 và 4 ca hồi quy bổ sung. Đã đóng gói lại sau lần verify cuối. |
| Frontend production build | Build thành công, có cảnh báo ESLint | **PASS**, vẫn có cảnh báo ESLint. |
| Chrome thật, production bundle và Backend thật | 27 qua, 2 thất bại trong 29 ca | **31/31 PASS**. Chạy lại đủ 29 ca, thêm polling Admin và ghi đóng góp qua UI. Hai role có 0 request thông báo trong khoảng đo 2 giây sau khi trang ổn định. |
| Luồng HTTP và SQL | Audit gốc 110 request và 25 đối soát | **14 nhóm qua, 2 nhóm thất bại**, với 112 request HTTP và 26 đối soát SQL trong hai script retest. Sau Chrome đối soát thêm 3 ledger PAID, tổng 60.000 ₫. |
| Flyway, Hibernate, seed và Admin | Fresh V1–V3, restart qua | **PASS**. MySQL Community 8.4.13 native, datadir mới `.tmp/final-retest/mysql-data`, loopback 33392. JDK 17.0.18, Maven 3.9.13, Node 22.17.0, Chrome 158 headless. Schema riêng cho JAR đối chứng, Maven và acceptance cuối. |
| SMTP và QR thực tế | BLOCKED | **BLOCKED**. SMTP dùng mail stub cho test logic xác minh, các khoản thu thực thi trong sandbox là tiền mặt qua ledger. |

Backend chạy `mvn.cmd -o -B verify` với cache trong workspace. Frontend chạy `npm.cmd run build` với API loopback cổng 19090 và phục vụ bundle ở `http://localhost:3000`. Flyway schema trắng áp V1, V2 và V3 loại `SQL`, checksum lần lượt `33931021`, `2054242632`, `-459997647`, đều `success=1`. Hibernate validate qua, 25 bảng kể cả history. Seed có 51 căn, 10 loại phí và một Admin có hash BCrypt. Hai tài khoản dùng cho Chrome được gắn vào hồ sơ QA bằng fixture SQL riêng, còn logic xác minh tài khoản được kiểm qua test mail stub. Không có schema chính trong JDBC URL sử dụng.

Sau toàn bộ kiểm thử, restart trên cùng schema cho thấy Flyway đã ở V3, fixture seed đã có và Admin được bỏ qua khi bootstrap lại. Các số đếm trước/sau giữ nguyên 54 căn, 10 loại phí, một Admin bootstrap, một căn demo, 10 payment, ba yêu cầu và ba dòng Flyway history. Quét lại log retest không thấy marker mật khẩu fixture hoặc JWT. Hai literal mật khẩu mẫu cũ trong lịch sử vẫn được ghi ở QA-11.

## Luồng nghiệm thu trên bản đóng gói cuối

| Luồng | Kết quả |
| --- | --- |
| A · Căn, phòng, hộ, tài khoản | **PARTIAL.** API tạo hai căn thiếu loại, phòng và hai hộ có hai membership/hộ. Trạng thái căn chuyển sang `OCCUPIED`. PUT V3 và cập nhật legacy sang `VACANT` khi hộ còn hiệu lực đều trả 409. List/filter legacy và V3 trả 200, giữ NULL. Maven kiểm tra đóng hộ, chuyển hộ, OTP và tài khoản. SMTP thật còn chặn nghiệm thu nhận mã. |
| B · Đăng ký xe, thuê chỗ, tính và phát hành | **PARTIAL.** Hộ A có một hợp đồng `ACTIVE` và đúng một bill xe máy 70.000 ₫ sau replay. Xe đã đăng ký của hộ B, chưa thuê chỗ, vẫn vắng khỏi preview. Đây là QA-03 còn mở. |
| C · Điện, nước, Internet | **PASS.** Phát hành lặp ba nguồn, MySQL có một bill cho mỗi chứng từ với 123.456 ₫, 45.000 ₫ và 180.000 ₫. Qua cả B và C, bốn bill tạo đúng tám thông báo cho hai thành viên của A, không gửi sang B. Cổng cư dân trả đủ bốn thông báo tương ứng. |
| D · Đợt thu, bill, invoice, thanh toán, thông báo, thống kê | **PASS.** Fixture giữ `VACANT` để mô phỏng dữ liệu cũ. Căn 80 m² sinh 640.000 ₫ phí dịch vụ và 560.000 ₫ phí quản lý, một bill mỗi loại sau replay. Hộ cũ có ngày kết thúc bằng ngày chốt và căn trống không có bill. Invoice và hai bill `PAID`, một ledger 1.200.000 ₫. Hai thông báo bill, một đã đọc. Sai tiền trả 400, khóa mới sau tất toán trả 409, bốn replay đồng thời cùng khóa giữ đúng một ledger. |
| E · Đóng góp | **PASS.** Một bill `VOLUNTARY / OPEN_CONTRIBUTION`, `amount_due=NULL`. Ghi 35.000 ₫ và 15.000 ₫, retry đồng thời trả cùng ID. Từ chối người ngoài hộ, số tiền lẻ và dùng lại khóa với số tiền khác. Chrome ghi thêm 10.000 ₫ và hiển thị biên nhận. MySQL xác nhận ba giao dịch `PAID` với tổng 60.000 ₫. |
| F · Yêu cầu của cư dân | **PASS.** Cư dân gửi, Admin duyệt, resident thấy `APPROVED`. MySQL lịch sử chứa người duyệt, thời điểm, hộ và số điện thoại đã cập nhật. Duyệt lại trả 409. |

Tháng 12/2026, hộ A trước giao dịch Chrome có **1.548.456 ₫ phải thu**, **1.250.000 ₫ thực thu** và **348.456 ₫ công nợ bắt buộc**. API thống kê và dữ liệu ledger khớp phép tính gồm 1.200.000 ₫ thanh toán hóa đơn và 50.000 ₫ đóng góp. Sau lượt đóng Chrome và restart, API và SQL cùng xác nhận thực thu tăng lên **1.260.000 ₫**, hai số phải thu và công nợ giữ nguyên. Tiền gửi xe thuộc kỳ 01/2027. Các truy cập bill, invoice, payment, thông báo và yêu cầu của hộ khác bị từ chối. Đã chạy lại toàn bộ regression AUTH, RES, FEE, VEH, UTL, gồm migration, rollback, concurrency và phân quyền.

## Điều kiện còn mở

- **QA-03.** Cần chốt tính phí cho mọi xe đăng ký như PDF trang 8 hay chỉ xe thuê chỗ như quy tắc VEH-03 đang triển khai.
- **QA-05.** Trang thanh toán legacy vẫn gọi `POST /api/payments/process`, trả 404 khi kiểm tra API địa phương. Chrome qua ca mở menu, cổng tra cứu V3 vẫn qua.
- **QA-06.** Form ledger vẫn dùng thời gian hệ thống thay cho ngày nộp do Admin chọn.
- **QA-B01 và QA-B02.** Chưa xác nhận giao thư SMTP và callback QR thật. Logout trình duyệt xóa JWT local, JWT đã cấp tiếp tục theo thời hạn và điều kiện thu hồi hiện có.
- Các thay đổi occupancy chạy khi thao tác nghiệp vụ trên hộ và căn. Trường trạng thái đã lưu có thể chưa phản ánh ngày bắt đầu/kết thúc đã hẹn khi ngày tự chuyển mà chưa có thao tác. Thu phí AREA vẫn xét khoảng hiệu lực tại ngày chốt. Dữ liệu lịch sử không được cập nhật hàng loạt.
- Chrome kiểm tra tab legacy, dữ liệu thiếu loại và tìm kiếm; luồng trao đổi tệp Import/Export không có ca thực thi riêng. README phần thu V3 và các cảnh báo kỹ thuật đã ghi trong danh sách lỗi vẫn còn.

## Minh chứng

- [Danh sách căn legacy hiện loại chưa xác định](../evidence/final-qa-retest/admin-apartment-legacy.png)
- [Biên nhận đóng góp tạo qua UI](../evidence/final-qa-retest/admin-voluntary-payment.png)
- [Cổng thông báo và khoản thu cư dân](../evidence/final-qa-retest/user-billing.png)
- [Thống kê tài chính Admin](../evidence/final-qa-retest/admin-fee-statistics.png)
- [Yêu cầu cư dân đã xử lý](../evidence/final-qa-retest/user-requests.png)

Giữ 13 ảnh audit ban đầu, xác nhận hash không đổi. Retest lưu 14 ảnh riêng. Migration V1–V3, database chính và stash không thay đổi. Working tree chưa commit, không tạo nhánh, merge, push hoặc tag trong đợt sửa.

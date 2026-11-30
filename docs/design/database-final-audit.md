# DATABASE-02 FINAL AUDIT

Đối chiếu trực tiếp [PDF đề bài](../project/Tai%20lieu%20bai%20tap%20%282%29.pdf) với [checklist](../project/10-database-final-audit.md), V1/V2, V3, các Entity/Enum/Repository, seed và metadata MySQL. Số trang dưới đây là số in trong PDF. Đã đọc trang 6–8, 40–50, 59–67, 71–80, Bài 9.2 trang 106–111 và Bài 9.3 trang 112–116. Đã xem sơ đồ nghiệp vụ chương 6, hình 7-9 đến 7-11 và code minh họa 9.2/9.3 trên bản render.

**Kết quả schema** gồm 24 bảng nghiệp vụ và `flyway_schema_history`. [Data dictionary vật lý](database-physical-inventory.md) liệt kê 236 cột, 43 FK, 24 CHECK và 106 index, gồm khóa, điều kiện, nullable, mặc định, thứ tự cột và delete/update rules lấy từ MySQL 8.4.13. [ERD](erd-to-be.md) thể hiện các FK thật và đường N–N. [Hợp đồng dữ liệu](database-contract.md) ghi cách các module dùng chung schema.

## Danh sách bảng thực tế

| Phiên bản | Bảng |
|---|---|
| V1 · 11 | `apartment_bills`, `apartment_fee_units`, `apartment_residents`, `apartments`, `bills`, `manual_notification_residents`, `manual_notifications`, `notifications`, `resident_apartment_numbers`, `residents`, `users` |
| V2 · 9 bổ sung | `apartment_rooms`, `households`, `memberships`, `residence_events`, `fee_types`, `fee_campaigns`, `payments`, `vehicles`, `utility_charges` |
| V3 · 4 bổ sung | `invoices`, `parking_lots`, `parking_rentals`, `resident_requests` |
| Flyway · 1 | `flyway_schema_history` |

## Ma trận truy vết

PASS nghĩa là cấu trúc và bằng chứng DB đáp ứng phạm vi dòng đó. PARTIAL nghĩa là có cấu trúc nhưng còn giới hạn chuyển tiếp hoặc chưa đủ hành vi yêu cầu. MISSING nghĩa là phần được nêu chưa tồn tại. N/A là yêu cầu phi schema hoặc có mô hình tương đương đã chọn.

| PDF và checklist | V2 → V3 | Bằng chứng và giới hạn |
|---|---|---|
| Trang 7, 40, 63–65, 71–73. Tài khoản, profile, mật khẩu, quyền, User–Resident 1–1 | **PARTIAL → PARTIAL** | V2 chỉ có index tên và ID cư dân logic. V3 có UNIQUE và FK thật trên generated columns của tài khoản được ràng buộc. Test trùng tên, trùng cư dân, FK mồ côi, admin không có cư dân và giá trị mặc định. Validator tra cả tên legacy, code đăng ký lưu hash và không lấy role admin từ DTO. Dữ liệu cũ chưa xác minh, quyền cư dân và OTP/profile/password chưa được audit end-to-end. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L3), [UserService](../../Backend/src/main/java/com/example/demo/service/UserService.java#L38), [test](../../Backend/src/test/java/com/example/demo/SchemaFreezeTests.java#L82) |
| Trang 7, 40–43, 64–65. Căn hộ, phòng, hộ, chủ hộ, liên hệ và tra cứu | **PASS → PASS** ở cấu trúc | UNIQUE mã căn/phòng/hộ, FK từ phòng và hộ, membership giữ lịch sử theo kỳ, có thể ghi điện thoại hộ. Kiểm thử trùng hộ/chủ hộ mở. Kiểm kê số phòng, quy tắc overlap hữu hạn, quyền tra cứu và đúng một chủ hộ hiệu lực do Hoàng Anh triển khai. [SQL V2](../../Backend/src/main/resources/db/migration/V2__business_schema.sql#L6), [SQL V3](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L32), [test](../../Backend/src/test/java/com/example/demo/BusinessDatabaseTests.java#L93) |
| Trang 40 và 64. Năm sinh cư dân, liên hệ | **PARTIAL → PASS** ở cấu trúc | Trang 40 yêu cầu năm sinh, bảng 7.2 minh họa tuổi. V2 có ngày sinh, V3 lưu riêng năm hoặc ngày đầy đủ, đối chiếu khi có cả hai và cho phép hồ sơ chưa có email. Tuổi và dữ liệu cũ giữ nguyên. Test hai hồ sơ NULL email và từ chối năm/ngày xung đột. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L24), [Resident](../../Backend/src/main/java/com/example/demo/entity/Resident.java#L33), [test](../../Backend/src/test/java/com/example/demo/SchemaFreezeTests.java#L82) |
| Trang 7 và 40–43. Biến động, tạm trú/tạm vắng | **PASS → PASS** ở cấu trúc | FK membership xác định hộ và cư dân, CHECK ngày theo loại, V3 thêm sinh/tử, lý do và đích đến. Cần kiểm tra ngày hiệu lực theo hồ sơ thực tế khi ghi. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L36), [Enum](../../Backend/src/main/java/com/example/demo/enums/ResidenceEventType.java), [test](../../Backend/src/test/java/com/example/demo/BusinessDatabaseTests.java#L93) |
| Trang 40–43. Yêu cầu cập nhật, khiếu nại, đề xuất | **MISSING → PASS** ở cấu trúc | V3 có `resident_requests`, FK người gửi/người duyệt, ngữ cảnh hộ–căn, JSON và CHECK trạng thái. Test mapping JSON, FK ngữ cảnh, trạng thái thiếu reviewer. Repo có truy vấn theo người gửi. Quyền thực tế, chọn người duyệt và cập nhật hồ sơ trong cùng giao dịch đang chờ. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L229), [Repository](../../Backend/src/main/java/com/example/demo/repository/ResidentRequestRepository.java#L10), [test](../../Backend/src/test/java/com/example/demo/SchemaFreezeTests.java#L185) |
| Trang 6, 45–50, Bài 9.2. Tạo/sửa/xóa khoản thu, kiểm tra căn, mô tả, loại, tiền, hạn và thông báo | **PARTIAL → PARTIAL** | FK hộ → căn và đợt, CHECK tiền/hạn, source key và snapshot có sẵn cho bill nghiệp vụ. API cũ kiểm tra mã căn tồn tại, tiền dương và hạn hợp lệ. Smoke so số dòng bill và notification. Luồng cũ giữ giá trị mã và kiểu Double để tương thích dữ liệu hiện có. Module mới kiểm tra định dạng chỉ chữ/số, nguồn, kỳ và ghi thông báo gắn bill trong cùng transaction. [SQL V2](../../Backend/src/main/resources/db/migration/V2__business_schema.sql#L143), [DTO](../../Backend/src/main/java/com/example/demo/dto/BillDTO.java#L20), [BillService](../../Backend/src/main/java/com/example/demo/service/BillService.java#L180) |
| Trang 6. Phí dịch vụ/quản lý theo diện tích và cấu hình giá | **PASS → PASS** ở cấu trúc | Đơn giá theo đợt tháng, diện tích và giá snapshot trên bill, CHECK làm tròn VND, UNIQUE đợt bắt buộc. Bảng giá V1 vẫn dùng cho luồng cũ. Biên giá và bất biến nghiệp vụ sau phát hành cần Service. [SQL V2](../../Backend/src/main/resources/db/migration/V2__business_schema.sql#L110), [test](../../Backend/src/test/java/com/example/demo/BusinessDatabaseTests.java#L164) |
| Trang 6, 44–47 và 59–62. ContributionType, Contribution, N–N cư dân/quỹ | **PARTIAL → PASS** ở cấu trúc | `fee_types` và `fee_campaigns` dùng cho quỹ/đợt, thêm metadata và mục tiêu. `payments.payer_resident_id`, bill tự nguyện và đợt cho đủ đường truy người nộp, nhà/hộ, trạng thái, tiền/ngày/mã giao dịch. Hai người nộp cùng một đợt và một người nộp nhiều đợt được kiểm thử. Đóng góp không có nợ. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L47), [Payment](../../Backend/src/main/java/com/example/demo/entity/Payment.java#L26), [test](../../Backend/src/test/java/com/example/demo/SchemaFreezeTests.java#L163) |
| Trang 40, 59–62 và Bài 9.3. Invoice nhóm Bill, thu tiền và lịch sử | **MISSING Invoice, PARTIAL Payment → PASS** ở cấu trúc | `invoices` và FK `billing_invoice_id` tạo quan hệ 1–N cùng hộ/căn. Sổ Payment hiện có truy payer và collector. CHECK đúng một đích. UNIQUE generated chặn hai Payment PAID cho cùng invoice. Dữ liệu `bills.invoice_id` cũ và số tiền Double được giữ. Điều kiện invoice có bill, tổng khớp, loại khoản được nộp, người nộp thuộc hộ và chuyển trạng thái cùng transaction thuộc Hiếu. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L70), [Invoice](../../Backend/src/main/java/com/example/demo/entity/Invoice.java#L25), [test](../../Backend/src/test/java/com/example/demo/SchemaFreezeTests.java#L101) |
| Trang 40 và 60, Bài 9.2 trang 107. QR và callback | **PARTIAL → PARTIAL** | V2 có cột QR/transaction/reference ở Bill, source hiện chỉ dùng URL mẫu. V3 hỗ trợ tham chiếu invoice, kênh QR, UNIQUE provider + transaction và idempotency. Đã kiểm thử bản ghi thiếu bằng chứng provider và lặp tham chiếu. Tích hợp QR thật, xác minh callback/ký số và hoàn tiền **MISSING** ở Service. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L116), [BillService](../../Backend/src/main/java/com/example/demo/service/BillService.java#L197), [test](../../Backend/src/test/java/com/example/demo/SchemaFreezeTests.java#L101) |
| Trang 40, 45 và 76–77. Thống kê thực thu theo kỳ/hộ/đợt | **PARTIAL → PARTIAL** | Schema đủ truy vấn một sổ Payment và quan hệ khoản thu, kỳ, hộ, người nộp. Đã so tổng fixture. API thống kê, phân bổ hóa đơn đã tất toán theo bill, phân biệt đã nộp/đã đủ và xử lý phần hoàn tiền đang chờ. [PaymentRepository](../../Backend/src/main/java/com/example/demo/repository/PaymentRepository.java), [hợp đồng thống kê](database-contract.md#invoice-thanh-toán-đóng-góp) |
| Trang 8, 40–43 và 62. Phương tiện, vị trí đỗ, lịch sử thuê | **PARTIAL → PASS** ở cấu trúc | Vehicle V2, V3 thêm ParkingLot/Rental. FK ghép cùng hộ/loại, UNIQUE theo chỗ/xe đang mở, CHECK khoảng ngày. Đã test trùng chỗ, trùng xe, sai loại, sai hộ và lưu lịch sử. Overlap hữu hạn, chốt xe đầu kỳ và tính phí tháng ở module Leader. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L180), [ParkingRental](../../Backend/src/main/java/com/example/demo/entity/ParkingRental.java#L24), [test](../../Backend/src/test/java/com/example/demo/SchemaFreezeTests.java#L185) |
| Trang 8. Điện/nước/internet theo thông báo | **PASS → PASS** ở cấu trúc | UtilityCharge có số tiền, kỳ, nhà cung cấp/tham chiếu tùy chọn, UNIQUE hộ/loại/kỳ và FK bill cùng hộ. Trạng thái thu suy ra từ bill và sổ Payment. Đối chiếu loại/kỳ/tiền và điều chỉnh chứng từ do Service. [SQL V2](../../Backend/src/main/resources/db/migration/V2__business_schema.sql#L243), [test](../../Backend/src/test/java/com/example/demo/BusinessDatabaseTests.java#L164) |
| Trang 6, 40 và 59–62. Thông báo tháng, gửi và đọc theo cư dân | **PARTIAL → PASS** ở cấu trúc | Thông báo dùng các bảng cũ, thêm FK campaign, tiêu đề và trạng thái gửi có CHECK. Giữ đọc theo cư dân và bảng người nhận broadcast. Seed chỉ ghi thông báo chờ. Kiểm tra consistency bill/campaign và gửi thật do Hiếu. [SQL](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql#L165), [Notification](../../Backend/src/main/java/com/example/demo/entity/Notification.java#L11), [test](../../Backend/src/test/java/com/example/demo/BusinessDatabaseTests.java#L241) |
| Trang 61 và checklist. Allocation nhiều lần, bảng đóng góp riêng, bảng thống kê/OTP mới | **N/A** | MVP chọn thanh toán trọn gói từng invoice. Payment trực tiếp hỗ trợ nhiều lượt đóng góp. Báo cáo truy từ dữ liệu hiện có. OTP hiện dùng luồng cũ, công việc này chỉ thay hạ tầng schema theo phạm vi yêu cầu. |
| Trang 67 và 71–80. Figma, phối màu, màn hình và điều hướng | **N/A** | Phần trình bày UI nằm ngoài phạm vi audit schema. Dữ liệu tổng hợp, lịch sử thu và quyền được đối chiếu ở các dòng nghiệp vụ liên quan. |

## Cách rerun và bằng chứng

Thiết lập MySQL 8.4 sandbox theo [README](../../README.md#đồng-bộ-nhánh-và-database-thử-nghiệm). Đặt JDBC URL và credentials riêng. Các ca dưới dùng JDK 17, Flyway 10.20.1, MySQL 8.4.13. Container thử nghiệm dùng `tmpfs`, cổng host ngẫu nhiên bind loopback.

```powershell
# Từ Backend. DB_URL, FLYWAY_URL đều trỏ tới schema thử phù hợp với từng ca.
.\mvnw.cmd -B package
.\mvnw.cmd -B flyway:migrate '-Dflyway.target=1' '-Dflyway.locations=filesystem:src/main/resources/db/migration'
.\mvnw.cmd -B flyway:migrate '-Dflyway.target=2' '-Dflyway.locations=filesystem:src/main/resources/db/migration'
.\mvnw.cmd -B flyway:baseline '-Dflyway.baselineVersion=1' '-Dflyway.baselineDescription=Verified BlueMoon schema'
& (Join-Path $env:JAVA_HOME 'bin/java.exe') -jar target/demo-0.0.1-SNAPSHOT.jar --server.address=127.0.0.1 --server.port=0
```

Chạy `package` trên schema trống với seed tắt cho ca fresh. Hai lệnh `target` chạy trên **hai schema** V1 và V2. Nạp [fixture V1](../../Backend/src/test/resources/db/legacy-v1-fixture.sql). Trên V2 thử thêm fixture căn 80 m² từ seed V2 và giữ Payment trực tiếp. Dùng projection theo thứ tự cột gốc của mỗi bảng để lưu snapshot trước/sau. Với schema V1 chưa có history, so DDL và collation với V1 đã migrate rồi mới chạy baseline. Lệnh thực tế dùng thêm `-o` và trỏ cache Maven tại máy.

```sql
SELECT version, type, checksum, success FROM flyway_schema_history ORDER BY installed_rank;
SELECT table_name, column_type, column_name, is_nullable, column_default, extra,
       generation_expression, character_set_name, collation_name
FROM information_schema.columns WHERE table_schema = DATABASE() ORDER BY table_name, ordinal_position;
SELECT * FROM information_schema.referential_constraints WHERE constraint_schema = DATABASE();
SELECT * FROM information_schema.key_column_usage WHERE constraint_schema = DATABASE();
SELECT * FROM information_schema.statistics WHERE table_schema = DATABASE();
SELECT tc.table_name, tc.constraint_name, tc.enforced, cc.check_clause
FROM information_schema.table_constraints tc JOIN information_schema.check_constraints cc
  ON cc.constraint_schema = tc.constraint_schema AND cc.constraint_name = tc.constraint_name
WHERE tc.constraint_schema = DATABASE() AND tc.constraint_type = 'CHECK';
-- Kiểm tra tổng hóa đơn trên fixture, một Payment đã tất toán cho invoice
SELECT i.invoice_number, i.total_amount, SUM(b.amount_due) AS billed,
       (SELECT SUM(p.amount) FROM payments p WHERE p.invoice_id=i.id AND p.status='PAID') AS received
FROM invoices i JOIN bills b ON b.billing_invoice_id=i.id
GROUP BY i.id, i.invoice_number, i.total_amount;
SELECT c.campaign_code, COUNT(DISTINCT p.payer_resident_id) AS contributors, SUM(p.amount) AS received
FROM payments p JOIN bills b ON p.bill_id=b.id JOIN fee_campaigns c ON c.id=b.campaign_id
WHERE p.status='PAID' AND b.obligation='VOLUNTARY'
GROUP BY c.campaign_code;
```

| Ca đã chạy | Kết quả |
|---|---|
| Fresh V1 → V2 → V3 | **PASS**. Hibernate validate thành công, Maven 10/10 test. Flyway `33931021`, `2054242632`, `-459997647` đều `SQL/success=1`. |
| Upgrade V1 đã có history | **PASS**. Hibernate validate, 11 bảng khớp từng dòng/cột V1 sau V2 và V3. |
| Upgrade V2 đã có history | **PASS**. Hibernate validate, 20 bảng khớp từng dòng/cột V2 sau V3. Ba Payment demo V2, các hóa đơn legacy và các username trùng/mồ côi giữ nguyên. Chạy lại `package` trên bản nâng cấp, 10/10 test qua. |
| Upgrade V1 chưa có history | **PASS**. DDL và collation khớp bản đối chứng V1. Test baseline rồi upgrade thành công. 11 bảng khớp dữ liệu gốc. History V1 là BASELINE và checksum NULL. |
| Negative SQL/JPA | **PASS**. 10 test gồm 4 test V3 cho identity/birth year, invoice/QR, contribution và parking/request. Kiểm tra đích/payer/ngày thu bắt buộc, trùng invoice đã tất toán, QR trùng provider/key và trùng chỗ đỗ đang mở. |
| Seed | **PASS**. Tạo mẫu rồi khởi động lại hai lần, so toàn bộ dump dòng bằng `mysqldump --no-create-info --skip-comments --skip-extended-insert`. Hai lần restart giữ nguyên. Invoice 960.000 đ khớp hai bill, 2 người nộp quỹ với tổng 50.000 đ, hồ sơ năm sinh không email, 2 dòng thuê và 2 yêu cầu. |
| Đồng thời ở DB và seed | **PASS**. Hai transaction SQL thử ghi PAID cùng invoice với biên lai/khóa khác nhau. Transaction thứ hai chờ và nhận lỗi 1062. Còn đúng một Payment. Hai Backend đồng thời bật seed trên bản V2 đã nâng cấp, một thêm và một bỏ qua fixture. Ba Payment lịch sử V2 vẫn còn. |
| Regression HTTP và Bài 9.2 | **PASS** cho API cũ. JWT, từ chối admin thiếu token, bốn API đọc. Sáu case HTTP 400 gồm mã trống, mã không tồn tại, tiền thiếu, tiền âm, hạn thiếu và hạn sai định dạng. Bill hợp lệ và thông báo được ghi. Hạn sai định dạng từng trả HTTP 500, đã sửa thành 400. [Handler](../../Backend/src/main/java/com/example/demo/exception/GlobalExceptionHandler.java#L12) |
| Bài 9.3 qua API | **PARTIAL**. API legacy đánh dấu PAID và từ chối xác nhận lặp. Đã kiểm tra SQL xác nhận API cũ không tạo Payment. Các ca người nộp, ngày thu và chống trùng V3 đã chạy ở lớp SQL/JPA. Chưa có API thu tiền V3 hoặc tích hợp QR thật để chạy end-to-end. [BillService](../../Backend/src/main/java/com/example/demo/service/BillService.java#L458) |

Flyway 10.20.1 phát cảnh báo tương thích MySQL 8.4. V1/V2 được giữ nguyên checksum và tiền legacy được đọc theo giá trị gốc. Tác vụ không áp V3 trên database chính.

## Quy tắc giao cho module

| Chủ | Điều kiện còn chờ và ca cần chạy |
|---|---|
| Khôi | Đối soát username và FK legacy trước khi bật ràng buộc theo bản ghi. Thử đăng ký cùng tên đồng thời qua API, OTP/profile/password và quyền cư dân không đọc chéo hộ. |
| Hoàng Anh | Tạo hai khoảng hữu hạn chồng lấn đồng thời, đổi chủ hộ trong cùng transaction, bài năm sinh theo năm hiện tại, duyệt request chỉ sửa đúng hồ sơ và từ chối người ngoài hộ. |
| Hiếu | 9.2 tạo khoản thu theo mã/kỳ/nguồn và thông báo cùng transaction. 9.3 thiếu khoản/người/ngày, thu thành công và lặp với khóa mới hoặc cũ. Thử invoice rỗng/lệch tổng, callback hợp lệ/lặp/sai chữ ký, hoàn tiền, cập nhật invoice/bill nguyên tử. Chốt số thu kế toán cho bill legacy PAID không có Payment. |
| Leader | Chốt phí ô tô theo giả định 1.200.000 đ, trách nhiệm cuối kỳ khi đổi hộ, khoảng thuê hữu hạn chồng lấn, snapshot đầu kỳ và xử lý nhiều/điều chỉnh chứng từ cùng kỳ. |

Mốc kỹ thuật V3 sẵn sàng để bốn module dùng chung. Leader còn backup, áp dụng và kiểm tra history trên database chính, rồi đồng bộ các máy theo README trước khi xác nhận freeze triển khai.

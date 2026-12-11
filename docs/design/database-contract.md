# Hợp đồng dữ liệu BlueMoon

[V1](../../Backend/src/main/resources/db/migration/V1__baseline_schema.sql) và [V2](../../Backend/src/main/resources/db/migration/V2__business_schema.sql) là các migration cơ sở. [V3](../../Backend/src/main/resources/db/migration/V3__schema_freeze.sql) là phiên bản bàn giao cho bốn module. [Data dictionary vật lý](database-physical-inventory.md) ghi đầy đủ cột, kiểu, mặc định, khóa, CHECK và index. [ERD](erd-to-be.md) và [ma trận kiểm thử](database-final-audit.md) dùng cùng schema.

## Quy ước và chủ sở hữu

ID dùng `BIGINT`/Java `Long` trừ mã danh mục dùng chuỗi. `DATE` ↔ `LocalDate`, `DATETIME(6)` ↔ `LocalDateTime` theo giờ nghiệp vụ Việt Nam. Kỳ tại ranh giới module dùng `YearMonth` hoặc `YYYY-MM`. MySQL lưu ngày đầu tháng. Tiền mới dùng `DECIMAL(15,0)`/Java `BigDecimal` với VND nguyên trong phạm vi 999.999.999.999.999. Diện tích snapshot dùng `DECIMAL(10,2)`. Làm tròn một lần tại lúc phát hành bằng `HALF_UP`. Kiểm tra scale trước khi ghi vì MySQL có thể làm tròn giá trị được gán vào cột scale 0. Entity dùng ID khóa ngoại kiểu scalar. Các cột generated thuộc DB.

| Chủ | Bảng và trách nhiệm |
|---|---|
| Khôi | `users`, quy trình tài khoản và xác minh dữ liệu liên kết legacy. |
| Hoàng Anh | `apartments`, `apartment_rooms`, `residents`, `households`, `memberships`, `residence_events`, `resident_requests`, `apartment_residents`, `resident_apartment_numbers`. |
| Hiếu | `fee_types`, `fee_campaigns`, `apartment_fee_units`, `bills`, `apartment_bills`, `invoices`, `payments`, `notifications`, `manual_notifications`, `manual_notification_residents`. Sở hữu `BillService` và quy trình phát hành, thu tiền, thống kê. |
| Leader | `vehicles`, `parking_lots`, `parking_rentals`, `utility_charges` và phân phối version migration. |

## Tài khoản, cư trú, yêu cầu

- MySQL đặt `identity_enforced=1` mặc định khi tạo user mới. Hai cột generated từ `name` và `resident_id` tạo tên duy nhất, FK thật tới cư dân và tối đa một tài khoản đã kiểm tra mỗi cư dân. Admin có thể không gắn cư dân. `UserService.addUser` lưu hash và tạo hồ sơ trong cùng transaction. Validator `UniqueNameValidator` tra cả username legacy. Các tài khoản cũ giữ `identity_enforced=0`, ngày tạo mới `NULL` và `resident_id` logic. Khôi cần kiểm kê tên trùng, liên kết nhiều tài khoản và ID mồ côi trước khi bật ràng buộc cho từng dòng. Tài khoản chưa rà soát vẫn chịu quy tắc ứng dụng cũ.
- `residents.birth_year` lưu năm biết chính xác. `birth_date` dùng khi biết ngày đầy đủ. Đọc năm bằng `COALESCE(birth_year, YEAR(birth_date))`. MySQL kiểm tra hai giá trị nếu cùng có. Nghiệp vụ kiểm tra năm không vượt năm hiện tại. Giữ `age` legacy theo giá trị gốc. `residents.email` nullable cho hồ sơ cư dân và vẫn UNIQUE khi có giá trị. Đăng ký tài khoản có kiểm tra email riêng.
- Dùng khoảng nửa mở `[start,end)` cho hộ, thành viên, xe và hợp đồng đỗ. Generated UNIQUE chặn nhiều hộ mở trên một căn, nhiều nơi cư trú chính mở của một người và nhiều chủ hộ mở trong một hộ. Trong giao dịch, khóa căn hộ, hộ và cư dân theo thứ tự ID ổn định. Kiểm tra overlap cho mọi khoảng, membership nằm trong khoảng hộ, chỉ một chủ hộ hiệu lực và tạo giai đoạn kế tiếp khi đổi chủ. Chủ hộ là membership với `is_head=1`. Giữ thông tin liên hệ hộ qua `contact_phone` hoặc chủ hộ. Kiểm kê phòng trước khi đồng bộ `room_number` legacy với chi tiết.
- Sự kiện tham chiếu membership để truy ra hộ/cư dân. Ngày tạm trú/vắng bắt buộc có đầu cuối. Dữ liệu hỗ trợ thêm sinh, tử và ghi chú lý do/đích đến. Hiệu lực thực tế của sự kiện theo hồ sơ phải được module kiểm tra.
- `resident_requests` lưu người gửi, nội dung, ngữ cảnh, payload JSON cập nhật, trạng thái và người/thời điểm duyệt. FK kiểm tra hộ/căn khi có cả hai. Module chỉ cấp quyền cho người gửi hoặc người duyệt có thẩm quyền, kiểm tra người gửi thuộc ngữ cảnh và whitelist trường JSON. Transaction duyệt cập nhật trạng thái và hồ sơ đồng thời. Dùng `request_key` ổn định khi retry.

## Hợp đồng tạo khoản thu

Hiếu sở hữu API nội bộ phát hành bill. Xe và tiện ích cùng dùng hợp đồng này. Việc đọc lại nguồn, khóa hộ/đợt, đối chiếu khóa trùng, tạo bill, gắn nguồn và ghi thông báo trong ứng dụng thuộc cùng giao dịch.

| Trường | Cách dùng |
|---|---|
| `householdId`, `apartmentId`, `apartmentNumber` | Hộ chịu trách nhiệm, căn hộ suy ra qua FK của hộ và mã căn hộ lưu vào bill legacy/snapshot. Kiểm tra căn, mã và hộ khớp tại thời điểm lập. Mã căn mới theo 9.2 chỉ gồm chữ và số. Mã legacy giữ giá trị gốc. |
| `area`, `quantity` | Diện tích snapshot hai chữ số thập phân hoặc số xe. Kiểm tra nguồn diện tích dương/hữu hạn trước khi chuyển từ Double legacy. |
| `period`, `feeType`, `campaignId` | Kỳ, mã `fee_types.code` và ID đợt. `fee_campaigns.unit_price` là cấu hình giá theo kỳ. `apartment_fee_units` phục vụ luồng cũ. Các bill đã phát hành giữ snapshot. |
| `billId`, `amount`, `sourceKey` | ID bill trả về, số phải thu nguyên trong `amount_due`, khóa nguồn ổn định và có namespace. `amount` Double trên bill nghiệp vụ là bản tương thích từ số tiền mới. Đóng góp để `amount_due=NULL` và bản tương thích là 0. Retry cùng dữ liệu trả lại bill, dữ liệu khác cùng khóa báo xung đột. |

Phí dịch vụ 2.500–16.500 đ/m²/tháng là khoảng tham khảo. Phí quản lý từ 7.000 đ/m²/tháng, xe máy 70.000 đ/xe/tháng. Giá ô tô được hiểu là 1.200.000 đ/xe/tháng do đề lặp đơn vị. Đơn giá phát hành lấy từ campaign. Phí chốt theo hộ và đăng ký phương tiện tại ngày đầu kỳ, không chia phí theo ngày. [Quy tắc VEH-03](../project/14-veh-03-parking-fees.md)

UC004 giữ hai mã tương thích `UC004_FIXED_COST` và `UC004_SERVICE_COST`. Admin cũng có thể dùng danh mục bắt buộc `PROVIDER_AMOUNT` phù hợp từ API, trừ điện, nước và Internet thuộc luồng chứng từ nhà cung cấp. Khoản riêng lưu số tiền, mô tả và hạn nộp riêng. `quantity`, `area_m2` và `unit_price_snapshot` để NULL. V4 cho phép nhiều khoản riêng cùng đợt và hộ qua `ad_hoc`. Mỗi khoản bắt buộc dùng khóa nguồn `UC004:<UUID>` duy nhất. Gửi lại cùng khóa và cùng dữ liệu trả snapshot đã có. Thay đổi nội dung dưới cùng khóa báo xung đột. Định kỳ tiếp tục chịu UNIQUE của đợt và hộ cùng UNIQUE hiện có của loại và kỳ.

Danh mục nền tảng gồm dịch vụ và quản lý theo diện tích, ba quỹ tự nguyện vì người nghèo, biển đảo, từ thiện, phí xe máy và ô tô theo số xe, cùng điện, nước và Internet theo số tiền nhà cung cấp. Đơn giá mới chịu kiểm tra theo đề bài. V4 giữ đơn giá các đợt đã có. Admin có thể thêm mã theo diện tích, nhập số tiền hoặc đóng góp tự nguyện, và ngừng sử dụng mã cũ theo quy tắc trạng thái. Phương thức đếm xe dùng hai mã có ánh xạ đến loại phương tiện đã hỗ trợ.

Thông báo gắn bill, campaign hoặc cả hai nếu nhất quán. Một dòng có một cư dân, với thời điểm đọc riêng. Manual broadcast tiếp tục dùng bảng người nhận. `delivery_status` và `sent_at` mô tả trạng thái gửi do module ghi sau khi xác minh. Seed để thông báo ở `PENDING`, SMTP vẫn là cấu hình riêng.

## Invoice, thanh toán, đóng góp

- V3 chọn một invoice nhóm nhiều bill bắt buộc của cùng hộ/căn, thanh toán trọn gói. `bills.billing_invoice_id` là FK thật. `bills.invoice_id` là ID logic V1 chưa xác minh và tách khỏi luồng V3. Một invoice khi phát hành phải có ít nhất một bill và tổng `amount_due` khớp `total_amount`. Đợt, mã căn và đối tượng nộp được kiểm tra khi khóa invoice. Giữ thao tác phát hành, xác nhận tiền và cập nhật các trạng thái invoice/bill trong giao dịch của Hiếu.
- V4 dùng `bills.billing_invoice_id` làm liên kết hóa đơn hiện hành. Khi hủy hóa đơn, chi tiết được lưu tại `cancelled_invoice_lines` với khóa invoice/bill và FK theo hộ. Các khoản còn đủ điều kiện được gỡ liên kết trong cùng transaction để có thể lập hóa đơn mới. Hóa đơn cũ giữ nguyên mã, số tiền và chi tiết. Hủy khoản thu yêu cầu quyền Admin, lý do, người hủy và thời điểm. Chỉ hủy khoản đang chờ thu, đã bỏ liên kết hóa đơn và chưa có giao dịch liên quan. Khoản hủy giữ nguyên dữ liệu, bị loại khỏi công nợ và tập lập hóa đơn. Thông báo hủy dùng khóa nghiệp vụ theo đối tượng và cư dân, được ghi cùng transaction.
- Hiếu ghi sổ vào duy nhất `payments`. `ledger_version=3` yêu cầu payer, kênh và khóa idempotency. Một dòng có đúng một đích. Khoản thu bắt buộc mới đi qua invoice. Đóng góp đi trực tiếp tới bill tự nguyện. MySQL chặn gắn bill đã có payment trực tiếp vào invoice và chặn hai giao dịch `PAID` trên cùng invoice. Thu tiền mặt, QR và chuyển khoản giữ phương thức legacy và kênh chi tiết. Cần kiểm tra tổng tiền, quyền và bằng chứng provider trong Service trước khi đánh dấu PAID. Nhận callback lặp dùng provider transaction và khóa idempotency. Giao dịch đã thu cần lưu lịch sử, với `REFUNDED` biểu diễn hoàn toàn bộ trong MVP.
- `fee_types` có một mã cho mỗi quỹ tự nguyện, tên và metadata. `fee_campaigns` biểu diễn nhiều đợt cho cùng quỹ và mục tiêu không bắt buộc. N–N cư dân/đợt đi qua `payments.payer_resident_id → bills → fee_campaigns`. Một cư dân có thể đóng nhiều lần tự nguyện với mã nghiệp vụ khác nhau. Một lần nộp lặp cùng khóa bị từ chối. Thành viên cần thuộc hộ tại thời điểm quy thuộc theo Service. Khoản không đóng không thành nợ.
- Tổng toàn hệ thống đếm mỗi payment `PAID` đúng một lần. Báo cáo theo campaign dùng hai nhánh. Với thu trực tiếp, cộng `payments.amount` theo bill. Với invoice đã tất toán đủ, phân bổ theo `bills.amount_due` cho từng bill thuộc invoice. Lọc ngày thu theo `payments.paid_at` và kỳ nghĩa vụ theo campaign. `COUNT(DISTINCT household_id)` cho số hộ đã nộp và kiểm tra phần dư của khoản bắt buộc để đếm hộ hoàn thành. Không dùng tổng bill `PAID` cộng thêm vào tổng payment.
- `POST /api/admin/payments` nhận `paidOn` dạng `YYYY-MM-DD` theo giờ Việt Nam. Khi chỉ biết ngày, `paid_at` lưu mốc đầu ngày. `recorded_at` lưu giờ hệ thống tiếp nhận và các client cũ bỏ qua `paidOn` vẫn ghi thời điểm hiện tại. Replay cùng khóa và cùng ngày trả lại giao dịch đã ghi. Cùng khóa với một ngày khác báo xung đột. Bộ lọc ngày/tháng thực thu sử dụng `paid_at`.
- `ledger_version=2` giữ dòng trực tiếp cũ, gồm giá trị payer chưa biết. Bill legacy đánh dấu PAID mà không có Payment nằm ngoài số thực thu có chứng từ. Không suy diễn người nộp, ngày thu hoặc ghép invoice từ ID cũ. Nếu Leader chấp thuận trả từng phần qua invoice sau này, thiết kế phân bổ trong migration kế tiếp trước khi đổi thống kê.

## Xe, đỗ xe và tiện ích

- Vehicle dùng biển số viết hoa, bỏ dấu phân cách. MySQL kiểm tra định dạng chuẩn và chặn trùng biển số mở. Người đăng ký có thể là membership cùng hộ. Module kiểm tra hiệu lực của thành viên khi đăng ký và khóa dải chỉ mục biển số khi kiểm tra overlap để xử lý cả khoảng đóng.
- ParkingLot có mã và loại chỗ. Trạng thái chỗ mô tả khả năng sử dụng. Xe đang đỗ lấy từ ParkingRental còn hiệu lực. FK ghép bảo đảm loại xe/loại chỗ và hộ của xe khớp. UNIQUE generated khóa hợp đồng mở theo chỗ và theo xe. Service khóa lot và vehicle theo thứ tự nhất quán, kiểm tra cả khoảng hữu hạn, tình trạng lot và hiệu lực của đăng ký. Lịch sử thuê suy ra căn hộ qua hộ.
- UtilityCharge giữ số tiền theo thông báo nhà cung cấp, một hàng cho mỗi hộ/loại/kỳ. Gắn bill cùng hộ, mỗi bill tối đa một chứng từ. Case điều chỉnh hoặc nhiều thông báo trong tháng cần Leader và Hiếu quyết định trước khi triển khai. Module đối chiếu loại, kỳ, tiền và nguồn trong giao dịch phát hành. Không cần công tơ để áp phí thu hộ.

## Quy trình migration và đóng băng

V3 để `identity_enforced=0` và ngày tạo mới NULL cho user cũ. Giữ các tham chiếu legacy, số tiền Double, notification, Payment V2 và cột chuyển tiếp nullable. FK vật lý dùng quy tắc xóa/cập nhật trong [inventory](database-physical-inventory.md), giữ lịch sử bằng đóng khoảng hoặc trạng thái nghiệp vụ.

Sau khi review, Leader backup DB chính và xác minh Flyway history theo [README](../../README.md#đồng-bộ-schema-với-flyway). Chỉ baseline V1 sau khi đối chiếu DDL nếu DB chưa có history. Áp migration chờ bằng startup, kiểm tra V1/V2/V3 và đồng bộ các máy. Giữ checksum migration đã chia sẻ. Thay đổi bảng/Entity dùng chung về sau cần migration kế tiếp, review của Leader và test. Quyết định nghiệp vụ đang chờ thuộc [ma trận audit](database-final-audit.md).

# BlueMoon — Database Final Audit / Schema Freeze

Nguồn: Tai lieu bai tap (2).pdf, trang in 6–8, 40–50, 59–67, 71–80, Bài 9.2–9.3. Đây là hợp đồng thiết kế đề xuất và checklist nghiệm thu, KHÔNG phải inventory schema V2 đã xác minh. DATABASE-02 báo 20 bảng nghiệp vụ, 6/6 test; chưa có DDL mới nhất để kiểm chứng. Tên bảng dưới đây là tên logic; map vào bảng hiện có, không tạo trùng. Chương 6–7 là đặc tả/hướng dẫn mở rộng so với giới thiệu; ưu tiên giữ đủ cấu trúc hỗ trợ, không bắt buộc triển khai UI nâng cao ngay nếu giảng viên không yêu cầu.

## 1. Data dictionary mục tiêu
Quy ước: PK BIGINT auto increment; FK BIGINT cùng kiểu khóa đích; UQ unique; ? nullable, còn lại NOT NULL đối với dữ liệu mới; tiền DECIMAL(18,0) VND, đơn giá DECIMAL(18,2), diện tích DECIMAL(10,2), DATE cho ngày, DATETIME cho thời điểm, kỳ tháng DATE ngày đầu tháng hoặc CHAR(7) YYYY-MM theo hợp đồng hiện có. Enum lưu chuỗi, giữ mapping legacy. Các trường chuyển tiếp legacy nullable phải ghi rõ. Tên/kiểu là đề xuất, không ép đổi nếu tương đương an toàn.

| Entity / bảng logic | Khóa và thuộc tính cần hỗ trợ | Ràng buộc chính |
|---|---|---|
| User / users | id PK; name VARCHAR(255) UQ (login email nếu hiện dùng email); password VARCHAR(255) hash; role VARCHAR(32); activation BOOLEAN; resident_id FK? UQ; created_at DATETIME; display_name?, phone? nếu profile admin cần | Admin có thể không là cư dân; đăng ký không tự cấp quyền admin; không lưu password rõ |
| Apartment | id PK; apartment_number VARCHAR(255) UQ; room_number theo kiểu legacy; floor INT; area DECIMAL; type, status; | diện tích dương; mã căn hộ chữ/số theo bài 9.2; chủ hộ và liên hệ lấy qua household/membership; không xóa khi có lịch sử |
| Resident | id PK; full_name VARCHAR(255); birth_date DATE? hoặc birth_year SMALLINT?; age legacy; gender; phone VARCHAR(32)?; email VARCHAR(255)?; status; role legacy nếu còn dùng | năm sinh ổn định thay cho tuổi thay đổi; không bắt trẻ em phải có email mới nếu có thể tương thích, không tự sinh email giả cho dữ liệu thật |
| Household | id PK; code VARCHAR(50) UQ; apartment_id FK; start_date DATE; end_date DATE?; status; contact_phone? | tối đa một hộ hoạt động/căn hộ là giả định; giữ lịch sử khi chuyển căn bằng kết thúc record cư trú hoặc mapping lịch sử rõ ràng |
| Membership | id PK; household_id FK; resident_id FK; relationship VARCHAR(32); is_head BOOLEAN; start_date DATE; end_date DATE?; | UQ(household_id,resident_id,start_date); một chủ hộ hoạt động, chủ hộ phải thuộc hộ; không chồng lấn nơi cư trú chính |
| ResidenceEvent | id PK; resident_id FK; household_id FK; event_type; start_date DATE; end_date DATE?; reason TEXT?; destination VARCHAR(255)?; recorded_by FK users?; created_at | MOVE_IN, MOVE_OUT, TEMP_RESIDENCE, TEMP_ABSENCE, BIRTH, DEATH, OTHER (đề xuất); ngày hợp lệ; không xóa lịch sử |
| FeeType / ContributionType | id PK hoặc code PK/enum + metadata tương đương; code UQ; name; description?; mandatory BOOLEAN; calculation_method; active; created_at; created_by FK? | phân biệt SERVICE, MANAGEMENT, CONTRIBUTION, PARKING, ELECTRICITY, WATER, INTERNET; nhiều loại quỹ có tên riêng; không chỉ một enum CONTRIBUTION nếu không thể phân loại quỹ |
| FeeRate / ApartmentFeeUnit | id PK; fee_type_id/code; rate DECIMAL; unit; effective_from DATE; effective_to DATE?; vehicle_type?; hoặc cấu trúc legacy tương đương | không âm; không chồng lấn phạm vi đơn giá; lưu snapshot khi lập Bill; không tạo bảng trùng |
| FeeCampaign / Contribution | id PK; fee_type_id/code; title; description?; start_date; end_date?; period?; due_date?; target_amount?; mandatory; status; created_by FK; created_at; notified_at? | đợt thu có mã/khóa nghiệp vụ; đóng góp tự nguyện có target tùy chọn, không thành nợ |
| Bill | id PK; apartment_id FK (hoặc mã căn hộ FK UQ hợp lệ); household_id FK (nullable legacy); campaign_id FK? legacy; invoice_id FK? nếu mô hình sách; description; fee_type; period?; amount DECIMAL; due_date; status; created_at; updated_at?; quantity/area_snapshot?; unit_price_snapshot?; source_key? UQ; QR/transaction/reference/error legacy | mỗi khoản thu thuộc căn hộ/hộ tại thời điểm lập; khóa chống sinh trùng theo loại/kỳ/đợt/nguồn; không ghi đè lịch sử khi đổi giá |
| Invoice | id PK; invoice_number UQ; apartment_id FK; household_id FK?; payer_resident_id FK?; resident_name_snapshot?; total_amount DECIMAL; description?; created_at; due_date?; last_check_time?; payment_reference_code? UQ; qr_code_url?; status | 1 invoice có nhiều bill (mô hình sách) hoặc allocation tương đương nếu chia nhiều lần; tổng tiền phải khớp; không coi hóa đơn là giao dịch thành công |
| Payment | id PK; invoice_id FK hoặc bill_id FK theo mô hình đã chọn; payer_resident_id FK?; collected_by FK users?; amount DECIMAL; paid_at DATETIME?; method CASH/QR; status; transaction_id?; provider_reference?; idempotency_key UQ; note? | tiền dương; chỉ SUCCESS tính thực thu; callback QR lặp không ghi nhận hai lần; không xóa giao dịch đã thu |
| PaymentAllocation (nếu cần) | payment_id FK; bill_id FK; amount DECIMAL; PK(payment_id,bill_id) hoặc id PK + UQ cặp | bắt buộc nếu một giao dịch phân bổ nhiều bill và bill trả nhiều lần; nếu MVP chỉ thanh toán trọn gói một invoice, có thể bỏ bảng và dùng invoice_id trên bill; chỉ chọn một đường tính thực thu |
| ContributionParticipation | id PK; campaign_id FK; resident_id FK; household_id FK; apartment_id FK hoặc snapshot; amount DECIMAL; note?; payment_status; paid_at?; transaction_id?; invoice_id FK?; payment_id FK? | N–N cư dân/đợt; có thể dùng Bill+Payment tương đương nếu truy xuất đủ người nộp, hộ, quỹ, số tiền, trạng thái; không tính hai lần; cho phép nhiều lượt đóng góp nếu mô hình hỗ trợ |
| Notification | id PK; resident_id FK; bill_id FK?; campaign_id FK?; message TEXT; title?; read BOOLEAN; created_at; read_at?; sent_at?; delivery_status? | một thông báo có người nhận xác định; broadcast qua ManualNotification + bảng recipient hoặc materialize từng người; trạng thái đọc riêng từng người |
| Vehicle | id PK; household_id FK; resident_id FK?; plate_number VARCHAR(32); vehicle_type MOTORBIKE/CAR; start_date; end_date?; status | biển số chuẩn hóa không trùng đang hoạt động; giữ lịch sử đăng ký |
| ParkingLot | id PK; lot_code VARCHAR(50) UQ; type; status; location VARCHAR(100)?; plate legacy? | vị trí duy nhất; biển số hiện tại lấy từ rental/vehicle, không hai nguồn độc lập |
| ParkingRental | id PK; parking_lot_id FK; apartment_id FK hoặc household_id FK suy ra căn hộ lịch sử; vehicle_id FK; start_date; end_date?; status | không trùng khoảng thuê cùng vị trí hoặc xe; loại xe hợp lệ; giữ lịch sử |
| UtilityCharge | id PK; household_id FK; apartment_id FK hoặc thông qua household; period; utility_type ELECTRICITY/WATER/INTERNET; provider_name; provider_reference?; amount DECIMAL; received_at?; bill_id FK? UQ; status | UQ(household_id,period,utility_type) nếu một thông báo mỗi loại/tháng; nếu nhiều thông báo dùng source key; số tiền theo nhà cung cấp, không bắt buộc công tơ |
| ResidentRequest | id PK; resident_id FK; household_id FK?; apartment_id FK?; request_type UPDATE_INFO/COMPLAINT/SUGGESTION; subject; content TEXT; proposed_change JSON?; status; created_at; reviewed_by FK users?; reviewed_at?; response TEXT? | PENDING/APPROVED/REJECTED/RESOLVED theo loại; người gửi chỉ xem yêu cầu của mình; duyệt không tự sửa dữ liệu ngoài transaction nghiệp vụ |

Bảng hỗ trợ legacy: apartment_bills, apartment_residents, resident_apartment_numbers, manual_notifications và bảng join của nó nếu tồn tại; liệt kê tất cả từ DDL thực. Không xóa hoặc coi các cột ID logic là FK thật. flyway_schema_history là hạ tầng, không phải entity nghiệp vụ. Bảng OTP/reset chỉ nếu luồng hiện hữu cần lưu, dùng token hash, expiry, used_at; không bắt buộc tạo mới. Không cần bảng statistics riêng.

## 2. ERD logic và cardinality
```mermaid
erDiagram
 RESIDENT o|--o| USER : account
 APARTMENT ||--o{ HOUSEHOLD : occupancy_history
 HOUSEHOLD ||--o{ MEMBERSHIP : includes
 RESIDENT ||--o{ MEMBERSHIP : joins
 RESIDENT ||--o{ RESIDENCE_EVENT : has
 HOUSEHOLD ||--o{ RESIDENCE_EVENT : context
 FEE_TYPE ||--o{ FEE_CAMPAIGN : classifies
 FEE_TYPE ||--o{ FEE_RATE : prices
 APARTMENT ||--o{ BILL : charged
 HOUSEHOLD ||--o{ BILL : liable
 FEE_CAMPAIGN ||--o{ BILL : generates
 INVOICE o|--o{ BILL : groups
 INVOICE ||--o{ PAYMENT : receives
 RESIDENT o|--o{ PAYMENT : payer
 USER o|--o{ PAYMENT : collector
 FEE_CAMPAIGN ||--o{ CONTRIBUTION_PARTICIPATION : receives
 RESIDENT ||--o{ CONTRIBUTION_PARTICIPATION : contributes
 HOUSEHOLD ||--o{ CONTRIBUTION_PARTICIPATION : attributed
 HOUSEHOLD ||--o{ VEHICLE : registers
 VEHICLE ||--o{ PARKING_RENTAL : assigned
 PARKING_LOT ||--o{ PARKING_RENTAL : history
 HOUSEHOLD ||--o{ PARKING_RENTAL : rents
 HOUSEHOLD ||--o{ UTILITY_CHARGE : owes
 BILL o|--o| UTILITY_CHARGE : generated_from
 RESIDENT ||--o{ NOTIFICATION : receives
 BILL o|--o{ NOTIFICATION : about
 FEE_CAMPAIGN o|--o{ NOTIFICATION : about
 RESIDENT ||--o{ RESIDENT_REQUEST : submits
 USER o|--o{ RESIDENT_REQUEST : reviews
```
ERD minh họa mô hình Invoice nhóm Bill của sách. Nếu thực tế V2 dùng PaymentAllocation, vẽ lại Payment–Allocation–Bill; không giữ hai cơ chế cùng tính tiền. Bill legacy có thể chưa gắn hộ/đợt; ghi ngoại lệ. N–N Apartment–Resident qua Household/Membership (theo lịch sử); Resident–Contribution qua participation hoặc giao dịch tương đương; Apartment–ParkingLot qua rental; broadcast Notification–Resident qua recipient nếu dùng. 1–1 optional User–Resident dùng UNIQUE FK, UtilityCharge–Bill dùng UNIQUE FK. Không bắt buộc mọi cư dân có login hoặc admin phải có resident (điều chỉnh so với sách). Chủ hộ là vai trò membership, không FK vòng bắt buộc. Một invoice rỗng chỉ được phép ở draft nếu có; khi phát hành >=1 khoản thu. 

## 3. Ma trận nghiệp vụ và kiểm thử
| Nguồn | Nghiệp vụ | Dữ liệu / test bắt buộc |
|---|---|---|
| 6–8, 40, 63–65, 71–73 | đăng ký/login/profile/password, quyền cư dân/quản lý | User–Resident UQ FK, hash, không tự cấp admin, cư dân không xem hộ khác |
| 40–43, 64–65 | danh sách/tìm kiếm/thống kê căn hộ/cư dân/hộ, chủ hộ, liên hệ | Apartment–Household–Membership–Resident; mã trùng bị từ chối; lịch sử khi chuyển hộ; birth year |
| 7, 40–42 | tạm trú, tạm vắng, biến động, yêu cầu cập nhật | ResidenceEvent, ResidentRequest; khoảng ngày, người duyệt, giữ lịch sử |
| 6, 45–50, 9.2 | CRUD khoản thu, danh sách theo hộ/tháng, thông báo | FeeType/Rate/Campaign/Bill/Notification; căn hộ tồn tại, amount không âm, hạn nộp, chống sinh trùng, giao dịch tạo thông báo nhất quán |
| 6 | dịch vụ và quản lý theo diện tích | snapshot diện tích, đơn giá, kỳ; dịch vụ 2500–16500 là khoảng tham khảo; quản lý từ 7000; test đổi giá không đổi lịch sử |
| 6, 44–47, 59–62 | đóng góp tự nguyện theo quỹ/đợt | type/campaign/participation hoặc tương đương; không đóng không thành nợ; ghi người nộp, hộ, số tiền |
| 40, 60–62, 9.3 | thu phí trực tiếp/QR, invoice nhiều bill | Invoice/Payment/allocation tùy mô hình; người nộp, ngày nộp, số tiền, người thu, trạng thái; retry QR không trùng, tổng tiền khớp |
| 40, 45, 76–77 | thống kê tổng thu, số hộ đã nộp, trạng thái theo khoản/đợt | SUM thực thu SUCCESS, COUNT DISTINCT household, lọc period/campaign, không tính trùng join; phân biệt số hộ đóng và số hộ hoàn thành nghĩa vụ |
| 8, 40–43, 62 | phương tiện, vị trí, thuê chỗ, phí tháng | Vehicle/ParkingLot/ParkingRental/Bill; xe máy 70000, ô tô tạm 1200000; không chồng lấn thuê; không thu trùng |
| 8 | điện/nước/internet theo thông báo NCC | UtilityCharge/Bill; mỗi kỳ và nguồn chống trùng; không tự tính công tơ |
| 40 | thông báo, khiếu nại/đề xuất | Notification/ResidentRequest; read per recipient, trạng thái xử lý, phân quyền |

## 4. Prompt Codex: DATABASE-02 FINAL AUDIT
Đọc tài liệu này và PDF gốc nếu Leader đã đặt trong repo (trang in nêu trên), V1/V2 SQL, mọi entity/enum/repository, docs/design, README và báo cáo test. Trích inventory thực tế từ INFORMATION_SCHEMA trên DB thử nghiệm đã migrate; mỗi bảng, cột, kiểu, nullable, default, PK/FK/unique/check/index, quan hệ và delete rule. Đối chiếu với ma trận trên: PASS / PARTIAL / MISSING / N/A (có lý do), bằng chứng file:line và SQL. Đặc biệt kiểm tra Invoice, contribution loại/quỹ và người nộp N–N, ParkingLot/Rental, ResidentRequest, birth year, FK thật User–Resident, thông báo và QR. Không coi 20 bảng hay 6/6 test là bằng chứng coverage. Phân biệt mô hình sách và giải pháp tương đương; không tạo bảng trùng. 

Sửa thiếu sót ở schema/entity/repository/seed/doc trong cùng branch chore/db-business-schema bằng migration tiếp theo (V3 nếu chưa dùng); giữ checksum V1/V2, không drop/truncate/reset/baseline tùy tiện, không xóa volume hoặc ghi DB chính. Nếu một quyết định ảnh hưởng dữ liệu legacy và không có mapping an toàn, ghi blocker và không tự đoán. Không triển khai UI/service nghiệp vụ ngoài tương thích bắt buộc. Lập tài liệu docs/design/database-final-audit.md, data dictionary vật lý và ERD chính xác theo SQL, đánh dấu các invariant cần service transaction và giao chủ module. Chạy fresh V1→latest, upgrade V1 và V2→latest, checksum dữ liệu gốc, validate, Maven, smoke, seed idempotent, negative tests FK/unique/check; test concurrency/QR/permissions nếu đã có logic, nếu chưa ghi PENDING và test case bàn giao. MySQL CHECK không kiểm tra cross-row, dùng unique generated key hoặc transaction locking phù hợp cho overlap/chủ hộ/biển số. Không giả định nullable UNIQUE ngăn mọi bản ghi trùng. Không tự thêm dependency/đổi version. Báo cáo bảng thực tế, gap đã sửa, gap còn lại, command và kết quả thực. Không commit/push/merge.

## 5. Quyết định cần Leader xác nhận trước freeze
- Phạm vi chương 6 mở rộng: giữ schema cho vị trí đỗ, QR, khiếu nại/yêu cầu; ưu tiên bốn luồng trang 8 khi lập trình, xác nhận giảng viên nếu cần giảm UI.
- Một hộ active/căn hộ, một nơi cư trú chính/cư dân; chủ hộ thuộc membership; lưu lịch sử. Ai chịu phí căn trống/chuyển giữa tháng cần chốt; đề xuất tính theo hộ/chủ sở hữu chịu trách nhiệm tại ngày đầu kỳ, không prorate.
- Ô tô 1.200.000 đồng/xe/tháng là giả định do lỗi đơn vị đề; QR tích hợp thật hay demo phải công bố rõ; không ghi paid chỉ vì tạo QR.
- MVP thanh toán trọn gói hoặc trả từng phần: giữ model V2 nếu đáp ứng; nếu không, chọn một hợp đồng rõ ràng (Invoice nhiều Bill, allocation nếu trả nhiều lần). Không đếm Bill và Payment hai lần. Legacy đã đánh dấu paid nhưng thiếu giao dịch cần báo riêng hoặc backfill có bằng chứng, không bịa người/ngày nộp.
- Hạ tầng chỉ freeze khi kiểm tra trực tiếp schema và migration đạt, backup + áp dụng DB chính, mọi thành viên sync; service rules pending không đồng nghĩa schema thiếu nếu đã có cấu trúc hỗ trợ.

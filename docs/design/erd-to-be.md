# ERD TO-BE

Đề xuất để nhóm duyệt trước khi phân công migration. Phạm vi đối chiếu gồm đề bài *De tai bai tap lon (4).pdf*, trang in 6–8, bản nhóm *04-system-design.md* (mục 3, 4 và 7), [baseline hiện tại](../project/development-baseline.md) và [ERD AS-IS](erd-as-is.md).

DATABASE-01 đưa schema AS-IS vào Flyway V1. Các thay đổi trong sơ đồ dưới đây cần migration tiếp theo, kèm bước chuyển dữ liệu và kiểm tra đối soát trước khi bỏ cấu trúc cũ.

Kiểu dữ liệu theo MySQL 8.4. `NN` là `NOT NULL`; `NULL` là tùy chọn. `UK` trên cột là UNIQUE đơn; UNIQUE ghép được liệt kê sau sơ đồ. PK là BIGINT AUTO_INCREMENT, trừ các khóa được ghi rõ. Đường quan hệ mô tả khóa ngoại dự kiến.

```mermaid
erDiagram
    RESIDENT ||..o| USER : "có tài khoản"
    APARTMENT ||..o{ APARTMENT_ROOM : "gồm phòng"
    APARTMENT ||..o{ HOUSEHOLD : "có hộ theo thời gian"
    RESIDENT o|..o{ HOUSEHOLD : "đứng tên chủ hộ hiện tại"
    HOUSEHOLD ||..o{ MEMBERSHIP : "có thành viên"
    RESIDENT ||..o{ MEMBERSHIP : "thuộc hộ theo thời gian"
    MEMBERSHIP ||..o{ RESIDENCE_EVENT : "ghi biến động"
    USER ||..o{ RESIDENCE_EVENT : "ghi nhận"
    FEE_TYPE ||..o{ FEE_CAMPAIGN : "phân loại"
    FEE_CAMPAIGN ||..o{ BILL : "phát sinh"
    HOUSEHOLD ||..o{ BILL : "nhận khoản thu"
    BILL ||..o{ PAYMENT : "ghi lần thu"
    USER o|..o{ PAYMENT : "ghi thủ công"
    RESIDENT ||..o{ NOTIFICATION : "nhận"
    BILL o|..o{ NOTIFICATION : "đính kèm"
    HOUSEHOLD ||..o{ VEHICLE : "đăng ký"
    MEMBERSHIP o|..o{ VEHICLE : "đứng tên đăng ký"
    HOUSEHOLD ||..o{ UTILITY_CHARGE : "chịu phí"
    FEE_TYPE ||..o{ UTILITY_CHARGE : "loại tiện ích"
    UTILITY_CHARGE o|..o| BILL : "đối chiếu"

    USER {
        bigint id PK "NN"
        bigint resident_id FK,UK "NN"
        varchar(100) username UK "NN"
        varchar(255) password_hash "NN"
        varchar(24) role "NN"
        boolean active "NN"
        datetime(6) created_at "NN"
    }
    APARTMENT {
        bigint id PK "NN"
        varchar(32) apartment_number UK "NN"
        smallint floor "NN"
        smallint room_count "NN"
        decimal(10,2) area_m2 "NN"
        varchar(24) type "NN"
        varchar(24) status "NN"
    }
    APARTMENT_ROOM {
        bigint id PK "NN"
        bigint apartment_id FK "NN, UNIQUE ghép"
        varchar(32) room_code "NN, UNIQUE ghép"
        varchar(24) kind "NN"
        decimal(10,2) area_m2 "NULL"
    }
    HOUSEHOLD {
        bigint id PK "NN"
        bigint apartment_id FK "NN"
        bigint head_resident_id FK "NULL khi lập hồ sơ"
        varchar(32) household_code UK "NN"
        date start_date "NN"
        date end_date "NULL"
    }
    RESIDENT {
        bigint id PK "NN"
        varchar(255) full_name "NN"
        date birth_date "NULL"
        varchar(24) gender "NULL"
        varchar(30) identity_number UK "NULL"
        varchar(255) email UK "NULL"
        varchar(30) phone "NULL"
    }
    MEMBERSHIP {
        bigint id PK "NN"
        bigint household_id FK "NN, UNIQUE ghép"
        bigint resident_id FK "NN, UNIQUE ghép"
        varchar(40) relationship_to_head "NN"
        varchar(24) residence_kind "NN"
        date start_date "NN, UNIQUE ghép"
        date end_date "NULL"
    }
    RESIDENCE_EVENT {
        bigint id PK "NN"
        bigint membership_id FK "NN"
        bigint recorded_by_user_id FK "NN"
        varchar(24) event_type "NN"
        date effective_from "NN"
        date effective_to "NULL, bắt buộc với tạm trú và tạm vắng"
        varchar(500) note "NULL"
        datetime(6) recorded_at "NN"
    }
    FEE_TYPE {
        bigint id PK "NN"
        varchar(32) code UK "NN"
        varchar(120) name "NN"
        varchar(24) obligation "NN"
        varchar(24) calculation_basis "NN"
        varchar(24) frequency "NN"
    }
    FEE_CAMPAIGN {
        bigint id PK "NN"
        bigint fee_type_id FK "NN, UNIQUE ghép cho đợt tháng"
        varchar(32) campaign_code UK "NN"
        varchar(160) title "NN"
        date period_start "NN, UNIQUE ghép cho đợt tháng"
        date period_end "NN"
        date due_date "NULL, bắt buộc nếu thu bắt buộc"
        decimal(16,2) unit_price "NULL, bắt buộc nếu tính theo số lượng"
        varchar(24) status "NN"
    }
    BILL {
        bigint id PK "NN"
        bigint campaign_id FK "NN, UNIQUE ghép"
        bigint household_id FK "NN, UNIQUE ghép"
        bigint utility_charge_id FK,UK "NULL"
        decimal(12,2) quantity "NULL"
        decimal(16,2) unit_price_snapshot "NULL"
        decimal(16,2) amount_due "NULL với đóng góp mở"
        datetime(6) issued_at "NN"
        varchar(24) status "NN"
    }
    PAYMENT {
        bigint id PK "NN"
        bigint bill_id FK "NN"
        bigint recorded_by_user_id FK "NULL"
        varchar(64) receipt_number UK "NN"
        varchar(32) method "NN"
        varchar(128) external_reference "NULL, UNIQUE ghép"
        decimal(16,2) amount "NN"
        datetime(6) paid_at "NN"
        varchar(24) status "NN"
    }
    NOTIFICATION {
        bigint id PK "NN"
        bigint resident_id FK "NN"
        bigint bill_id FK "NULL"
        varchar(24) kind "NN"
        varchar(255) title "NULL"
        text message "NN"
        varchar(255) action_label "NULL"
        varchar(255) action_path "NULL"
        datetime(6) created_at "NN"
        datetime(6) read_at "NULL"
    }
    VEHICLE {
        bigint id PK "NN"
        bigint household_id FK "NN"
        bigint registered_by_membership_id FK "NULL"
        varchar(20) license_plate "NN, UNIQUE ghép"
        varchar(24) vehicle_type "NN"
        date registered_from "NN, UNIQUE ghép"
        date registered_until "NULL"
    }
    UTILITY_CHARGE {
        bigint id PK "NN"
        bigint household_id FK "NN, UNIQUE ghép"
        bigint fee_type_id FK "NN, UNIQUE ghép"
        varchar(120) provider_name "NN"
        varchar(120) provider_notice_ref "NN"
        date billing_month "NN, UNIQUE ghép"
        decimal(16,2) reported_amount "NN"
        datetime(6) received_at "NN"
    }
```

## Ràng buộc và lịch sử

- UNIQUE ghép cho `ApartmentRoom(apartment_id, room_code)`, `Membership(household_id, resident_id, start_date)`, `Bill(campaign_id, household_id)`, `Payment(method, external_reference)` khi có mã đối soát, `Vehicle(license_plate, registered_from)` và `UtilityCharge(household_id, fee_type_id, billing_month)`. Mỗi khoản thu theo tháng chỉ có một `FeeCampaign` cho cặp `(fee_type_id, period_start)`. Áp dụng UNIQUE có điều kiện cho khoản thu theo tháng bằng khóa sinh nullable nếu dùng MySQL. Nhiều đợt tự nguyện cùng ngày dùng mã đợt riêng.
- `Apartment.room_count` lưu tổng số phòng để chuyển dữ liệu từ baseline. Khi đã kiểm kê đầy đủ phòng, đối chiếu tổng này với chi tiết `ApartmentRoom` trong cùng giao dịch. Căn hộ có thể chưa có dòng chi tiết trong lúc kiểm kê. Danh mục vận hành cần theo dữ liệu tòa nhà: 30 tầng gồm 1 tầng ki-ốt, 4 tầng đế, 24 tầng nhà ở và 1 tầng penthouse.
- Dùng khoảng thời gian nửa mở `[start_date, end_date)` cho hộ, thành viên và xe. Khi có ngày kết thúc, ngày này phải lớn hơn ngày bắt đầu. Dự kiến một hộ đang hiệu lực mỗi căn hộ và một nơi cư trú chính đang hiệu lực mỗi cư dân. Trước khi kích hoạt hộ, `head_resident_id` phải trỏ tới thành viên còn hiệu lực của chính hộ đó. Tách giai đoạn `Membership` khi đổi hộ hoặc đổi quan hệ với chủ hộ và cập nhật giai đoạn cùng con trỏ chủ hộ trong một giao dịch. Giữ thông tin sở hữu nhiều căn hộ trong giai đoạn chuyển đổi cho tới khi nhóm chốt mô hình sở hữu. Hồ sơ của admin bootstrap có thể không có membership. Dùng `birth_date` để tính tuổi. Dữ liệu cũ chỉ có tuổi cần xác minh ngày sinh khi backfill.
- `ResidenceEvent` tham chiếu một `Membership` để xác định đồng thời cư dân và hộ, theo đúng ngữ cảnh tại thời điểm xảy ra. Nhật ký lưu người ghi, thời điểm ghi và loại sự kiện nhập hộ, rời hộ, đổi quan hệ, tạm trú hoặc tạm vắng. Tạm trú và tạm vắng phải có khoảng hiệu lực hợp lệ thuộc giai đoạn thành viên.
- `FeeType` quy định bắt buộc hoặc tự nguyện, cách tính (`AREA`, `VEHICLE_COUNT`, `PROVIDER_AMOUNT`, `OPEN_CONTRIBUTION`) và tần suất. `FeeCampaign` giữ đơn giá và kỳ thu. Hóa đơn lưu số lượng, đơn giá và số tiền tại thời điểm phát hành. Phí tháng dùng ngày đầu tháng cho kỳ và cuối tháng theo quy ước thống nhất. Phí đóng góp có thể nhận số tiền tùy tâm và không tính nợ quá hạn. Tiền dùng DECIMAL, số thu dương, đơn giá và số phải thu không âm. Tổng thu chỉ cộng các lần thanh toán hợp lệ, dựa trên trạng thái giao dịch; ghi nhận biên lai hoặc mã đối soát để tránh ghi trùng. Khóa hộ, kỳ và hóa đơn khi ghi để kiểm soát thu vượt mức với khoản bắt buộc.
- Mỗi xe có một đăng ký hiệu lực theo biển số đã chuẩn hóa. Nếu ghi người đăng ký, membership phải thuộc chính hộ và có hiệu lực tại ngày đăng ký. Đợt thu xe máy và ô tô dùng loại phí riêng, dựa trên số đăng ký đủ điều kiện tại mốc chốt kỳ. `UtilityCharge` lưu đúng số tiền, nhà cung cấp, mã thông báo và tháng ghi trên chứng từ. Hóa đơn phải khớp hộ, loại tiện ích và kỳ thu của chứng từ. Một chứng từ đã chuẩn hóa được phân bổ tối đa một hóa đơn trong mô hình đề xuất.
- Thông báo có đúng một người nhận; thông báo thu tiền tham chiếu hóa đơn và có thể phát đến nhiều người bằng nhiều dòng. Hợp nhất thông báo thường và thủ công vào `Notification` theo từng người nhận khi chuyển đổi. Mô hình sử dụng `Membership` thay hai collection căn hộ–cư dân, FK từ hộ và khoản thu thay `apartment_bills`, và giá theo kỳ thay phần đơn giá tương ứng trong `ApartmentFeeUnit`. Giữ cấu hình đơn giá cũ và bảng thông báo thủ công trong giai đoạn chuyển tiếp đến khi nhóm có phương án chuyển dữ liệu, lịch sử gửi hàng loạt và các tính năng ngoài đề bài như giá giữ xe theo giờ. Các FK lịch sử ưu tiên `RESTRICT` để giữ dữ liệu tra cứu.

## Requirement → Entity → Relationship → Business Rule

Cột cuối đánh giá luồng đã quan sát được qua controller, service hoặc smoke test baseline. Chức năng trong thiết kế mục tiêu cần được triển khai và kiểm thử ở migration/module tương ứng.

| Requirement | Entity | Relationship | Business Rule | Hiện trạng baseline |
|---|---|---|---|---|
| V1.0 Đăng ký tài khoản, đăng nhập tài khoản được cấp và phân quyền Ban quản trị | User, Resident | Resident 1–0..1 User | Username duy nhất; đăng ký không tự cấp ADMIN; API quản trị yêu cầu vai trò quản trị; lưu hash mật khẩu | Có luồng đăng ký, OTP và login admin; baseline xác minh login và một số ranh giới quyền. Cần kiểm thử đầy đủ hành vi đăng ký và phân quyền. |
| V1.0 Quản lý thông tin cá nhân, đổi mật khẩu | User, Resident | User → Resident | Người dùng sửa hồ sơ của mình; xác thực mật khẩu cũ khi đổi | Có endpoint profile/đổi mật khẩu; cần xác minh phạm vi quyền và luồng cập nhật đầu cuối. |
| V1.0 Chi tiết căn hộ/phòng và thông tin cư dân để tra cứu, cung cấp cơ quan chức năng | Apartment, ApartmentRoom, Household, Resident, Membership | Apartment 1–N Room; Apartment 1–N Household 1–N Membership N–1 Resident | Tra cứu thông tin phòng, hộ và cư dân tại thời điểm yêu cầu, áp dụng quyền truy cập | Có quản lý căn hộ, số phòng và lọc cư dân; thiếu chi tiết từng phòng, mô hình hộ và báo cáo lịch sử. |
| V1.0 Nhân khẩu trong hộ và biến động | Household, Resident, Membership, ResidenceEvent | Membership nối cư dân với hộ; 1–N nhật ký | Lưu quan hệ với chủ hộ, thời điểm nhập/rời và người ghi | Có liên kết cư dân–căn hộ và trạng thái; thiếu lịch sử thành viên và hồ sơ chủ hộ. |
| V1.0 Tạm vắng, tạm trú | Membership, ResidenceEvent | 1–N sự kiện theo thành viên | Bắt buộc ngày bắt đầu/kết thúc; giữ lịch sử các lần khai báo | Có enum trạng thái; thiếu kỳ hiệu lực và lịch sử. |
| V1.0 Tạo khoản thu dịch vụ bắt buộc theo tháng | FeeType, FeeCampaign, Bill, Household, Apartment | Loại → đợt → hóa đơn của hộ; hộ → căn hộ | Diện tích × đơn giá; đề bài nêu 2.500–16.500 đồng/m²/tháng; lưu kỳ và đơn giá áp dụng | Có quản lý bill và loại phí dịch vụ; thiếu đợt, kỳ, hộ và snapshot đơn giá. |
| V1.0 Khoản thu quản lý bắt buộc theo tháng | FeeType, FeeCampaign, Bill, Household, Apartment | Loại → đợt → hóa đơn của hộ | Diện tích × đơn giá; BlueMoon từ 7.000 đồng/m² mỗi tháng | Có nhóm hóa đơn chi phí; thiếu bằng chứng luồng riêng tính phí quản lý theo quy tắc đề bài. |
| V1.0 Tạo và theo dõi các đợt đóng góp | FeeType, FeeCampaign, Bill, Payment | Đợt → hóa đơn theo hộ → lần đóng | Tự nguyện, thu theo đợt và có thể đóng số tiền bất kỳ; chưa đóng không tạo nợ | Có loại CONTRIBUTION; thiếu mô hình đợt, phân biệt nghĩa vụ và sổ thu theo từng lần. |
| V1.0 Lập danh sách thu, gửi thông báo thu tiền hằng tháng | FeeCampaign, Bill, Household, Membership, Notification | Đợt → hóa đơn hộ → thông báo cho cư dân | Chọn người nhận của hộ, hiển thị kỳ, số tiền và hạn; ghi lịch sử gửi/đọc | Có lưu thông báo theo cư dân và service thông báo hóa đơn; thiếu liên kết FK hóa đơn và theo dõi gửi theo hộ/kỳ. |
| V1.0 Thu phí, tra cứu và thống kê khoản thu/đóng góp | FeeType, FeeCampaign, Household, Bill, Payment | Hóa đơn theo hộ/kỳ → các lần thanh toán | Tìm theo hộ, loại và kỳ; tổng hợp phải thu, đã thu, còn phải thu và tổng đóng góp dựa trên giao dịch hợp lệ | Có lọc bill, thao tác xác nhận đã trả và trường đối soát; thiếu sổ Payment và thống kê đóng góp theo đợt/hộ. |
| V2.0 Đăng ký và thu gửi xe máy/ô tô theo tháng | Vehicle, Household, Membership, FeeType, FeeCampaign, Bill | Hộ → xe; người đăng ký tùy chọn; đợt theo loại xe → hóa đơn theo hộ | Xe máy 70.000 đồng/xe/tháng; ô tô tạm hiểu 1.200.000 đồng/xe/tháng vì đề bài lặp đơn vị; áp dụng trên số xe đủ điều kiện | Có cột cấu hình giá gửi xe; thiếu đăng ký xe và luồng tính hóa đơn từ đăng ký. |
| V2.0 Thu hộ điện, nước và internet theo thông báo nhà cung cấp | UtilityCharge, Household, Apartment, FeeType, FeeCampaign, Bill | Căn hộ → hộ → chứng từ theo loại/kỳ → hóa đơn | Thu hằng tháng đúng số tiền trên thông báo, đối chiếu theo nhà cung cấp, mã chứng từ và tháng | Có loại điện/nước và giá đơn vị; thiếu hồ sơ thông báo nhà cung cấp, đối soát thu hộ và loại internet. |
| V1.0/V2.0 Ứng dụng web Java Spring Boot, ReactJS và MySQL tập trung | Toàn mô hình | API Backend truy cập MySQL | Cơ sở dữ liệu phục vụ chung, các luồng quản trị áp dụng quyền phía Backend | Stack đã có và chạy được theo baseline; các module mục tiêu vẫn cần kiểm thử riêng. |

## Hợp đồng tích hợp từ thiết kế nhóm

API dùng kỳ tháng `YYYY-MM`. Database lưu mốc ngày đầu tháng, ngày nghiệp vụ dùng ISO. Backend dùng `BigDecimal` và làm tròn VND đến đồng theo quy tắc nhóm chốt. Service tạo hóa đơn chung nhận mã hộ, kỳ, loại, số tiền và khóa nguồn hoặc mã đợt. Việc tạo hóa đơn và gắn nguồn nằm trong cùng giao dịch. Giữ `Bill.apartmentNumber` và các trường template cần thiết trong giai đoạn chuyển đổi, kiểm tra toàn bộ nơi sử dụng trước khi bỏ. Thanh toán bắt buộc trong MVP có thể thu đủ một lần. Khi cần giữ thanh toán từng phần, kiểm tra tổng thu và chống xác nhận trùng. Giữ chứng từ đã thanh toán để đối soát.

Ca nghiệm thu trong bản nhóm gồm căn 80 m² có phí dịch vụ 400.000 đồng và phí quản lý 560.000 đồng, hai xe máy và một ô tô có phí 1.340.000 đồng, ba khoản tiện ích tổng 850.000 đồng. Tổng bắt buộc là 3.150.000 đồng. Đóng góp tự nguyện được thống kê riêng. Các ca này thuộc các module triển khai sau V1.

## Kiểm tra dữ liệu trước khi chuyển đổi

| Dữ liệu V1 | Cách đối chiếu trước khi siết ràng buộc |
|---|---|
| `users.name`, `users.password`, `users.resident_id` | Kiểm tra tên đăng nhập rỗng hoặc trùng, hash thiếu, ID cư dân mồ côi và trường hợp nhiều tài khoản trỏ cùng cư dân trước khi áp dụng `User.username`, `password_hash` và quan hệ 1–0..1. |
| `apartments.room_number`, `apartment_residents`, `resident_apartment_numbers` | Kiểm tra giá trị số phòng trước khi điền `room_count`. Đối chiếu hai phía liên kết căn hộ–cư dân. Ngày nhập hộ, chủ hộ và thông tin từng phòng cần được bổ sung từ hồ sơ nghiệp vụ. |
| `bills.apartment_number`, `apartment_bills`, trạng thái và mã giao dịch của `bills` | Đối chiếu liên kết theo mã và ID. Xác minh kỳ thu và hộ chịu phí tại thời điểm phát hành trước khi gắn `FeeCampaign` và `Household`. Đối chiếu chứng từ trước khi ghi `Payment` từ hóa đơn đã trả. |
| `notifications`, `manual_notifications`, `manual_notification_residents` | Giữ nội dung và thời điểm tạo. Đối soát số dòng theo người nhận khi chuyển thông báo thủ công. Chỉ điền `read_at` hoặc `bill_id` khi có dữ liệu xác minh được. |

## Quyết định cần Leader xác nhận

- Thống nhất một hộ có hiệu lực mỗi căn hộ, một nơi cư trú chính mỗi cư dân, quy tắc chọn chủ hộ, xử lý sở hữu nhiều căn hộ, người nhận thông báo và mức chi tiết phòng/báo cáo.
- Chốt mức phí dịch vụ, đơn giá quản lý, cách làm tròn, kỳ và cách xử lý chuyển hộ/đổi xe giữa kỳ. Xác nhận **1.200.000 đồng/xe ô tô/tháng**, cách xử lý thu thiếu/thừa và đóng góp tự nguyện.
- Chốt khóa đối soát chứng từ điện/nước/internet, xử lý điều chỉnh hoặc nhiều thông báo cùng loại trong tháng, và hộ chịu phí khi đổi hộ giữa kỳ.
- Chốt vai trò được cấp tài khoản quản trị, cách chuyển các liên kết Java mồ côi, username trùng, nhật ký thông báo cũ và hóa đơn đã thu vào mô hình mới. Từng chủ module nhận version migration riêng sau khi nhóm duyệt.

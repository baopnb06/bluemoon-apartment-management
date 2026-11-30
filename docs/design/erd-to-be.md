# ERD vật lý BlueMoon sau V3

[Data dictionary vật lý](database-physical-inventory.md) ghi đầy đủ từng cột và tên ràng buộc.
Sơ đồ dưới đây có 43 cạnh FK lấy từ MySQL thử nghiệm sau Flyway V1–V3. Mỗi cạnh ghi tên khóa ngoại.
`o|` phía cha có nghĩa FK nullable, `o|` phía con có nghĩa cột FK được bảo đảm duy nhất. Các quan hệ đều không định danh.

```mermaid
erDiagram
    apartments ||..o{ apartment_bills : FKqkh6ngqpqle2ykesd0trfqrjw
    apartments ||..o{ apartment_residents : FKgv284guyri02pnnubkhadqo1y
    apartments ||..o{ apartment_rooms : fk_apartment_rooms_apartment
    fee_campaigns o|..o{ bills : fk_bills_campaign
    households o|..o{ bills : fk_bills_household
    invoices o|..o{ bills : fk_bills_invoice_household
    users o|..o{ fee_campaigns : fk_fee_campaigns_creator
    fee_types ||..o{ fee_campaigns : fk_fee_campaigns_type
    users o|..o{ fee_types : fk_fee_types_creator
    apartments ||..o{ households : fk_households_apartment
    apartments ||..o{ invoices : fk_invoices_apartment
    households ||..o{ invoices : fk_invoices_household_apartment
    residents o|..o{ invoices : fk_invoices_payer
    manual_notifications ||..o{ manual_notification_residents : FKgx9g072jivtvbm6uina2753aj
    residents ||..o{ manual_notification_residents : FKjm8pvh2i6k8wa9a5rggms6kbb
    households ||..o{ memberships : fk_memberships_household
    residents ||..o{ memberships : fk_memberships_resident
    bills o|..o{ notifications : fk_notifications_bill
    fee_campaigns o|..o{ notifications : fk_notifications_campaign
    residents ||..o{ notifications : FKlaoqwvh0eka70mlkafetbmj3t
    households ||..o{ parking_rentals : fk_parking_rentals_household
    parking_lots ||..o{ parking_rentals : fk_parking_rentals_lot_type
    vehicles ||..o{ parking_rentals : fk_parking_rentals_vehicle_context
    bills o|..o{ payments : fk_payments_bill
    bills o|..o{ payments : fk_payments_bill_unbundled
    invoices o|..o{ payments : fk_payments_invoice
    residents o|..o{ payments : fk_payments_payer
    users o|..o{ payments : fk_payments_user
    bills o|..o{ payments : fk_payments_voluntary_bill
    memberships ||..o{ residence_events : fk_residence_events_membership
    users o|..o{ residence_events : fk_residence_events_user
    residents ||..o{ resident_apartment_numbers : FK7gv3msi69lgc4kyfuxvpj5hf0
    apartments o|..o{ resident_requests : fk_resident_requests_apartment
    households o|..o{ resident_requests : fk_resident_requests_household
    households o|..o{ resident_requests : fk_resident_requests_household_apartment
    residents ||..o{ resident_requests : fk_resident_requests_resident
    users o|..o{ resident_requests : fk_resident_requests_reviewer
    residents o|..o| users : fk_users_verified_resident
    bills o|..o| utility_charges : fk_utility_charges_bill
    households ||..o{ utility_charges : fk_utility_charges_household
    fee_types ||..o{ utility_charges : fk_utility_charges_type
    households ||..o{ vehicles : fk_vehicles_household
    memberships o|..o{ vehicles : fk_vehicles_registrant

    apartment_fee_units {
        bigint id PK
    }
    flyway_schema_history {
        int installed_rank PK
    }
```

## Bội số và ngữ nghĩa

| Quan hệ | Đường dữ liệu thực tế |
|---|---|
| User ↔ Resident, 0..1–0..1 | `users.verified_resident_id` generated, UNIQUE và FK. Chỉ áp cho hàng đã bật `identity_enforced`. `users.resident_id` vẫn giữ giá trị legacy. |
| Bill ↔ UtilityCharge, 0..1–0..1 | `utility_charges.bill_id` nullable UNIQUE và FK ghép cùng hộ. |
| Invoice → Bill, 1–N | `bills.billing_invoice_id` optional. Bill bắt buộc V2 mới có thể gắn invoice cùng hộ. Kiểm tra số bill tối thiểu khi phát hành tại Service. |
| Invoice → Payment, 1–N lịch sử | `payments.invoice_id` nullable. `successful_invoice_id` generated UNIQUE giới hạn một payment `PAID` đồng thời. |
| Apartment ↔ Resident, N–N theo lịch sử | `apartments ← households ← memberships → residents` theo kỳ cư trú. Hai collection legacy vẫn tồn tại. |
| Resident ↔ Contribution, N–N theo lượt | `residents ← payments → bills → fee_campaigns → fee_types` đối với loại `VOLUNTARY`. Hai bảng danh mục/đợt hiện hữu là `ContributionType`/`Contribution`. |
| Apartment ↔ ParkingLot, N–N theo lịch sử | `apartments ← households ← parking_rentals → parking_lots`. Bản ghi thuê tham chiếu Vehicle cùng hộ và loại. |
| ManualNotification ↔ Resident, N–N | `manual_notification_residents` có hai FK. V1 chưa có UNIQUE cặp. `notifications` riêng từng người có đúng một recipient. |

## Liên kết ứng dụng còn từ V1

- `bills.apartment_number` là mã căn theo luồng cũ hoặc snapshot. Khoản thu nghiệp vụ truy căn hộ thật qua hộ.
- `bills.invoice_id` là ID logic legacy. V3 dùng `billing_invoice_id` để tránh tự ghép các ID chưa xác minh.
- `apartment_bills.bill_id`, `apartment_residents.resident_id` và `resident_apartment_numbers.apartment_number` là liên kết logic trong collection V1. FK thật của mỗi collection chỉ nối về bảng sở hữu.

Xem [hợp đồng module](database-contract.md) và [truy vết yêu cầu](database-final-audit.md).

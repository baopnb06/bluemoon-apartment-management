# ERD AS-IS

Khảo sát `bluemoon_db` trên MySQL 8.4.13 bằng metadata và `mysqldump --no-data`. Schema có 11 bảng InnoDB dùng `utf8mb4` và `utf8mb4_0900_ai_ci`. Metadata cho thấy schema không có view, trigger, routine hoặc event. [V1](../../Backend/src/main/resources/db/migration/V1__baseline_schema.sql) lưu DDL của 11 bảng, gồm tên constraint, chỉ mục và giá trị mặc định. Flyway tạo thêm bảng kỹ thuật `flyway_schema_history` khi áp dụng V1 hoặc ghi baseline.

## Khóa ngoại vật lý

Mỗi dòng con trong sáu quan hệ dưới đây bắt buộc tham chiếu một dòng cha. Mỗi dòng cha có thể có từ 0 đến nhiều dòng con. MySQL dùng hành vi mặc định `NO ACTION` khi cập nhật hoặc xóa khóa cha. Bốn bảng collection/join chưa có PK hoặc UNIQUE. Các cột ghi `NULL` có mặc định `NULL`.

```mermaid
erDiagram
    apartments ||..o{ apartment_bills : apartment_id
    apartments ||..o{ apartment_residents : apartment_id
    manual_notifications ||..o{ manual_notification_residents : manual_notification_id
    residents ||..o{ manual_notification_residents : resident_id
    residents ||..o{ notifications : resident_id
    residents ||..o{ resident_apartment_numbers : resident_id

    apartment_bills {
        bigint apartment_id FK "NOT NULL"
        bigint bill_id "NULL"
    }
    apartment_fee_units {
        bigint id PK "NOT NULL"
        bigint apartment_price_per_m2 "NOT NULL"
        bigint car_parking_fee_by_hour "NOT NULL"
        bigint car_parking_fee_by_month "NOT NULL"
        bigint electricity_fee_per_kwh "NOT NULL"
        bigint motorbike_parking_fee_by_hour "NOT NULL"
        bigint motorbike_parking_fee_by_month "NOT NULL"
        bigint service_fee_per_m2 "NOT NULL"
        bigint water_fee_per_m3 "NOT NULL"
    }
    apartment_residents {
        bigint apartment_id FK "NOT NULL"
        bigint resident_id "NULL"
    }
    apartments {
        bigint id PK "NOT NULL; AUTO_INCREMENT"
        varchar(255) apartment_number UK "NOT NULL"
        double area "NULL"
        int floor "NULL"
        varchar(255) room_number "NOT NULL"
        enum status "NULL; OCCUPIED,RENT,VACANT"
        enum type "NULL; KIOT,PENHOUSE,STANDARD"
    }
    bills {
        bigint id PK "NOT NULL; AUTO_INCREMENT"
        double amount "NOT NULL"
        varchar(255) apartment_number "NOT NULL"
        enum bill_type "NOT NULL; CONTRIBUTION,ELECTRICITY,FIXED_COST,OTHER,SERVICE_COST,WATER"
        datetime(6) created_at "NULL"
        varchar(255) description "NULL"
        date due_date "NULL"
        bigint invoice_id "NULL"
        datetime(6) last_check_time "NULL"
        varchar(255) payment_error "NULL"
        varchar(255) payment_reference_code "NULL"
        varchar(255) qr_code_url "NULL"
        enum status "NOT NULL; PAID,UNPAID"
        varchar(255) transaction_id "NULL"
    }
    manual_notification_residents {
        bigint manual_notification_id FK "NOT NULL"
        bigint resident_id FK "NOT NULL"
    }
    manual_notifications {
        bigint id PK "NOT NULL; AUTO_INCREMENT"
        datetime(6) created_at "NOT NULL"
        varchar(255) message "NOT NULL"
    }
    notifications {
        bigint id PK "NOT NULL; AUTO_INCREMENT"
        datetime(6) created_at "NOT NULL"
        varchar(255) linkapi "NULL"
        varchar(255) link_header "NULL"
        varchar(255) message "NOT NULL"
        bit(1) is_read "NOT NULL"
        bigint resident_id FK "NOT NULL"
    }
    resident_apartment_numbers {
        bigint resident_id FK "NOT NULL"
        varchar(255) apartment_number "NULL"
    }
    residents {
        bigint id PK "NOT NULL; AUTO_INCREMENT"
        bigint age "NULL"
        varchar(255) email UK "NOT NULL"
        varchar(255) full_name "NOT NULL"
        varchar(255) gender "NULL"
        varchar(255) phone "NULL"
        enum role "NULL; ADMIN,RESIDENT"
        enum status "NULL; TAMTRU,TAMVANG,THUONGTRU"
    }
    users {
        bigint id PK "NOT NULL; AUTO_INCREMENT"
        bit(1) activation "NOT NULL"
        varchar(255) date_created "NULL"
        varchar(255) name "NULL"
        varchar(255) password "NULL"
        bigint resident_id "NULL"
        varchar(255) role "NULL"
    }
```

## Liên kết logic trong Java

| Nguồn | Đích dự kiến | Cardinality và cách truy cập |
|---|---|---|
| `users.resident_id` | `residents.id` | Mỗi user có thể chứa một ID hoặc NULL. Nhiều user có thể ghi cùng một ID. Service truy vấn profile bằng ID. |
| `bills.apartment_number` | `apartments.apartment_number` | Mỗi bill bắt buộc lưu một mã. Một mã có thể xuất hiện trên nhiều bill. Service tìm căn hộ theo mã. |
| `apartment_bills.bill_id` | `bills.id` | Mỗi dòng lưu 0 hoặc 1 ID bill. `Apartment.billIds` là `Set<Long>`. |
| `apartment_residents.resident_id` | `residents.id` | Mỗi dòng lưu 0 hoặc 1 ID cư dân. `Apartment.residentIds` là `Set<Long>`. |
| `resident_apartment_numbers.apartment_number` | `apartments.apartment_number` | Mỗi dòng lưu 0 hoặc 1 mã. `Resident.apartmentNumbers` là `Set<String>`. `ApartmentService` duy trì thông tin cư dân và căn hộ ở hai phía. |

MySQL có thể lưu tham chiếu logic mồ côi. Ứng dụng dùng `users.name` làm tên đăng nhập. Cột này cho phép `NULL` và trùng lặp ở cấp schema. `bills.invoice_id` là giá trị tùy chọn và schema hiện tại chưa có bảng invoice làm đích. `ApartmentFeeUnit` ánh xạ bảng cấu hình đơn giá độc lập. `ChangePasswordRequest` là lớp yêu cầu Java không có annotation `@Entity`.

# Data dictionary vật lý sau DATABASE-02 FINAL AUDIT

Trích từ INFORMATION_SCHEMA trên MySQL thử nghiệm 8.4.13 sau khi Flyway áp V1, V2 và V3. Charset schema là `utf8mb4`, collation là `utf8mb4_0900_ai_ci`.

Inventory có **24 bảng nghiệp vụ**, một bảng Flyway, **236 cột**, **43 FK**, **24 CHECK** và **106 index** (gồm PK, UNIQUE và index tự sinh cho FK).

[ERD vật lý](erd-to-be.md) · [Hợp đồng dữ liệu](database-contract.md) · [Đối chiếu và kiểm thử](database-final-audit.md)

Nullable YES với mặc định NULL có thể là mặc định ngầm hoặc khai báo tường minh. Dấu — ở cột mặc định nghĩa là metadata không có default và cột không nullable. Ở cột index, A/D lần lượt là ASC/DESC. Các CHECK giữ biểu thức MySQL chuẩn hóa. Đầu quan hệ bên bảng cha ghi số cha của một dòng con, đầu bên bảng con ghi số con của một dòng cha.

## History Flyway

Các migration đã áp dụng

| Version | Loại | Checksum | Success |
| --- | --- | --- | --- |
| 1 | `SQL` | `33931021` | 1 |
| 2 | `SQL` | `2054242632` | 1 |
| 3 | `SQL` | `-459997647` | 1 |

## apartment_bills

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `apartment_id` | `bigint` | NO | — | — | — / — | — |
| 2 | `bill_id` | `bigint` | YES | `NULL` | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `FKqkh6ngqpqle2ykesd0trfqrjw` | INDEX | BTREE | YES | `apartment_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `FKqkh6ngqpqle2ykesd0trfqrjw` | (`apartment_id`) | `apartments` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |

## apartment_fee_units

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | — | — / — | — |
| 2 | `apartment_price_per_m2` | `bigint` | NO | — | — | — / — | — |
| 3 | `car_parking_fee_by_hour` | `bigint` | NO | — | — | — / — | — |
| 4 | `car_parking_fee_by_month` | `bigint` | NO | — | — | — / — | — |
| 5 | `electricity_fee_per_kwh` | `bigint` | NO | — | — | — / — | — |
| 6 | `motorbike_parking_fee_by_hour` | `bigint` | NO | — | — | — / — | — |
| 7 | `motorbike_parking_fee_by_month` | `bigint` | NO | — | — | — / — | — |
| 8 | `service_fee_per_m2` | `bigint` | NO | — | — | — / — | — |
| 9 | `water_fee_per_m3` | `bigint` | NO | — | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `PRIMARY` | PK | BTREE | YES | `id` A |

## apartment_residents

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `apartment_id` | `bigint` | NO | — | — | — / — | — |
| 2 | `resident_id` | `bigint` | YES | `NULL` | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `FKgv284guyri02pnnubkhadqo1y` | INDEX | BTREE | YES | `apartment_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `FKgv284guyri02pnnubkhadqo1y` | (`apartment_id`) | `apartments` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |

## apartment_rooms

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `apartment_id` | `bigint` | NO | — | — | — / — | — |
| 3 | `room_code` | `varchar(32)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 4 | `kind` | `varchar(40)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `area_m2` | `decimal(10,2)` | YES | `NULL` | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_apartment_rooms_code` | UNIQUE | BTREE | YES | `apartment_id` A, `room_code` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_apartment_rooms_apartment` | (`apartment_id`) | `apartments` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_apartment_rooms_details` | YES | ``((char_length(trim(`room_code`)) > 0) and (char_length(trim(`kind`)) > 0) and ((`area_m2` is null) or (`area_m2` > 0)))`` |

## apartments

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `apartment_number` | `varchar(255)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 3 | `area` | `double` | YES | `NULL` | — | — / — | — |
| 4 | `floor` | `int` | YES | `NULL` | — | — / — | — |
| 5 | `room_number` | `varchar(255)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 6 | `status` | `enum('OCCUPIED','RENT','VACANT')` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 7 | `type` | `enum('KIOT','PENHOUSE','STANDARD')` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `UKqgb67vx6ttbuq684ebtioy3o9` | UNIQUE | BTREE | YES | `apartment_number` A |

## bills

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `amount` | `double` | NO | — | — | — / — | — |
| 3 | `apartment_number` | `varchar(255)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 4 | `bill_type` | `enum('CONTRIBUTION','ELECTRICITY','FIXED_COST','OTHER','SERVICE_COST','WATER')` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `created_at` | `datetime(6)` | YES | `NULL` | — | — / — | — |
| 6 | `description` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 7 | `due_date` | `date` | YES | `NULL` | — | — / — | — |
| 8 | `invoice_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 9 | `last_check_time` | `datetime(6)` | YES | `NULL` | — | — / — | — |
| 10 | `payment_error` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 11 | `payment_reference_code` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 12 | `qr_code_url` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 13 | `status` | `enum('PAID','UNPAID')` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 14 | `transaction_id` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 15 | `household_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 16 | `campaign_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 17 | `obligation` | `varchar(16)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 18 | `calculation_basis` | `varchar(24)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 19 | `quantity` | `int` | YES | `NULL` | — | — / — | — |
| 20 | `area_m2` | `decimal(10,2)` | YES | `NULL` | — | — / — | — |
| 21 | `unit_price_snapshot` | `decimal(15,0)` | YES | `NULL` | — | — / — | — |
| 22 | `amount_due` | `decimal(15,0)` | YES | `NULL` | — | — / — | — |
| 23 | `source_key` | `varchar(128)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 24 | `billing_invoice_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 25 | `updated_at` | `datetime(6)` | YES | `NULL` | `on update CURRENT_TIMESTAMP(6)` | — / — | — |
| 26 | `direct_payment_allowed` | `tinyint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if((`billing_invoice_id` is null),1,0)`` |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_bills_campaign` | INDEX | BTREE | YES | `campaign_id` A, `obligation` A, `calculation_basis` A |
| `fk_bills_invoice_household` | INDEX | BTREE | YES | `billing_invoice_id` A, `household_id` A |
| `ix_bills_household_campaign` | INDEX | BTREE | YES | `household_id` A, `campaign_id` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_bills_campaign_household` | UNIQUE | BTREE | YES | `campaign_id` A, `household_id` A |
| `uq_bills_id_direct` | UNIQUE | BTREE | YES | `id` A, `direct_payment_allowed` A |
| `uq_bills_id_household` | UNIQUE | BTREE | YES | `id` A, `household_id` A |
| `uq_bills_id_obligation` | UNIQUE | BTREE | YES | `id` A, `obligation` A |
| `uq_bills_source` | UNIQUE | BTREE | YES | `source_key` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_bills_campaign` | (`campaign_id`, `obligation`, `calculation_basis`) | `fee_campaigns` (`id`, `obligation`, `calculation_basis`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_bills_household` | (`household_id`) | `households` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_bills_invoice_household` | (`billing_invoice_id`, `household_id`) | `invoices` (`id`, `household_id`) | 0..1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_bills_business_details` | YES | ``(((`household_id` is null) and (`campaign_id` is null) and (`obligation` is null) and (`calculation_basis` is null) and (`quantity` is null) and (`area_m2` is null) and (`unit_price_snapshot` is null) and (`amount_due` is null) and (`source_key` is null)) or ((`household_id` is not null) and (`campaign_id` is not null) and (`obligation` is not null) and (`calculation_basis` is not null) and (`source_key` is not null) and (char_length(trim(`source_key`)) > 0) and (`created_at` is not null) and (`amount` = coalesce(`amount_due`,0)) and (((`obligation` = _utf8mb4\'MANDATORY\') and (`due_date` is not null) and (`amount_due` is not null) and (`amount_due` >= 0)) or ((`obligation` = _utf8mb4\'VOLUNTARY\') and (`amount_due` is null))) and (((`calculation_basis` = _utf8mb4\'AREA\') and (`area_m2` is not null) and (`area_m2` > 0) and (`quantity` is null) and (`unit_price_snapshot` is not null) and (`unit_price_snapshot` >= 0) and (`amount_due` = round((`area_m2` * `unit_price_snapshot`),0))) or ((`calculation_basis` = _utf8mb4\'VEHICLE_COUNT\') and (`area_m2` is null) and (`quantity` is not null) and (`quantity` > 0) and (`unit_price_snapshot` is not null) and (`unit_price_snapshot` >= 0) and (`amount_due` = (`quantity` * `unit_price_snapshot`))) or ((`calculation_basis` in (_utf8mb4\'PROVIDER_AMOUNT\',_utf8mb4\'OPEN_CONTRIBUTION\')) and (`area_m2` is null) and (`quantity` is null) and (`unit_price_snapshot` is null)))))`` |
| `ck_bills_invoice_scope` | YES | ``((`billing_invoice_id` is null) or ((`invoice_id` is null) and (`household_id` is not null) and (`obligation` is not null) and (`obligation` = _utf8mb4\'MANDATORY\')))`` |

## fee_campaigns

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `fee_type_code` | `varchar(32)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 3 | `campaign_code` | `varchar(48)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 4 | `name` | `varchar(160)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `billing_month` | `date` | NO | — | — | — / — | — |
| 6 | `starts_on` | `date` | NO | — | — | — / — | — |
| 7 | `ends_on` | `date` | NO | — | — | — / — | — |
| 8 | `due_date` | `date` | YES | `NULL` | — | — / — | — |
| 9 | `obligation` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 10 | `calculation_basis` | `varchar(24)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 11 | `unit_price` | `decimal(15,0)` | YES | `NULL` | — | — / — | — |
| 12 | `status` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 13 | `monthly_key` | `date` | YES | `NULL` | `STORED GENERATED` | — / — | ``if((`obligation` = _utf8mb4\'MANDATORY\'),`billing_month`,NULL)`` |
| 14 | `description` | `varchar(500)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 15 | `target_amount` | `decimal(15,0)` | YES | `NULL` | — | — / — | — |
| 16 | `created_by_user_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 17 | `created_at` | `datetime(6)` | YES | `CURRENT_TIMESTAMP(6)` | `DEFAULT_GENERATED` | — / — | — |
| 18 | `notified_at` | `datetime(6)` | YES | `NULL` | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_fee_campaigns_creator` | INDEX | BTREE | YES | `created_by_user_id` A |
| `fk_fee_campaigns_type` | INDEX | BTREE | YES | `fee_type_code` A, `obligation` A, `calculation_basis` A |
| `ix_fee_campaigns_month_type` | INDEX | BTREE | YES | `billing_month` A, `fee_type_code` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_fee_campaigns_code` | UNIQUE | BTREE | YES | `campaign_code` A |
| `uq_fee_campaigns_definition` | UNIQUE | BTREE | YES | `id` A, `obligation` A, `calculation_basis` A |
| `uq_fee_campaigns_monthly` | UNIQUE | BTREE | YES | `fee_type_code` A, `monthly_key` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_fee_campaigns_creator` | (`created_by_user_id`) | `users` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_fee_campaigns_type` | (`fee_type_code`, `obligation`, `calculation_basis`) | `fee_types` (`code`, `obligation`, `calculation_basis`) | 1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_fee_campaigns_details` | YES | ``((char_length(trim(`campaign_code`)) > 0) and (dayofmonth(`billing_month`) = 1) and (`ends_on` >= `starts_on`) and ((`due_date` is null) or (`due_date` >= `starts_on`)) and ((`obligation` <> _utf8mb4\'MANDATORY\') or (`due_date` is not null)) and (`status` in (_utf8mb4\'DRAFT\',_utf8mb4\'OPEN\',_utf8mb4\'CLOSED\',_utf8mb4\'CANCELLED\')) and (((`calculation_basis` in (_utf8mb4\'AREA\',_utf8mb4\'VEHICLE_COUNT\')) and (`unit_price` is not null) and (`unit_price` >= 0)) or ((`calculation_basis` in (_utf8mb4\'PROVIDER_AMOUNT\',_utf8mb4\'OPEN_CONTRIBUTION\')) and (`unit_price` is null))))`` |
| `ck_fee_campaigns_notice_time` | YES | ``((`notified_at` is null) or ((`created_at` is not null) and (`notified_at` >= `created_at`)))`` |
| `ck_fee_campaigns_target` | YES | ``((`target_amount` is null) or ((`obligation` = _utf8mb4\'VOLUNTARY\') and (`target_amount` > 0)))`` |

## fee_types

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `code` | `varchar(32)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 2 | `name` | `varchar(120)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 3 | `obligation` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 4 | `calculation_basis` | `varchar(24)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 5 | `description` | `varchar(500)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 6 | `is_active` | `bit(1)` | NO | `b'1'` | — | — / — | — |
| 7 | `created_by_user_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 8 | `created_at` | `datetime(6)` | YES | `CURRENT_TIMESTAMP(6)` | `DEFAULT_GENERATED` | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_fee_types_creator` | INDEX | BTREE | YES | `created_by_user_id` A |
| `PRIMARY` | PK | BTREE | YES | `code` A |
| `uq_fee_types_definition` | UNIQUE | BTREE | YES | `code` A, `obligation` A, `calculation_basis` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_fee_types_creator` | (`created_by_user_id`) | `users` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_fee_types_definition` | YES | ``(((`obligation` = _utf8mb4\'MANDATORY\') and (`calculation_basis` in (_utf8mb4\'AREA\',_utf8mb4\'VEHICLE_COUNT\',_utf8mb4\'PROVIDER_AMOUNT\'))) or ((`obligation` = _utf8mb4\'VOLUNTARY\') and (`calculation_basis` = _utf8mb4\'OPEN_CONTRIBUTION\')))`` |

## flyway_schema_history

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `installed_rank` | `int` | NO | — | — | — / — | — |
| 2 | `version` | `varchar(50)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 3 | `description` | `varchar(200)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 4 | `type` | `varchar(20)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `script` | `varchar(1000)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 6 | `checksum` | `int` | YES | `NULL` | — | — / — | — |
| 7 | `installed_by` | `varchar(100)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 8 | `installed_on` | `timestamp` | NO | `CURRENT_TIMESTAMP` | `DEFAULT_GENERATED` | — / — | — |
| 9 | `execution_time` | `int` | NO | — | — | — / — | — |
| 10 | `success` | `tinyint(1)` | NO | — | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `flyway_schema_history_s_idx` | INDEX | BTREE | YES | `success` A |
| `PRIMARY` | PK | BTREE | YES | `installed_rank` A |

## households

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `apartment_id` | `bigint` | NO | — | — | — / — | — |
| 3 | `household_code` | `varchar(32)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 4 | `start_date` | `date` | NO | — | — | — / — | — |
| 5 | `end_date` | `date` | YES | `NULL` | — | — / — | — |
| 6 | `open_apartment_id` | `bigint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if((`end_date` is null),`apartment_id`,NULL)`` |
| 7 | `contact_phone` | `varchar(32)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `ix_households_apartment_dates` | INDEX | BTREE | YES | `apartment_id` A, `start_date` A, `end_date` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_households_code` | UNIQUE | BTREE | YES | `household_code` A |
| `uq_households_id_apartment` | UNIQUE | BTREE | YES | `id` A, `apartment_id` A |
| `uq_households_open_apartment` | UNIQUE | BTREE | YES | `open_apartment_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_households_apartment` | (`apartment_id`) | `apartments` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_households_details` | YES | ``((char_length(trim(`household_code`)) > 0) and ((`end_date` is null) or (`end_date` > `start_date`)))`` |

## invoices

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `invoice_number` | `varchar(64)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 3 | `household_id` | `bigint` | NO | — | — | — / — | — |
| 4 | `apartment_id` | `bigint` | NO | — | — | — / — | — |
| 5 | `payer_resident_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 6 | `resident_name_snapshot` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 7 | `total_amount` | `decimal(15,0)` | NO | — | — | — / — | — |
| 8 | `description` | `varchar(500)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 9 | `created_at` | `datetime(6)` | NO | — | — | — / — | — |
| 10 | `due_date` | `date` | YES | `NULL` | — | — / — | — |
| 11 | `last_check_time` | `datetime(6)` | YES | `NULL` | — | — / — | — |
| 12 | `payment_reference_code` | `varchar(128)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 13 | `qr_code_url` | `varchar(512)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 14 | `status` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_invoices_household_apartment` | INDEX | BTREE | YES | `household_id` A, `apartment_id` A |
| `fk_invoices_payer` | INDEX | BTREE | YES | `payer_resident_id` A |
| `ix_invoices_apartment_date` | INDEX | BTREE | YES | `apartment_id` A, `created_at` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_invoices_id_household` | UNIQUE | BTREE | YES | `id` A, `household_id` A |
| `uq_invoices_number` | UNIQUE | BTREE | YES | `invoice_number` A |
| `uq_invoices_payment_reference` | UNIQUE | BTREE | YES | `payment_reference_code` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_invoices_apartment` | (`apartment_id`) | `apartments` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_invoices_household_apartment` | (`household_id`, `apartment_id`) | `households` (`id`, `apartment_id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_invoices_payer` | (`payer_resident_id`) | `residents` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_invoices_details` | YES | ``((char_length(trim(`invoice_number`)) > 0) and (`total_amount` >= 0) and (`status` in (_utf8mb4\'DRAFT\',_utf8mb4\'ISSUED\',_utf8mb4\'PAID\',_utf8mb4\'CANCELLED\')) and ((`status` in (_utf8mb4\'DRAFT\',_utf8mb4\'CANCELLED\')) or (`total_amount` > 0)) and ((`payment_reference_code` is null) or (char_length(trim(`payment_reference_code`)) > 0)))`` |

## manual_notification_residents

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `manual_notification_id` | `bigint` | NO | — | — | — / — | — |
| 2 | `resident_id` | `bigint` | NO | — | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `FKgx9g072jivtvbm6uina2753aj` | INDEX | BTREE | YES | `manual_notification_id` A |
| `FKjm8pvh2i6k8wa9a5rggms6kbb` | INDEX | BTREE | YES | `resident_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `FKgx9g072jivtvbm6uina2753aj` | (`manual_notification_id`) | `manual_notifications` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `FKjm8pvh2i6k8wa9a5rggms6kbb` | (`resident_id`) | `residents` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |

## manual_notifications

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `created_at` | `datetime(6)` | NO | — | — | — / — | — |
| 3 | `message` | `varchar(255)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `PRIMARY` | PK | BTREE | YES | `id` A |

## memberships

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `household_id` | `bigint` | NO | — | — | — / — | — |
| 3 | `resident_id` | `bigint` | NO | — | — | — / — | — |
| 4 | `relationship_to_head` | `varchar(40)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `is_head` | `bit(1)` | NO | — | — | — / — | — |
| 6 | `is_primary` | `bit(1)` | NO | — | — | — / — | — |
| 7 | `start_date` | `date` | NO | — | — | — / — | — |
| 8 | `end_date` | `date` | YES | `NULL` | — | — / — | — |
| 9 | `open_primary_resident_id` | `bigint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if(((`end_date` is null) and (`is_primary` = 1)),`resident_id`,NULL)`` |
| 10 | `open_head_household_id` | `bigint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if(((`end_date` is null) and (`is_head` = 1)),`household_id`,NULL)`` |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `ix_memberships_household_dates` | INDEX | BTREE | YES | `household_id` A, `start_date` A, `end_date` A |
| `ix_memberships_resident_dates` | INDEX | BTREE | YES | `resident_id` A, `start_date` A, `end_date` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_memberships_household_resident_start` | UNIQUE | BTREE | YES | `household_id` A, `resident_id` A, `start_date` A |
| `uq_memberships_id_household` | UNIQUE | BTREE | YES | `id` A, `household_id` A |
| `uq_memberships_open_head` | UNIQUE | BTREE | YES | `open_head_household_id` A |
| `uq_memberships_open_primary` | UNIQUE | BTREE | YES | `open_primary_resident_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_memberships_household` | (`household_id`) | `households` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_memberships_resident` | (`resident_id`) | `residents` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_memberships_details` | YES | ``((char_length(trim(`relationship_to_head`)) > 0) and ((`end_date` is null) or (`end_date` > `start_date`)))`` |

## notifications

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `created_at` | `datetime(6)` | NO | — | — | — / — | — |
| 3 | `linkapi` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 4 | `link_header` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `message` | `text` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 6 | `is_read` | `bit(1)` | NO | — | — | — / — | — |
| 7 | `resident_id` | `bigint` | NO | — | — | — / — | — |
| 8 | `bill_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 9 | `read_at` | `datetime(6)` | YES | `NULL` | — | — / — | — |
| 10 | `campaign_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 11 | `title` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 12 | `delivery_status` | `varchar(16)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 13 | `sent_at` | `datetime(6)` | YES | `NULL` | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_notifications_bill` | INDEX | BTREE | YES | `bill_id` A |
| `fk_notifications_campaign` | INDEX | BTREE | YES | `campaign_id` A |
| `FKlaoqwvh0eka70mlkafetbmj3t` | INDEX | BTREE | YES | `resident_id` A |
| `ix_notifications_resident_created` | INDEX | BTREE | YES | `resident_id` A, `created_at` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_notifications_bill` | (`bill_id`) | `bills` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_notifications_campaign` | (`campaign_id`) | `fee_campaigns` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `FKlaoqwvh0eka70mlkafetbmj3t` | (`resident_id`) | `residents` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_notifications_delivery` | YES | ``(((`delivery_status` is null) and (`sent_at` is null)) or ((`delivery_status` is not null) and (((`delivery_status` in (_utf8mb4\'PENDING\',_utf8mb4\'FAILED\')) and (`sent_at` is null)) or ((`delivery_status` = _utf8mb4\'SENT\') and (`sent_at` is not null) and (`sent_at` >= `created_at`)))))`` |
| `ck_notifications_read_at` | YES | ``((`read_at` is null) or ((`is_read` = 1) and (`read_at` >= `created_at`)))`` |

## parking_lots

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `lot_code` | `varchar(50)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 3 | `vehicle_type` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 4 | `status` | `varchar(24)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 5 | `location` | `varchar(100)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_parking_lots_code` | UNIQUE | BTREE | YES | `lot_code` A |
| `uq_parking_lots_id_type` | UNIQUE | BTREE | YES | `id` A, `vehicle_type` A |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_parking_lots_details` | YES | ``((char_length(trim(`lot_code`)) > 0) and (`vehicle_type` in (_utf8mb4\'MOTORBIKE\',_utf8mb4\'CAR\')) and (`status` in (_utf8mb4\'AVAILABLE\',_utf8mb4\'OUT_OF_SERVICE\')))`` |

## parking_rentals

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `parking_lot_id` | `bigint` | NO | — | — | — / — | — |
| 3 | `vehicle_id` | `bigint` | NO | — | — | — / — | — |
| 4 | `household_id` | `bigint` | NO | — | — | — / — | — |
| 5 | `vehicle_type` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 6 | `starts_on` | `date` | NO | — | — | — / — | — |
| 7 | `ends_on` | `date` | YES | `NULL` | — | — / — | — |
| 8 | `status` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 9 | `open_lot_id` | `bigint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if(((`ends_on` is null) and (`status` in (_utf8mb4\'RESERVED\',_utf8mb4\'ACTIVE\'))),`parking_lot_id`,NULL)`` |
| 10 | `open_vehicle_id` | `bigint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if(((`ends_on` is null) and (`status` in (_utf8mb4\'RESERVED\',_utf8mb4\'ACTIVE\'))),`vehicle_id`,NULL)`` |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_parking_rentals_lot_type` | INDEX | BTREE | YES | `parking_lot_id` A, `vehicle_type` A |
| `fk_parking_rentals_vehicle_context` | INDEX | BTREE | YES | `vehicle_id` A, `household_id` A, `vehicle_type` A |
| `ix_parking_rentals_household_dates` | INDEX | BTREE | YES | `household_id` A, `starts_on` A, `ends_on` A |
| `ix_parking_rentals_lot_dates` | INDEX | BTREE | YES | `parking_lot_id` A, `starts_on` A, `ends_on` A |
| `ix_parking_rentals_vehicle_dates` | INDEX | BTREE | YES | `vehicle_id` A, `starts_on` A, `ends_on` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_parking_rentals_open_lot` | UNIQUE | BTREE | YES | `open_lot_id` A |
| `uq_parking_rentals_open_vehicle` | UNIQUE | BTREE | YES | `open_vehicle_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_parking_rentals_household` | (`household_id`) | `households` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_parking_rentals_lot_type` | (`parking_lot_id`, `vehicle_type`) | `parking_lots` (`id`, `vehicle_type`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_parking_rentals_vehicle_context` | (`vehicle_id`, `household_id`, `vehicle_type`) | `vehicles` (`id`, `household_id`, `vehicle_type`) | 1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_parking_rentals_details` | YES | ``((`status` in (_utf8mb4\'RESERVED\',_utf8mb4\'ACTIVE\',_utf8mb4\'ENDED\',_utf8mb4\'CANCELLED\')) and ((`ends_on` is null) or (`ends_on` > `starts_on`)) and ((`status` <> _utf8mb4\'ENDED\') or (`ends_on` is not null)))`` |

## payments

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `bill_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 3 | `recorded_by_user_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 4 | `receipt_number` | `varchar(64)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `method` | `varchar(24)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 6 | `external_reference` | `varchar(128)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 7 | `amount` | `decimal(15,0)` | NO | — | — | — / — | — |
| 8 | `paid_at` | `datetime(6)` | YES | `NULL` | — | — / — | — |
| 9 | `recorded_at` | `datetime(6)` | NO | — | — | — / — | — |
| 10 | `status` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 11 | `invoice_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 12 | `payer_resident_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 13 | `payment_channel` | `varchar(16)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 14 | `provider_code` | `varchar(32)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 15 | `provider_transaction_id` | `varchar(128)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 16 | `idempotency_key` | `varchar(128)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 17 | `note` | `varchar(500)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 18 | `ledger_version` | `smallint` | NO | `3` | — | — / — | — |
| 19 | `direct_target` | `tinyint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if((`bill_id` is null),NULL,1)`` |
| 20 | `direct_obligation` | `varchar(16)` | YES | `NULL` | `STORED GENERATED` | `utf8mb4` / `utf8mb4_0900_bin` | ``if(((`bill_id` is not null) and (`ledger_version` = 3)),_utf8mb4\'VOLUNTARY\',NULL)`` |
| 21 | `successful_invoice_id` | `bigint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if((`status` = _utf8mb4\'PAID\'),`invoice_id`,NULL)`` |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_payments_bill_unbundled` | INDEX | BTREE | YES | `bill_id` A, `direct_target` A |
| `fk_payments_user` | INDEX | BTREE | YES | `recorded_by_user_id` A |
| `fk_payments_voluntary_bill` | INDEX | BTREE | YES | `bill_id` A, `direct_obligation` A |
| `ix_payments_bill_status_date` | INDEX | BTREE | YES | `bill_id` A, `status` A, `paid_at` A |
| `ix_payments_invoice_status` | INDEX | BTREE | YES | `invoice_id` A, `status` A, `paid_at` A |
| `ix_payments_payer_status` | INDEX | BTREE | YES | `payer_resident_id` A, `status` A, `paid_at` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_payments_external` | UNIQUE | BTREE | YES | `method` A, `external_reference` A |
| `uq_payments_idempotency` | UNIQUE | BTREE | YES | `idempotency_key` A |
| `uq_payments_provider_transaction` | UNIQUE | BTREE | YES | `provider_code` A, `provider_transaction_id` A |
| `uq_payments_receipt` | UNIQUE | BTREE | YES | `receipt_number` A |
| `uq_payments_successful_invoice` | UNIQUE | BTREE | YES | `successful_invoice_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_payments_bill` | (`bill_id`) | `bills` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_payments_bill_unbundled` | (`bill_id`, `direct_target`) | `bills` (`id`, `direct_payment_allowed`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_payments_invoice` | (`invoice_id`) | `invoices` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_payments_payer` | (`payer_resident_id`) | `residents` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_payments_user` | (`recorded_by_user_id`) | `users` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_payments_voluntary_bill` | (`bill_id`, `direct_obligation`) | `bills` (`id`, `obligation`) | 0..1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_payments_details` | YES | ``((`amount` > 0) and (char_length(trim(`receipt_number`)) > 0) and ((`external_reference` is null) or (char_length(trim(`external_reference`)) > 0)) and (`method` in (_utf8mb4\'CASH\',_utf8mb4\'BANK_TRANSFER\',_utf8mb4\'OTHER\')) and (((`status` in (_utf8mb4\'PAID\',_utf8mb4\'REFUNDED\')) and (`paid_at` is not null)) or ((`status` in (_utf8mb4\'UNPAID\',_utf8mb4\'FAILED\')) and (`paid_at` is null))))`` |
| `ck_payments_ledger_version` | YES | ``(((`ledger_version` = 2) and (`invoice_id` is null)) or ((`ledger_version` = 3) and (`payer_resident_id` is not null) and (`idempotency_key` is not null) and (char_length(trim(`idempotency_key`)) > 0) and (`payment_channel` is not null) and (((`payment_channel` = _utf8mb4\'CASH\') and (`method` = _utf8mb4\'CASH\')) or ((`payment_channel` in (_utf8mb4\'QR\',_utf8mb4\'TRANSFER\')) and (`method` = _utf8mb4\'BANK_TRANSFER\')) or ((`payment_channel` = _utf8mb4\'OTHER\') and (`method` = _utf8mb4\'OTHER\'))) and ((`payment_channel` <> _utf8mb4\'QR\') or ((`provider_code` is not null) and (char_length(trim(`provider_code`)) > 0) and ((`status` in (_utf8mb4\'UNPAID\',_utf8mb4\'FAILED\')) or (`provider_transaction_id` is not null))))))`` |
| `ck_payments_one_target` | YES | ``((`bill_id` is null) <> (`invoice_id` is null))`` |
| `ck_payments_provider_reference` | YES | ``((`provider_transaction_id` is null) or ((`provider_code` is not null) and (char_length(trim(`provider_code`)) > 0) and (char_length(trim(`provider_transaction_id`)) > 0)))`` |

## residence_events

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `membership_id` | `bigint` | NO | — | — | — / — | — |
| 3 | `recorded_by_user_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 4 | `event_type` | `varchar(24)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 5 | `effective_from` | `date` | NO | — | — | — / — | — |
| 6 | `effective_to` | `date` | YES | `NULL` | — | — / — | — |
| 7 | `note` | `varchar(500)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 8 | `recorded_at` | `datetime(6)` | NO | — | — | — / — | — |
| 9 | `reason` | `text` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 10 | `destination` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_residence_events_user` | INDEX | BTREE | YES | `recorded_by_user_id` A |
| `ix_residence_events_membership_date` | INDEX | BTREE | YES | `membership_id` A, `effective_from` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_residence_events_membership` | (`membership_id`) | `memberships` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_residence_events_user` | (`recorded_by_user_id`) | `users` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_residence_events_type_dates_v3` | YES | ``(((`event_type` in (_utf8mb4\'MOVE_IN\',_utf8mb4\'MOVE_OUT\',_utf8mb4\'RELATIONSHIP_CHANGE\',_utf8mb4\'BIRTH\',_utf8mb4\'DEATH\')) and (`effective_to` is null)) or ((`event_type` in (_utf8mb4\'TEMPORARY_STAY\',_utf8mb4\'TEMPORARY_ABSENCE\')) and (`effective_to` is not null) and (`effective_to` > `effective_from`)) or ((`event_type` = _utf8mb4\'OTHER\') and ((`effective_to` is null) or (`effective_to` > `effective_from`))))`` |

## resident_apartment_numbers

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `resident_id` | `bigint` | NO | — | — | — / — | — |
| 2 | `apartment_number` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `FK7gv3msi69lgc4kyfuxvpj5hf0` | INDEX | BTREE | YES | `resident_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `FK7gv3msi69lgc4kyfuxvpj5hf0` | (`resident_id`) | `residents` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |

## resident_requests

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `request_key` | `varchar(128)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 3 | `resident_id` | `bigint` | NO | — | — | — / — | — |
| 4 | `household_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 5 | `apartment_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 6 | `request_type` | `varchar(24)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 7 | `subject` | `varchar(255)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 8 | `content` | `text` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 9 | `proposed_change` | `json` | YES | `NULL` | — | — / — | — |
| 10 | `status` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 11 | `created_at` | `datetime(6)` | NO | — | — | — / — | — |
| 12 | `reviewed_by_user_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 13 | `reviewed_at` | `datetime(6)` | YES | `NULL` | — | — / — | — |
| 14 | `response` | `text` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_resident_requests_apartment` | INDEX | BTREE | YES | `apartment_id` A |
| `fk_resident_requests_household_apartment` | INDEX | BTREE | YES | `household_id` A, `apartment_id` A |
| `fk_resident_requests_reviewer` | INDEX | BTREE | YES | `reviewed_by_user_id` A |
| `ix_resident_requests_resident_created` | INDEX | BTREE | YES | `resident_id` A, `created_at` A |
| `ix_resident_requests_status_created` | INDEX | BTREE | YES | `status` A, `created_at` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_resident_requests_key` | UNIQUE | BTREE | YES | `request_key` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_resident_requests_apartment` | (`apartment_id`) | `apartments` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_resident_requests_household` | (`household_id`) | `households` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_resident_requests_household_apartment` | (`household_id`, `apartment_id`) | `households` (`id`, `apartment_id`) | 0..1 : 0..N | NO ACTION | NO ACTION |
| `fk_resident_requests_resident` | (`resident_id`) | `residents` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_resident_requests_reviewer` | (`reviewed_by_user_id`) | `users` (`id`) | 0..1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_resident_requests_details` | YES | ``((char_length(trim(`request_key`)) > 0) and (char_length(trim(`subject`)) > 0) and (char_length(trim(`content`)) > 0) and (`request_type` in (_utf8mb4\'UPDATE_INFO\',_utf8mb4\'COMPLAINT\',_utf8mb4\'SUGGESTION\')) and ((`proposed_change` is null) or ((`request_type` = _utf8mb4\'UPDATE_INFO\') and (json_type(`proposed_change`) = _utf8mb4\'OBJECT\'))) and (((`status` = _utf8mb4\'PENDING\') and (`reviewed_at` is null) and (`reviewed_by_user_id` is null) and (`response` is null)) or ((`reviewed_at` is not null) and (`reviewed_at` >= `created_at`) and (`reviewed_by_user_id` is not null) and ((`status` = _utf8mb4\'REJECTED\') or ((`status` = _utf8mb4\'APPROVED\') and (`request_type` = _utf8mb4\'UPDATE_INFO\')) or ((`status` = _utf8mb4\'RESOLVED\') and (`request_type` in (_utf8mb4\'COMPLAINT\',_utf8mb4\'SUGGESTION\')))))))`` |

## residents

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `age` | `bigint` | YES | `NULL` | — | — / — | — |
| 3 | `email` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 4 | `full_name` | `varchar(255)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `gender` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 6 | `phone` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 7 | `role` | `enum('ADMIN','RESIDENT')` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 8 | `status` | `enum('TAMTRU','TAMVANG','THUONGTRU')` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 9 | `birth_date` | `date` | YES | `NULL` | — | — / — | — |
| 10 | `birth_year` | `smallint` | YES | `NULL` | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `UKfdbh184txvda5ox0fabw9lrdt` | UNIQUE | BTREE | YES | `email` A |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_residents_birth_year` | YES | ``((`birth_year` is null) or ((`birth_year` between 1800 and 9999) and ((`birth_date` is null) or (`birth_year` = year(`birth_date`)))))`` |

## users

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `activation` | `bit(1)` | NO | `b'1'` | — | — / — | — |
| 3 | `date_created` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 4 | `name` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 5 | `password` | `varchar(255)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 6 | `resident_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 7 | `role` | `varchar(255)` | YES | `'USER'` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 8 | `created_at` | `datetime(6)` | YES | `CURRENT_TIMESTAMP(6)` | `DEFAULT_GENERATED` | — / — | — |
| 9 | `identity_enforced` | `bit(1)` | NO | `b'1'` | — | — / — | — |
| 10 | `registered_name` | `varchar(255)` | YES | `NULL` | `STORED GENERATED` | `utf8mb4` / `utf8mb4_0900_ai_ci` | ``if((`identity_enforced` = 1),`name`,NULL)`` |
| 11 | `verified_resident_id` | `bigint` | YES | `NULL` | `STORED GENERATED` | — / — | ``if((`identity_enforced` = 1),`resident_id`,NULL)`` |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `ix_users_name` | INDEX | BTREE | YES | `name` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_users_registered_name` | UNIQUE | BTREE | YES | `registered_name` A |
| `uq_users_verified_resident` | UNIQUE | BTREE | YES | `verified_resident_id` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_users_verified_resident` | (`verified_resident_id`) | `residents` (`id`) | 0..1 : 0..1 | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_users_enforced_identity` | YES | ``((`identity_enforced` = 0) or ((`name` is not null) and (char_length(trim(`name`)) > 0) and (`name` = trim(`name`)) and (`password` is not null) and (char_length(trim(`password`)) > 0) and (`role` is not null) and (char_length(trim(`role`)) > 0)))`` |

## utility_charges

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `household_id` | `bigint` | NO | — | — | — / — | — |
| 3 | `fee_type_code` | `varchar(32)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 4 | `billing_month` | `date` | NO | — | — | — / — | — |
| 5 | `provider_name` | `varchar(120)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 6 | `provider_notice_ref` | `varchar(120)` | YES | `NULL` | — | `utf8mb4` / `utf8mb4_0900_ai_ci` | — |
| 7 | `reported_amount` | `decimal(15,0)` | NO | — | — | — / — | — |
| 8 | `received_at` | `datetime(6)` | NO | — | — | — / — | — |
| 9 | `bill_id` | `bigint` | YES | `NULL` | — | — / — | — |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_utility_charges_bill` | INDEX | BTREE | YES | `bill_id` A, `household_id` A |
| `fk_utility_charges_type` | INDEX | BTREE | YES | `fee_type_code` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_utility_charges_bill` | UNIQUE | BTREE | YES | `bill_id` A |
| `uq_utility_charges_month` | UNIQUE | BTREE | YES | `household_id` A, `fee_type_code` A, `billing_month` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_utility_charges_bill` | (`bill_id`, `household_id`) | `bills` (`id`, `household_id`) | 0..1 : 0..1 | NO ACTION | NO ACTION |
| `fk_utility_charges_household` | (`household_id`) | `households` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_utility_charges_type` | (`fee_type_code`) | `fee_types` (`code`) | 1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_utility_charges_details` | YES | ``((`fee_type_code` in (_utf8mb4\'ELECTRICITY\',_utf8mb4\'WATER\',_utf8mb4\'INTERNET\')) and (dayofmonth(`billing_month`) = 1) and (`reported_amount` >= 0) and ((`provider_name` is null) or (char_length(trim(`provider_name`)) > 0)) and ((`provider_notice_ref` is null) or (char_length(trim(`provider_notice_ref`)) > 0)))`` |

## vehicles

`BASE TABLE` · `InnoDB` · `utf8mb4_0900_ai_ci`.

**Cột theo thứ tự vật lý**

| # | Cột | Kiểu | Nullable | Default | Extra | Charset / collation | Generated expression |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `id` | `bigint` | NO | — | `auto_increment` | — / — | — |
| 2 | `household_id` | `bigint` | NO | — | — | — / — | — |
| 3 | `registered_by_membership_id` | `bigint` | YES | `NULL` | — | — / — | — |
| 4 | `license_plate` | `varchar(20)` | NO | — | — | `ascii` / `ascii_bin` | — |
| 5 | `vehicle_type` | `varchar(16)` | NO | — | — | `utf8mb4` / `utf8mb4_0900_bin` | — |
| 6 | `registered_from` | `date` | NO | — | — | — / — | — |
| 7 | `registered_until` | `date` | YES | `NULL` | — | — / — | — |
| 8 | `open_license_plate` | `varchar(20)` | YES | `NULL` | `STORED GENERATED` | `ascii` / `ascii_bin` | ``if((`registered_until` is null),`license_plate`,NULL)`` |

**PK, UNIQUE và index**

| Tên | Loại khóa | Index | Visible | Cột hoặc biểu thức theo thứ tự |
| --- | --- | --- | --- | --- |
| `fk_vehicles_registrant` | INDEX | BTREE | YES | `registered_by_membership_id` A, `household_id` A |
| `ix_vehicles_household_dates` | INDEX | BTREE | YES | `household_id` A, `registered_from` A, `registered_until` A |
| `PRIMARY` | PK | BTREE | YES | `id` A |
| `uq_vehicles_id_household_type` | UNIQUE | BTREE | YES | `id` A, `household_id` A, `vehicle_type` A |
| `uq_vehicles_open_plate` | UNIQUE | BTREE | YES | `open_license_plate` A |
| `uq_vehicles_plate_from` | UNIQUE | BTREE | YES | `license_plate` A, `registered_from` A |

**Khóa ngoại**

| Tên | Cột con | Bảng cha / cột | Cha : Con | ON DELETE | ON UPDATE |
| --- | --- | --- | --- | --- | --- |
| `fk_vehicles_household` | (`household_id`) | `households` (`id`) | 1 : 0..N | NO ACTION | NO ACTION |
| `fk_vehicles_registrant` | (`registered_by_membership_id`, `household_id`) | `memberships` (`id`, `household_id`) | 0..1 : 0..N | NO ACTION | NO ACTION |

**CHECK**

| Tên | Enforced | Biểu thức |
| --- | --- | --- |
| `ck_vehicles_details` | YES | ``((char_length(`license_plate`) >= 5) and (not(regexp_like(`license_plate`,_ascii\'[^A-Z0-9]\',_utf8mb4\'c\'))) and (`vehicle_type` in (_utf8mb4\'MOTORBIKE\',_utf8mb4\'CAR\')) and ((`registered_until` is null) or (`registered_until` > `registered_from`)))`` |

## Đối tượng khác

View 0, trigger 0, routine 0, event 0.

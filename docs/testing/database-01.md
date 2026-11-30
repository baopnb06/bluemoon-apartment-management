# Kiểm thử DATABASE-01

Phạm vi gồm [migration V1](../../Backend/src/main/resources/db/migration/V1__baseline_schema.sql), [ERD AS-IS](../design/erd-as-is.md), khởi động Spring Boot với Flyway rồi Hibernate `validate`, và chuyển schema hiện hữu sang Flyway. Các thay đổi nghiệp vụ trong [ERD TO-BE](../design/erd-to-be.md) thuộc các migration tiếp theo.

## Cách chạy lại

Chuẩn bị MySQL 8.4 thử nghiệm với schema rỗng, schema đối chứng và schema hiện hữu dựng từ bản dump DDL trước Flyway. Tạo một bộ dữ liệu giả trong schema hiện hữu gồm căn hộ, cư dân, tài khoản, hóa đơn và một dòng `apartment_bills`. Dùng tên schema và cổng thử nghiệm trong mọi lệnh. Thực hiện các bước đối chiếu và lệnh Maven Flyway theo [README](../../README.md#đồng-bộ-schema-với-flyway).

Từ `Backend/`, trỏ `DB_URL`, `DB_USERNAME` và `DB_PASSWORD` tới schema đang thử. Dùng `JWT_SECRET` Base64 giải mã được ít nhất 32 byte cho phiên thử nghiệm. Đặt `DEMO_SEED_APARTMENTS=false` và `ADMIN_BOOTSTRAP_ENABLED=false`.

1. Với schema rỗng, chạy `.\mvnw.cmd -B package`. Kiểm tra V1 chạy trước Hibernate, history có đúng một dòng `SQL` thành công có checksum và dữ liệu ban đầu rỗng. Chạy lại `.\mvnw.cmd -B -Dtest=DemoApplicationTests test` hoặc khởi động lại Backend. History và số bản ghi phải giữ nguyên.
2. Với schema hiện hữu, chạy `DemoApplicationTests` trước khi baseline. Startup phải dừng vì schema có bảng và thiếu history. Thử backup/restore bộ dữ liệu giả trên một schema riêng. Áp dụng V1 vào schema đối chứng bằng `flyway:migrate`, rồi so sánh DDL và charset/collation với schema hiện hữu.
3. Ghi checksum dữ liệu giả trước khi chạy `flyway:baseline` version 1. Chạy lại `DemoApplicationTests`, có thể thêm `?sessionVariables=transaction_read_only=1` vào JDBC URL để kiểm tra cấu hình smoke test chỉ đọc. History phải có đúng một dòng `BASELINE` thành công có checksum `NULL`. Checksum dữ liệu phải khớp trước khi baseline, sau khi baseline và sau startup.
4. Trên một schema thử nghiệm đã áp dụng V1 và chưa có căn hộ, bật `DEMO_SEED_APARTMENTS=true`. Khởi động Backend hai lần. Lần đầu phải tạo 50 mã khác nhau từ `A0001` đến `A0050`. Lần sau phải giữ nguyên số bản ghi và checksum.
5. Sau khi hoàn tất đối chiếu, đổi tên `apartments.room_number` trong schema đối chứng. Khởi động lại Backend với schema đó. Hibernate phải dừng vì thiếu cột `room_number`.

```sql
SELECT version, type, checksum, success FROM flyway_schema_history ORDER BY installed_rank;
CHECKSUM TABLE apartments, residents, users, bills, apartment_bills;
SELECT COUNT(*), COUNT(DISTINCT apartment_number), MIN(apartment_number), MAX(apartment_number)
FROM apartments;
```

## Kết quả kiểm thử

Môi trường gồm JDK 17, Spring Boot 3.4.3, Flyway 10.20.1 và MySQL 8.4.13. MySQL thử nghiệm dùng container riêng với `tmpfs`. Từ MySQL chính chỉ đọc metadata và DDL. Ca backup/restore và baseline dùng dữ liệu giả.

| Ca | Kết quả |
|---|---|
| ERD AS-IS, DDL hiện hữu và V1 | Khớp 11 bảng, 63 cột và 6 khóa ngoại. DDL dump đối chứng khớp sau khi bỏ history và bộ đếm `AUTO_INCREMENT`. Hai schema cùng dùng `utf8mb4` và `utf8mb4_0900_ai_ci`. |
| Schema rỗng | Spring Boot áp dụng V1 rồi Hibernate kiểm tra mapping thành công. `mvnw.cmd -B package` chạy 3 test, không lỗi. |
| Khởi động lại schema mới | History giữ đúng một dòng V1 kiểu `SQL`, có checksum và `success=1`. Bảng `apartments` và `users` vẫn rỗng khi tắt seed và bootstrap. |
| Schema hiện hữu trước baseline | Spring Boot từ chối khởi động do schema có bảng và thiếu history. |
| Đối chứng, backup/restore, baseline | `flyway:migrate` và `flyway:baseline` đều thành công. Bản restore có checksum của cả 5 bảng dữ liệu giả khớp bản gốc. |
| Schema hiện hữu sau baseline | `DemoApplicationTests` qua với JDBC chỉ đọc. History có đúng một dòng V1 kiểu `BASELINE` với `success=1` và checksum `NULL`. Checksum của cả 5 bảng dữ liệu giả khớp trước baseline, sau baseline và sau startup. |
| Seed căn hộ | Bật seed tạo 50 mã duy nhất từ `A0001` đến `A0050`. Lần khởi động kế tiếp bỏ qua seed. Số bản ghi và checksum giữ nguyên. |
| Schema lệch mapping | Hibernate dừng startup khi thiếu `apartments.room_number`. |

Flyway 10.20.1 phát cảnh báo MySQL 8.4 mới hơn phiên bản nó đã kiểm chứng. Cảnh báo xuất hiện ở cả Spring Boot và lệnh Maven Flyway.

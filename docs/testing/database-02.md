# Nghiệm thu DATABASE-02

Báo cáo này ghi kết quả ở mốc V2. Xem [FINAL AUDIT](../design/database-final-audit.md) cho schema và bộ test V3 hiện tại.

Môi trường đã chạy gồm Windows PowerShell, JDK 17, Spring Boot 3.4.3, Flyway 10.20.1 và MySQL 8.4.13. Container `bluemoon-db02-verify` dùng `tmpfs` tại `/var/lib/mysql` và cổng loopback riêng. MySQL chính chỉ được đọc metadata và DDL. Mọi INSERT, migration, backup/restore dữ liệu giả và kiểm thử HTTP ghi dữ liệu đều chạy trên container thử nghiệm.

Phạm vi nghiệm thu dựa trên [yêu cầu DATABASE-02](../project/09-database-02.md). Bản PDF đề bài không có trong repo. [ERD](../design/erd-to-be.md) và [hợp đồng dữ liệu](../design/database-contract.md) mô tả cách thực thi và phạm vi từng module.

## Lệnh và cách tái lập

1. Tạo MySQL sandbox như hướng dẫn [README](../../README.md#đồng-bộ-nhánh-và-database-thử-nghiệm). Chuẩn bị credential riêng và `JWT_SECRET` Base64 cho phiên thử. Từ `Backend/`, trỏ `DB_URL` tới schema thử nghiệm. Đặt `DEMO_SEED_APARTMENTS=false`, `DEMO_SEED_BUSINESS=false` và `ADMIN_BOOTSTRAP_ENABLED=false` cho các ca tạo mới và nâng cấp.
2. Với schema rỗng, chạy `.\mvnw.cmd -B package`. Lần chạy đã dùng thêm `-o` và `-Dmaven.repo.local=...` để dùng cache Maven tại máy này. Maven biên dịch Java 17, chạy `DemoApplicationTests`, `BusinessDatabaseTests` và `SensitiveAuthenticationLoggingTests`. Test DB ghi trong giao dịch tự rollback.
3. Với luồng nâng cấp đã có history, trỏ `FLYWAY_URL`, `FLYWAY_USER` và `FLYWAY_PASSWORD` tới một schema thử riêng. Tạo V1, nạp fixture giả rồi ghi lại kết quả SELECT tất cả cột gốc của từng bảng trước khi chạy Backend V2.

   ```powershell
   .\mvnw.cmd -B flyway:migrate '-Dflyway.target=1' '-Dflyway.locations=filesystem:src/main/resources/db/migration'
   Get-Content src/test/resources/db/legacy-v1-fixture.sql |
     docker exec -i bluemoon-db02-verify sh -c 'MYSQL_PWD=$MYSQL_PASSWORD exec mysql -u $MYSQL_USER db02_v1'
   & (Join-Path $env:JAVA_HOME 'bin/java.exe') -jar target/demo-0.0.1-SNAPSHOT.jar --server.address=127.0.0.1 --server.port=0
   ```

4. Với luồng chưa có history, tạo schema riêng từ dump DDL V1, nạp cùng [fixture giả](../../Backend/src/test/resources/db/legacy-v1-fixture.sql) và kiểm tra Backend dừng đúng lỗi. Backup/restore fixture bằng `mysqldump --single-transaction --routines --events --triggers --no-tablespaces --set-gtid-purged=OFF`. Đối chiếu DDL và collation với schema đối chứng đã migrate tới V1, chuẩn hóa bộ đếm `AUTO_INCREMENT` và loại history. Chạy `.\mvnw.cmd -B flyway:baseline '-Dflyway.baselineVersion=1' '-Dflyway.baselineDescription=Verified BlueMoon schema'` trên schema thử đã xác minh. Trỏ Backend tới schema đó để áp V2. So sánh mọi dòng theo danh sách cột gốc V1 sau startup.
5. Với schema demo thử nghiệm thứ ba, bật cả hai seed và bootstrap admin bằng credential thử. Khởi động lần đầu rồi khởi động lại hai lần. Lấy snapshot dòng dữ liệu mỗi lần bằng `mysqldump --no-create-info --skip-comments --skip-extended-insert --skip-lock-tables --skip-add-locks --skip-disable-keys --set-gtid-purged=OFF`. Giữ nguyên chuỗi dump giữa các lần. Sau khi so snapshot, chạy smoke HTTP trên Backend loopback như bên dưới.
6. Để tái lập lỗi xung đột seed, dùng schema V2 riêng, tắt seed căn hộ cũ và bootstrap. Tạo cư dân giả dùng email `db02-head@example.test`, rồi bật seed nghiệp vụ. Startup phải báo xung đột email. Kiểm tra cư dân đã có giữ nguyên và các bảng căn hộ, hộ, phòng vẫn rỗng.

```sql
SELECT version, type, checksum, success FROM flyway_schema_history ORDER BY installed_rank;
SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() ORDER BY table_name;
SELECT table_name, column_name, column_type, is_nullable, extra
FROM information_schema.columns WHERE table_schema = DATABASE() ORDER BY table_name, ordinal_position;
SELECT constraint_type, COUNT(*) FROM information_schema.table_constraints
WHERE constraint_schema = DATABASE() GROUP BY constraint_type;
SELECT table_name, index_name, GROUP_CONCAT(column_name ORDER BY seq_in_index)
FROM information_schema.statistics WHERE table_schema = DATABASE() GROUP BY table_name, index_name;
SELECT SUM(amount_due) FROM bills WHERE obligation = 'MANDATORY';
SELECT b.obligation, SUM(p.amount) FROM bills b JOIN payments p ON p.bill_id = b.id
WHERE p.status = 'PAID' GROUP BY b.obligation;
```

## Bảng trước và sau

| Nhóm | Bảng |
|---|---|
| 11 bảng V1 giữ nguyên | `apartment_bills`, `apartment_fee_units`, `apartment_residents`, `apartments`, `bills`, `manual_notification_residents`, `manual_notifications`, `notifications`, `resident_apartment_numbers`, `residents`, `users` |
| 9 bảng V2 bổ sung | `apartment_rooms`, `households`, `memberships`, `residence_events`, `fee_types`, `fee_campaigns`, `payments`, `vehicles`, `utility_charges` |
| Hạ tầng | `flyway_schema_history` do Flyway quản lý. Sau V2 có 20 bảng nghiệp vụ và một bảng kỹ thuật. |

`information_schema` ghi nhận 23 FK, 11 CHECK và 64 index tính cả PK và index của Flyway. Đã kiểm tra các index UNIQUE ghép, 5 cột hỗ trợ UNIQUE sinh tự động, cột chuyển tiếp nullable và tiền mới `DECIMAL(15,0)`. `bills.amount` vẫn là `DOUBLE`.

## Kết quả thực tế

| Ca nghiệm thu | Kết quả |
|---|---|
| Fresh install, compile, Hibernate validate và Maven | **PASS.** Flyway áp V1 rồi V2, đều `SQL/success=1` có checksum (V1 `33931021`, V2 `2054242632`). Hibernate khởi động và Maven báo 6 test qua. Fresh khi tắt seed có 0 căn hộ, cư dân, user và bill. Danh mục V2 có 8 loại phí. |
| Nâng cấp schema có Flyway V1 | **PASS.** History giữ V1 và áp thêm V2. Mọi dòng của 11 bảng khi chiếu lên cột gốc V1 đều khớp. Fixture bao gồm bill đã thu với số tiền lẻ, khoản legacy âm, username trùng, ID mồ côi, tài khoản admin không gắn cư dân, cấu hình đơn giá và thông báo cũ. Các cột nghiệp vụ chuyển tiếp vẫn NULL. |
| Nâng cấp schema V1 chưa baseline | **PASS.** Startup dừng đúng lỗi thiếu history. DDL và collation khớp V1. Backup/restore giữ nguyên dữ liệu giả. Baseline V1 có loại `BASELINE`, checksum NULL. V2 áp dụng thành công và startup qua Hibernate. So sánh toàn bộ dòng/cột gốc của 11 bảng cho kết quả giống nhau. Chạy lại `.\mvnw.cmd -B test` trên schema đã nâng cấp và cả 6 test đều qua. |
| Constraint và mapping Entity | **PASS.** Test JPA/JDBC xác minh trùng mã căn/phòng, hộ đang mở, chủ hộ, nơi cư trú chính, biển số, đợt thu tháng, bill hộ/đợt, khóa nguồn, biên lai, mã giao dịch và chứng từ. Test FK cư trú/xe, ngày tạm trú, số tiền, ngày giao dịch theo trạng thái, làm tròn snapshot và khả năng tạo nhiều đợt đóng góp cùng tháng. |
| Seed và hai lần khởi động lại | **PASS.** Snapshot dữ liệu giống nhau qua cả ba lần khởi động. Có 51 căn hộ khi bật cả hai seed, 1 hộ mẫu, 4 dòng xe gồm lịch sử, 8 đợt, 8 bill, 3 payment, 3 tiện ích và 1 thông báo phí. Admin bootstrap tạo một user ở lần đầu. Seed và bootstrap không tạo thêm ở hai lần sau. |
| Seed gặp dữ liệu trùng | **PASS.** Email fixture trùng khiến startup báo lỗi và rollback toàn bộ seed nghiệp vụ. Cư dân đã có giữ nguyên. Không có căn hộ, hộ hoặc phòng chèn dở. |
| Đối soát fixture VND | **PASS.** Tổng bắt buộc 3.150.000 đồng, đã thu bắt buộc 740.000 đồng, còn 2.410.000 đồng. Đóng góp thực thu 125.000 đồng được tính riêng và không có số phải thu. |
| Smoke Backend legacy | **PASS.** Login JWT, từ chối admin thiếu token, GET danh sách user/căn hộ/cư dân/bill với quyền admin. Tạo bill legacy với số tiền 1.234,125, đánh dấu đã thu rồi xóa trên sandbox. Khoản thu V2 vẫn nằm ngoài API billing cũ. Test ghi `read_at` khi đánh dấu thông báo đã đọc. |

Flyway 10.20.1 vẫn phát cảnh báo phiên bản MySQL 8.4 mới hơn dải nó đã kiểm chứng. Chưa chạy Frontend, OTP, SMTP, cổng thanh toán hay quy tắc giao dịch của bốn module chưa triển khai. Các mục còn lại gồm kiểm tra kỳ chồng lấn, số tiền thực khi phát hành theo nguồn, thu vượt mức và điều chỉnh chứng từ. Không tự đối soát hoặc backfill dữ liệu nghiệp vụ thật.

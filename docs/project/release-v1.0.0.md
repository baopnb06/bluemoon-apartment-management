# BlueMoon v1.0.0 MVP

Ứng viên bàn giao trên nhánh `release/v1.0.0`, dựa trên `84014f5` và các thay đổi Final QA trong working tree. Tài liệu này ghi kết quả nghiệm thu và phạm vi bàn giao. [Hướng dẫn cài đặt và sử dụng](../../README.md)

## Phạm vi bàn giao

- Ban quản trị quản lý tài khoản và phân quyền, căn hộ, phòng, hộ, nhân khẩu, lịch sử cư trú, yêu cầu và phản ánh.
- Ban quản trị quản lý phương tiện, vị trí đỗ và hợp đồng. Hệ thống tính phí gửi xe theo đăng ký còn hiệu lực tại ngày chốt và phát hành điện, nước, Internet theo số tiền nhà cung cấp.
- Hệ thống lập khoản thu bắt buộc theo đợt hoặc theo căn, nhận đóng góp tự nguyện, lập hóa đơn, ghi nhận tiền mặt hoặc chuyển khoản đã đối soát và hiển thị báo cáo theo kỳ nghĩa vụ hoặc ngày thu. Cư dân dùng tài khoản đã cấp để nhận thông báo trong ứng dụng và tra cứu dữ liệu đúng hộ.

## Thay đổi qua ba vòng Final QA

| Vòng | Thay đổi đáng chú ý |
|---|---|
| 1 | Tích hợp AUTH-05. Khắc phục hộ hiệu lực bị bỏ sót vì trạng thái căn `VACANT`, lỗi 500 khi ghi đóng góp và lỗi danh sách căn hộ legacy khi thiếu loại. |
| 2 | Tính phí xe theo đăng ký hiệu lực dù chưa có hợp đồng. Chuyển màn thanh toán legacy sang cổng V3. Lưu ngày nộp thực tế riêng với thời điểm ghi nhận. |
| 3 | Thêm UC004/Bài 9.2 để Admin phát hành phí cố định hoặc dịch vụ riêng cho một căn. Dùng `BillIssuanceService` và ledger V3, có kiểm thử retry, rollback, quyền theo hộ, thông báo và báo cáo. |

Migration V1–V3 và snapshot chứng từ đã phát hành được giữ nguyên. [Database contract](../design/database-contract.md)

## Kết quả nghiệm thu

| Hạng mục | Kết quả |
|---|---|
| Maven trên MySQL 8.4.13 riêng | **154/154 PASS**, 0 lỗi, 0 bỏ qua. AUTH-05 đạt 16/16 và UC004 đạt 3/3. |
| Chrome dùng production bundle | **36/36 PASS**. Gồm 34 ca hồi quy và hai ca UC004. |
| Luồng HTTP và đối soát SQL | **17/17 nhóm PASS**, 146 request và 33 đối soát SQL. |
| Cài mới và khởi động lại | Flyway V1–V3, Hibernate validate, seed và Admin bootstrap **PASS**. |
| Frontend production build | **PASS**, còn cảnh báo ESLint được ghi trong báo cáo. |

**GO cho bàn giao MVP** quản trị, thu trực tiếp và tra cứu với tài khoản đã cấp. **NO-GO cho nghiệm thu đầy đủ đề bài** trong khi còn giới hạn khoản riêng và các tích hợp chưa được xác minh. [Báo cáo kiểm thử lại](../testing/final-qa-retest.md) · [Ma trận truy vết](../testing/requirements-traceability.md) · [Danh sách lỗi](../testing/final-defect-list.md) · [Kết quả từng ca](../evidence/final-qa-round3/results.json)

## Hạn chế hiện tại

| Hạng mục | Phạm vi đã nghiệm thu và phần còn lại |
|---|---|
| SMTP | **BLOCKED** đối với giao email thật. Bộ kiểm thử OTP dùng mail stub. Đăng ký và khôi phục tự phục vụ cần nghiệm thu gửi và nhận thư. Thông báo trong ứng dụng đã kiểm thử trên DB thật. |
| QR | **BLOCKED** đối với giao dịch và callback của nhà cung cấp thật. MVP dùng thu trực tiếp có đối soát và cổng cư dân hiển thị trạng thái chưa hỗ trợ QR. |
| Khoản phí riêng | V3 áp dụng tối đa một khoản cho mỗi loại, mỗi hộ, mỗi tháng lập. Khoản độc lập thứ hai trong cùng phạm vi nhận HTTP 409. Khoản đã phát hành giữ nguyên snapshot. |
| Các điểm còn mở | Import/Export được kiểm tra mở màn hình, dữ liệu legacy và tìm kiếm. Trao đổi tệp chưa có ca thực thi riêng. Các cảnh báo Flyway, ESLint, điều hướng và log được theo dõi trong danh sách lỗi. |

## Phạm vi file chờ commit

- Khi rà soát, danh sách dự kiến có 132 đường dẫn, gồm 47 file hiện có thay đổi, 4 file legacy được gỡ và 81 file mới. Chưa có file staged. Đối chiếu danh sách chi tiết bằng `git status --short --untracked-files=all` và `git diff --name-status HEAD`.
- Mã nguồn và kiểm thử từ ba vòng Final QA nằm ở `Backend/src/` và `FrontEnd/src/`, gồm phần gỡ bốn file của màn thanh toán legacy. Tài liệu bàn giao nằm ở `README.md`, `docs/project/`, `docs/assignments/`, `docs/design/` và `docs/testing/`. Bộ kết quả và ảnh nằm ở `docs/evidence/` và `docs/testing/evidence/`.
- `mysql/.env`, `Backend/.env.local` và `FrontEnd/.env` được Git bỏ qua. Các file `.env.example` đã theo dõi chỉ chứa cấu hình mẫu và để trống giá trị bí mật. Giữ file môi trường thật, dump/backup, log, cache và thư mục sandbox ngoài nội dung bàn giao.
- Đã rà các file dự kiến và 68 ảnh QA bằng OCR, đối chiếu ảnh có trường nhạy cảm với dữ liệu fixture, chữ gợi ý giao diện và metadata ảnh. Chưa phát hiện credential thật hoặc dữ liệu nhận dạng cư dân thật trong phạm vi rà. Các cảnh báo liên quan đến lịch sử Git vẫn được ghi ở QA-11. [QA-11](../testing/final-defect-list.md)

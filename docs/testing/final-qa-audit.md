# BlueMoon — Final QA Audit v1.0.0

**Quyết định phát hành đề xuất: NO-GO.** Căn đang có hộ hiệu lực có thể bị bỏ khỏi đợt phí bắt buộc, một khoản đóng góp dương hợp lệ bị lỗi khi ghi ledger, và danh sách căn hộ legacy trả 500 khi có căn thiếu loại. Maven đạt **129/129 ca**. Chrome đạt **27/29 ca**. SMTP và QR thật **BLOCKED**. [Ma trận truy vết](requirements-traceability.md) · [Danh sách lỗi](final-defect-list.md)

## Phạm vi và môi trường

- Ngày 09/12/2026. Ban đầu working tree sạch trên `main` ở `3b12bc4`. `git fetch origin` nhận 19 commit mới, `git pull --ff-only origin main` cập nhật thành công. `main`, `origin/main` và nhánh local mới `release/v1.0.0` cùng SHA `84014f5364ee28415c86f106c63d219a4453da3b`. Không phát sinh conflict. AUTH-05 có commit test riêng `55514cc` trên `origin/test/auth-05-security` ngoài HEAD.
- Đã đối chiếu đề bài PDF gốc local, database contract V3, các tài liệu phân công, nghiệp vụ module và 24 báo cáo/kế hoạch trong `docs/testing/` ở HEAD. Kiểm tra source controller/service/entity/repository, route/menu và test liên quan AUTH-01–05, RES-01–05, FEE-01–06, VEH-01–03 và UTL-01. Kết quả ở đây lấy từ các lần chạy mới. [PDF gốc](../project/Tai%20lieu%20bai%20tap%20%282%29.pdf) · [Phân công AUTH](../assignments/13-phan-cong-khoi-auth.md) · [Phân công RES](../assignments/hoang-anh-resident.md) · [Phân công FEE](../assignments/hieu-fee-payment.md) · [Database contract](../design/database-contract.md)
- Docker daemon không chạy. Dùng MySQL Community Server 8.4.13 native, bind `127.0.0.1:33391`, datadir mới trong `.tmp/final-qa/mysql-data`. Schema `bm_final_tests` dành cho Maven, `bm_final_live` cho vòng đầu, `bm_final_accept` cho nghiệm thu HTTP và Chrome. JVM Temurin 17.0.18, Maven 3.9.13, Node 22.17.0, Chrome 158.0.8127.108 headless. Spring Boot đóng gói ở cổng 19090, frontend production ở origin `http://localhost:3000`.
- Fixture dùng dữ liệu giả. Hai tài khoản cư dân dùng trong HTTP/Chrome được gắn với hai hồ sơ tạo qua API bằng fixture SQL trên sandbox. Cơ chế đăng ký/xác minh tài khoản được kiểm tra riêng qua bộ test mail stub. Frontend smoke sử dụng ứng dụng thật và API thật. Việc nhập liệu xuyên suốt các luồng A–F được thực hiện qua HTTP và đối soát SQL.

## Số ca đã chạy

| Kiểm tra | Kết quả |
| --- | --- |
| Backend `mvn.cmd -o -B verify` | **129/129 PASS**, 31 lớp test, 0 failure, 0 error, 0 skipped, build và đóng gói thành công. Dùng Maven local cache của workspace. |
| Frontend `npm.cmd run build` | **PASS**, có cảnh báo ESLint. Đặt `REACT_APP_API_BASE_URL=http://localhost:19090` và `BUILD_PATH=../.tmp/final-qa-build`. |
| Chrome production build | **27 PASS / 2 FAIL** trên 29 ca. Gồm 12 menu Admin, 5 menu cư dân, 5 màn Auth, hai lần login, guard, logout và đo polling. Hai lỗi là API danh sách căn hộ legacy 500 và 47 lần gọi thông báo trong 2 giây trên một tab đứng yên. |
| HTTP và SQL trực tiếp | **110 request HTTP và 25 đối soát SQL** trong ba lượt kiểm thử có ghi số liệu. Bốn request sai kỳ vọng tập trung ở ledger đóng góp, lần thu trùng với khóa mới và endpoint thanh toán cư dân. Ca tiền xe không đủ điều kiện đề bài và khoản AREA bị bỏ sót được xác nhận bằng dữ liệu/preview dù HTTP trả 200. Đếm riêng với Maven và Chrome. |
| SMTP và QR thật | **2 hạng mục BLOCKED**. Test mail stub xác nhận logic OTP, hồ sơ và reset. Giao dịch tài chính thành công trong audit dùng tiền mặt. |

## Kết quả A–F

| Luồng | Kết quả nghiệm thu | Dữ liệu MySQL và retry |
| --- | --- | --- |
| A · Căn → hộ → cư dân → xác minh | **PARTIAL.** HTTP tạo căn, phòng, hộ và thêm cư dân. Quy tắc V3 yêu cầu có hồ sơ chủ hộ trước khi tạo hộ. Suite `ResAuth02IntegrationTests` và `ResidentRegistrationHttpTests` xác minh liên kết tài khoản bằng mail stub. Xác minh qua SMTP thật **BLOCKED**. | Hai hộ QA, mỗi hộ hai membership và một chủ hộ, căn A có một phòng, tạo hộ xung đột trả 409. Test đăng ký đối chiếu khóa identity V3. |
| B · Xe → thuê → tính → phát hành | **PARTIAL.** Tạo xe, vị trí, kích hoạt hợp đồng và phát hành qua endpoint tháng thành công. Xe đăng ký chưa thuê bị bỏ khỏi diện thu theo PDF trang 8. | Hộ A một hợp đồng `ACTIVE`, một bill xe máy 70.000 ₫ sau hai lần phát hành. Hộ B một xe đăng ký hợp lệ và 0 hợp đồng, không có trong preview. |
| C · Điện, nước, Internet → phát hành | **PASS.** Nhập từng chứng từ, gọi phát hành hai lần mỗi loại và mở thống kê. | Mỗi chứng từ có đúng một bill liên kết. Điện 123.456 ₫, nước 45.000 ₫, Internet 180.000 ₫, tổng 348.456 ₫. |
| D · Đợt thu → bill → invoice → thanh toán → thông báo → thống kê | **FAIL ở đường tạo hộ mặc định.** Hộ hiệu lực ở căn còn `VACANT` bị bỏ khỏi phí dịch vụ/quản lý. Sau khi đặt trạng thái căn A thành `OCCUPIED` qua API Admin, chạy lại preview và xác nhận toàn bộ phần còn lại thành công. | Hai bill AREA 640.000 ₫ và 560.000 ₫, invoice 1.200.000 ₫, hai bill và invoice cùng `PAID`, một payment 1.200.000 ₫. Hai thông báo bill cho chủ hộ, một đã đọc. Retry tạo invoice trả cùng ID, 4 replay thanh toán song song cùng khóa vẫn một ledger. |
| E · Đợt đóng góp → thêm hộ → ghi đóng góp → thống kê | **FAIL.** Thêm lại hộ không trùng. Ghi nhận 35.000 ₫ trả 500 ở hai lần thử. Trang thống kê đóng góp trả 0 cho campaign QA. | Một bill tự nguyện, `amount_due=NULL`, `amount=0`, trạng thái `UNPAID`, 0 payment. |
| F · Cư dân gửi thay đổi → Admin xử lý → cư dân xem | **PASS.** Resident gửi yêu cầu đổi số điện thoại, Admin duyệt, resident xem kết quả. Hộ khác nhận 403, duyệt lại nhận 409. | Bản ghi yêu cầu giữ người duyệt, thời điểm duyệt, ngữ cảnh hộ, trạng thái `APPROVED` và cập nhật đúng hồ sơ. |

Đối chiếu riêng tài chính hộ A tháng 12/2026 sau khi hoàn tất D. API và SQL khớp **1.548.456 ₫ phải thu**, **1.200.000 ₫ thực thu** và **348.456 ₫ công nợ**. Tiền gửi xe thuộc kỳ 01/2027. Báo cáo mặc định trong ảnh Admin gồm tất cả kỳ và dữ liệu demo. [Báo cáo Admin](../evidence/final-qa/admin-fee-statistics.png) · [Thông báo cư dân](../evidence/final-qa/user-billing.png)

## Kiểm tra kỹ thuật

| Hạng mục | Bằng chứng |
| --- | --- |
| Flyway và Hibernate | V1, V2, V3 đều `SQL` và `success=1`, checksum lần lượt `33931021`, `2054242632`, `-459997647`. Có 24 bảng nghiệp vụ và bảng history. Hibernate khởi tạo entity manager với `ddl-auto=validate`. Diff migration với mốc freeze `dc79240` rỗng. |
| Seed và bootstrap | Fresh acceptance có 50 căn seed cơ bản và một căn demo, 10 fee type gồm hai loại từ demo, một Admin với hash BCrypt. Đăng nhập Admin thành công. Sau khi chạy các luồng và khởi động lại cùng cấu hình, MySQL giữ nguyên 53 căn, 10 fee type, một Admin bootstrap, một căn demo, bảy payment, ba yêu cầu và ba migration history. Startup xác nhận seed đã có và bỏ qua tạo lại Admin. |
| HTTP 400/401/403/404/409 | Lần lượt thấy ở payload login thiếu dữ liệu, sai credential/JWT cũ, role hoặc hộ không hợp lệ, ID hộ không tồn tại và hộ chồng lấn hoặc duyệt lại. |
| HTTP 500 | Ghi tiền tự nguyện, thử ghi hóa đơn đã tất toán bằng khóa mới và danh sách căn hộ legacy khi có `type=NULL`. Xác nhận lỗi căn hộ qua Chrome và HTTP độc lập. |
| Quyền chéo hộ | Cư dân hộ B nhận 403 khi đọc bill, invoice, payment, yêu cầu hoặc đánh dấu thông báo của A. Kiểm thử tự động còn kiểm tra phạm vi dữ liệu khi membership thay đổi. User mở URL Admin bị chuyển về trang cư dân. |
| Secret và log | Quét file Git theo mẫu khóa/private key/provider token, kiểm tra lịch sử cấu hình và marker trên log audit. Không thấy marker mật khẩu hay JWT trong log đã quét. Hai literal mật khẩu ngắn lịch sử trong file mẫu được báo ở QA-11. Kiểm tra này dựa trên heuristic và log ca đã chạy. |
| README và cài mới | Có đầy đủ yêu cầu công cụ, env template, thiết lập MySQL, migration, bootstrap, chạy frontend và DB sandbox. Phần thu V3 ở mục smoke vẫn mang mô tả trước tích hợp. Khởi động theo luồng native tương đương do Docker daemon không chạy. |

## Ảnh Chrome

| Admin | Cư dân |
| --- | --- |
| [Căn hộ V3](../evidence/final-qa/admin-apartment.png) · [Danh sách legacy](../evidence/final-qa/admin-apartment-legacy.png) · [Hộ](../evidence/final-qa/admin-households.png) · [Nhân khẩu](../evidence/final-qa/admin-residents.png) | [Yêu cầu đã duyệt](../evidence/final-qa/user-requests.png) |
| [Xe](../evidence/final-qa/admin-vehicles.png) · [Đỗ xe](../evidence/final-qa/admin-parking.png) · [Tiện ích](../evidence/final-qa/admin-utilities.png) | [Cổng thu và thông báo V3](../evidence/final-qa/user-billing.png) |
| [Đợt thu](../evidence/final-qa/admin-fee-campaigns.png) · [Bill/hóa đơn](../evidence/final-qa/admin-bill.png) · [Thống kê](../evidence/final-qa/admin-fee-statistics.png) | [Thanh toán legacy](../evidence/final-qa/user-payment.png) |

Kết quả bàn giao gồm ba báo cáo Markdown và 13 ảnh Chrome. Mã nghiệp vụ, migration V3, database chính và stash giữ nguyên. Không commit, push, merge hoặc tạo release.

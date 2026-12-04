# UTL-01 — Quản lý điện, nước và Internet

## 1. Thông tin nhiệm vụ

- Owner: Leader. Parent: Epic #4. Sprint 2. P0. 5 SP. Deadline đề xuất: 06/12/2026.
- Branch: `feature/utl-01-utilities`, dựa trên VEH-03 đã commit. VEH-03 chưa merge: PR UTL-01 phụ thuộc VEH-03 nếu dùng stacked branch.
- Phụ thuộc: database V3, dữ liệu hộ gia đình RES-01 và BillIssuanceService FEE-01.
- Mục tiêu: tiếp nhận chi phí theo thông báo nhà cung cấp, quản lý và xem trước khoản thu, phát hành qua service chung khi sẵn sàng.

## 2. Phạm vi và nguồn dữ liệu

Sử dụng `utility_charges` và Entity/Repository hiện có; đối chiếu DDL V3, database-contract.md và source trước khi code. Các trường nghiệp vụ dự kiến: household_id, fee_type_code (ELECTRICITY/WATER/INTERNET), billing_month, provider_name, provider_notice_ref, reported_amount, received_at, bill_id. Không tạo bảng, sửa migration hay tự thêm mã phí. Không yêu cầu tự tính tiền từ chỉ số công tơ: số tiền theo thông báo nhà cung cấp.

## 3. Quy tắc nghiệp vụ

- Tháng dạng YYYY-MM tại API, ngày đầu tháng khi lưu; timezone Asia/Ho_Chi_Minh. Tiền dùng BigDecimal, nguyên VND, không âm, kiểm tra precision/scale theo DDL.
- Mỗi hộ + loại phí + tháng chỉ một bản ghi. Kiểm tra hộ tồn tại, kỳ hợp lệ và chính sách xác định hộ chịu phí đã thống nhất. Không tự gán phí hộ cũ cho hộ mới khi chuyển hộ.
- Lưu tên nhà cung cấp, mã thông báo, thời điểm tiếp nhận theo hợp đồng dữ liệu. Không lưu bí mật hoặc dữ liệu thật trong fixture.
- Cho phép sửa số tiền/thông tin thông báo trước khi phát hành; sau khi đã liên kết bill thì không ghi đè hoặc xóa. Chính sách điều chỉnh/hủy sau phát hành phải thống nhất với Hiếu; chưa có thì chặn rõ ràng.
- Không tự gộp nhiều thông báo trong một kỳ nếu chưa thống nhất quy tắc; báo trùng và cho sửa bản nháp hợp lệ.
- Trạng thái phát hành/thanh toán suy ra từ bill/payment tương ứng; không tạo trạng thái độc lập hoặc coi khoản 0 đồng là đã thanh toán.
- Chống trùng đồng thời bằng transaction, constraint và kiểm tra idempotency. Đối chiếu thứ tự lock với FEE-01, RES-01; không tự sửa module khác.

## 4. API và UI đề xuất

Đối chiếu convention thực tế; API admin-only, không trả Entity trực tiếp. Ví dụ GET/POST /api/admin/utilities, GET/PUT /api/admin/utilities/{id}, GET /api/admin/utilities/summary?month=YYYY-MM. Endpoint phát hành chỉ hoạt động khi tích hợp thật. Giữ ID BIGINT chính xác trong JS theo convention VEH-01. Validation và mã lỗi thống nhất; lỗi trùng hoặc đã phát hành trả conflict theo convention hiện tại.

UI đề xuất /admin/utilities: chọn tháng, hộ, loại phí; danh sách phân trang; thêm/chỉnh sửa thông báo; chi tiết; tổng số tiền theo loại và hộ; trạng thái chưa phát hành/đã phát hành và thanh toán nếu có dữ liệu xác thực. Loading, empty, validation, error, success. Giữ nguyên routes và menu các module khác. Không cung cấp nút xóa cứng dữ liệu đã phát hành.

## 5. Tích hợp FEE-01

Hiếu sở hữu BillIssuanceService. Xác minh chữ ký, mã phí, campaign, snapshot, source key, idempotency và notification từ code thật. Mỗi utility charge phát hành tối đa một bill tương ứng đúng hộ, kỳ, loại phí và số tiền. Việc phát hành và gắn bill_id phải nhất quán trong cùng transaction hoặc cơ chế đã thống nhất, không để bill mồ côi; retry cùng dữ liệu không tạo thêm bill, dữ liệu khác phải báo conflict. Không tự tạo invoice/payment hoặc ghi bills trực tiếp. Không merge branch Hiếu chưa review chỉ để lấy service.

Nếu FEE-01 chưa có trên nhánh: hoàn thiện CRUD, summary và UI; khóa phát hành, hiển thị lý do, không giả lập thành công. Giữ Issue In Progress/blocked cho tới khi tích hợp và kiểm thử thật.

## 6. Kiểm thử và nghiệm thu

- CRUD trước phát hành, tìm kiếm/lọc/phân trang, tổng tiền từng loại và hộ.
- Hộ không tồn tại, kỳ sai, loại sai, tiền âm/phân số/vượt giới hạn, ID không hợp lệ.
- Trùng hộ/loại/tháng; hai request đồng thời; khác loại hoặc khác tháng hợp lệ.
- Chuyển hộ trong kỳ và hồ sơ lịch sử; không gán lại tùy tiện.
- Không sửa/xóa khoản đã phát hành; kiểm tra quyền admin và cư dân.
- Khi tích hợp: số tiền bill đúng, bill_id đúng hộ, retry không trùng, rollback khi lỗi, notification theo service chung, không double count thống kê.
- MySQL 8.4 riêng, toàn bộ Maven test và regression VEH-01/02/03, frontend production build, Chrome smoke. Không reset DB chính.
- Báo cáo `docs/testing/utl-01.md`: môi trường, lệnh tái hiện, kết quả thực tế, bằng chứng HTTP/UI/SQL, danh sách file, blocker; phân biệt test chưa chạy với PASS.

## 7. Prompt Coding Agent

Triển khai UTL-01 theo tài liệu này. Đọc docs/design/database-contract.md, docs/assignments/team-integration-contract.md, docs/assignments/hieu-fee-payment.md và code hiện tại. Giữ nguyên các thay đổi VEH-01/02/03 và AUTH/RES/FEE đã có. Hoàn thiện Backend + Frontend + kiểm thử; không đổi schema, không sửa migration, không ghi trực tiếp bills, không reset DB chính. Nếu FEE-01 chưa sẵn sàng, khóa phát hành và ghi rõ blocker. Tạo báo cáo docs/testing/utl-01.md. Không tạo branch, commit, push, merge hoặc xóa stash.

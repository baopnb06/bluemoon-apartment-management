# UTL-01 — Kiểm thử quản lý điện, nước và Internet

Baseline kiểm thử ngày 03/12/2026 trên nhánh `feature/utl-01-utilities`, HEAD `93ab51a`. Kết quả baseline bên dưới phản ánh phiên bản CRUD ngày 03/12.

## Cập nhật INT-01 ngày 04/12/2026

Admin có thể chọn các bản nháp điện, nước và Internet có đợt thu `PROVIDER_AMOUNT` đang mở, sau đó xác nhận phát hành. Backend lấy tiền từ `reported_amount` và dùng `BillIssuanceService` để tạo bill và ghi `bill_id` trong cùng transaction. Giao diện hiển thị liên kết bill đã lưu và chuyển chứng từ sang chỉ xem. Chi tiết API, kết quả HTTP, Chrome, retry và rollback ở [INT-01](int-01.md).

Chrome phát hành điện và Internet, đồng thời hiển thị chứng từ nước bị từ chối khi số tiền đã đổi sau lúc mở xác nhận. Sau khi tải lại và xác nhận, chứng từ nước phát hành thành công. MySQL 8.4.13 đối chiếu 3 liên kết `bill_id`, tổng **529.000 VND** và không có dòng lệch số tiền nhà cung cấp.

## Phạm vi triển khai

- Màn hình `/admin/utilities` dùng thông báo nhà cung cấp. Admin xem, thêm, sửa và xác nhận xóa bản nháp. Có tìm theo mã hộ, mã căn, nhà cung cấp hoặc mã thông báo, lọc theo tháng, hộ, loại phí, trạng thái phát hành và phân trang. Tổng tiền theo loại và hộ dùng toàn bộ kết quả khớp bộ lọc. Màn hình có trạng thái tải, lỗi, thử lại, không có kết quả và lưu thành công.
- API dùng `utility_charges`, `UtilityCharge` và repository hiện có. Trường tháng lưu ngày đầu tháng. Thời điểm nhận thông báo là giờ Việt Nam, chính xác đến microgiây theo `DATETIME(6)`. Tên nhà cung cấp và mã thông báo bắt buộc khi nhập mới hoặc sửa. Dữ liệu cũ thiếu hai trường vẫn xem được.
- Thông báo xác định hộ chịu phí. Hộ được chọn phải có khoảng hiệu lực giao với tháng. Khi chuyển hộ giữa kỳ, cả hai hộ có thể đủ điều kiện cho thông báo riêng. Hệ thống giữ nguyên hộ, tháng và loại phí sau khi tạo, và dùng mã hộ để phân biệt hai hộ cùng căn.
- Tiền nguyên VND từ 0 đến 999.999.999.999.999 cho mỗi khoản. Java dùng `BigDecimal`, MySQL dùng `DECIMAL(15,0)`, API gửi tiền và ID dưới dạng chuỗi để giữ độ chính xác ở trình duyệt.
- Khóa duy nhất `uq_utility_charges_month` quyết định kết quả khi các yêu cầu tạo cùng hộ, loại và tháng chạy đồng thời. Yêu cầu trùng nhận HTTP 409. Khi sửa hoặc xóa, service khóa dòng và kiểm tra `bill_id` trong giao dịch. Bản ghi đã liên kết khoản thu nhận HTTP 409 và có giao diện chỉ xem.

| API quản trị | Hành vi |
|---|---|
| `GET /api/admin/utilities` | Danh sách, gồm `month`, `householdId`, `feeTypeCode`, `issued`, `q`, `page`, `size`. |
| `GET /api/admin/utilities/summary` | Tổng tiền, số khoản, số hộ, tổng theo loại và hộ. Dùng các bộ lọc của danh sách. |
| `GET /api/admin/utilities/households` | Hộ và căn hộ, hỗ trợ lọc theo tháng hiệu lực. |
| `POST /api/admin/utilities` | Tạo và trả HTTP 201 với `Location`. |
| `GET /api/admin/utilities/{id}` | Chi tiết bản nháp hoặc khoản đã phát hành. |
| `PUT /api/admin/utilities/{id}` | Sửa nhà cung cấp, mã thông báo, số tiền và thời điểm nhận của bản nháp. |
| `DELETE /api/admin/utilities/{id}` | Xóa bản nháp và trả HTTP 204. |

## Kết quả kiểm thử

Windows, JDK 17, Node.js 22.17.0 và MySQL Community Server 8.4.13 từ gói ZIP 8.4.13.1. MySQL chạy riêng tại `127.0.0.1:3396`, schema `utl01_qa`, data directory riêng và chỉ dùng dữ liệu giả lập. Flyway áp dụng V1–V3 thành công. [Bản phân phối MySQL 8.4](https://dev.mysql.com/downloads/mysql/8.4.html)

| Kiểm thử | Kết quả |
|---|---|
| Toàn bộ Maven `package` | **PASS**. 64 test, 0 thất bại, 0 lỗi, 0 bỏ qua. Trong đó có 7 test UTL-01, 7 VEH-01, 8 VEH-02 và 5 VEH-03. |
| CRUD, tháng, thời điểm nhận, ID và độ chính xác | **PASS**. Tạo 201, đọc/sửa 200, xóa nháp 204, đọc lại 404. Tiền 999.999.999.999.999 VND đi qua HTTP dưới dạng chuỗi, tháng lưu ngày đầu và thời gian giữ 6 chữ số phần giây. Sửa nháp giữ khóa nghiệp vụ và không thay `bill_id`. |
| Validation và phân quyền | **PASS**. Tháng hoặc loại sai, ID sai, tiền âm/lẻ/vượt giới hạn, thiếu thông tin và thời điểm có offset nhận 400. Hộ không tồn tại nhận 404. Khách và cư dân nhận 403 khi đọc, cư dân cũng nhận 403 khi thao tác ghi. |
| Trùng và cạnh tranh | **PASS**. Hai POST đồng thời nhận một 201 và một 409, MySQL giữ đúng một dòng và giữ nguyên số tiền của yêu cầu thành công. Gửi lại cùng khóa nhận 409. Loại hoặc tháng khác tạo được. |
| Hộ chuyển giữa tháng | **PASS**. Hai hộ ở cùng căn trong các phần khác nhau của tháng giữ chứng từ riêng. Hộ đã kết thúc hiệu lực bị từ chối khi chọn tháng sau. |
| Bảo vệ khoản đã phát hành | **PASS**. Fixture kiểm thử mô phỏng một liên kết bill V3 có sẵn. Đọc hiển thị đã phát hành, sửa và xóa đều 409. Chứng từ và số tiền snapshot của bill giữ nguyên. |
| Tìm kiếm, lọc, phân trang và tổng tiền | **PASS**. Thống kê cộng trên toàn bộ bản ghi khớp bộ lọc. Fixture ba khoản có tổng chính xác 1.000.000.000.382.999 VND. Lọc một hộ cho tổng 48.000 VND. |
| Frontend production build | **PASS**. `npm.cmd run build` thành công cho bản cấu hình mặc định và bản trỏ Backend QA. ESLint còn cảnh báo có sẵn ngoài mã UTL-01. |
| Chrome headless | **PASS**. Đăng nhập qua API thật, mở trực tiếp `/admin/utilities`, xem tổng theo hộ, chuyển trang, tìm/lọc, tạo 201, nhận lỗi trùng 409, sửa 200 và xóa nháp 204. UI hiển thị chính xác 999.999.999.999.999 VND. Sau khi xóa, bộ lọc của chứng từ vừa xóa trả về rỗng. Nút phát hành hiển thị lý do khóa. |
| Hồi quy Chrome VEH | **PASS**. `/admin/vehicles`, các tab vị trí và hợp đồng tại `/admin/parking`, và preview phí gửi xe trả HTTP 200. Kỳ mẫu phí xe hiển thị 21 hộ, 22 xe và 2.670.000 VND. |
| Phát hành thật, thông báo và retry phát hành | **Chờ FEE-01**. Chưa chạy vì service phát hành chưa có trên nhánh. |

## Bằng chứng HTTP, giao diện và MySQL

Chrome dùng bản production build với Backend QA trên `127.0.0.1:9196`. Sau khi tạo, bộ dữ liệu có 21 khoản và danh sách chuyển được sang trang 2. Sau khi sửa và xóa khoản nháp vừa tạo, chỉ còn 20 chứng từ giả lập ban đầu. Tổng theo API trùng với `COUNT(*)` và `SUM(reported_amount)` từ MySQL.

```text
GET /api/admin/utilities/summary?month=2025-06
HTTP 200
householdCount=20, chargeCount=20, totalAmount="210000", issuance.enabled=false

MySQL 8.4.13 | Flyway 1, 2, 3 = success
Type         Rows   SUM(reported_amount)   COUNT(bill_id)
ELECTRICITY     7                  70000                0
WATER           7                  77000                0
INTERNET        6                  63000                0
bills before browser=0, after browser=0
```

## Trạng thái tại bản CRUD ngày 03/12 và giới hạn của dữ liệu nguồn

- `BillIssuanceService.issueBill(IssueBillCommand)` có tại `b81786a` trên `origin/feature/7-fee-campaigns`. Commit đó chưa là tổ tiên của HEAD. Nhánh hiện tại thiếu service phát hành V3. Nút phát hành bị vô hiệu hóa, API thống kê trả lý do, và luồng UTL-01 không tạo bill.
- Điểm nối sau khi có FEE-01 là `utilityChargeId`, hộ, mã phí, tháng, đợt thu `PROVIDER_AMOUNT`, `reportedAmount` và `sourceKey` ổn định. Cần dùng service chung để kiểm tra và gắn bill cùng giao dịch, rồi xác minh retry, rollback, cạnh tranh và thông báo trước khi mở phát hành.
- Trạng thái hiển thị hiện lấy từ liên kết `bill_id`. Giao diện chưa xác nhận thanh toán từ sổ giao dịch. Khoản ghi số tiền 0 vẫn là khoản chưa phát hành nếu thiếu liên kết bill.
- Hộ được chọn theo thông báo thực tế khi có chuyển hộ trong tháng. Điều chỉnh sau phát hành và gộp nhiều thông báo cùng kỳ chờ chính sách FEE-01. Tổng tiền theo hộ được tính tại MySQL và tải về cùng thống kê. Giao diện phân trang danh sách trên server và phân trang bảng tổng theo hộ trên dữ liệu thống kê đã tải.

## Tái hiện

1. Tạo schema thử trên MySQL 8.4 riêng. Đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` Base64 và cấu hình mail thử. Tắt bootstrap admin và demo seed khi chạy test.
2. Tại `Backend/` chạy `.\mvnw.cmd -B package`. Lần kiểm thử này dùng thêm `-o` và một bản sao cache Maven trong thư mục QA. Để chạy riêng UTL và hồi quy VEH, dùng `.\mvnw.cmd -B "-Dtest=UtilityChargeHttpTests,VehicleHttpTests,ParkingHttpTests,ParkingFeeHttpTests" test`.
3. Khởi động Backend thử với tài khoản admin thử. Đặt `REACT_APP_API_BASE_URL` trỏ Backend, chạy `npm.cmd run build` tại `FrontEnd/` và phục vụ bản build tại `http://localhost:3000` với fallback `index.html`. Mở `/admin/utilities`, chọn tháng của hộ thử, tạo chứng từ, thử tạo trùng, sửa và xóa bản nháp. Kiểm tra lại `/admin/vehicles`, hai tab quản lý đỗ xe và tab phí gửi xe tháng tại `/admin/parking`.

## File thay đổi

| File | Nội dung |
|---|---|
| `Backend/src/main/java/com/example/demo/controller/AdminUtilityChargeController.java` | API và lỗi HTTP theo quy ước admin. |
| `Backend/src/main/java/com/example/demo/dto/UtilityDtos.java` | DTO nhập liệu, tra cứu, chi tiết và thống kê. |
| `Backend/src/main/java/com/example/demo/service/UtilityChargeService.java` | Validation, khóa bản nháp và xử lý chính xác tiền. |
| `Backend/src/main/java/com/example/demo/repository/UtilityChargeRepository.java` | Tìm kiếm, phân trang, thống kê và khóa nguồn. |
| `Backend/src/main/java/com/example/demo/repository/HouseholdRepository.java` | Tra cứu hộ và khóa đọc khi kiểm tra hộ chịu phí. |
| `Backend/src/test/java/com/example/demo/UtilityChargeHttpTests.java` | Test HTTP trên dữ liệu V3 giả lập. |
| `FrontEnd/src/routes.js` | Thêm route và menu quản trị tiện ích. |
| `FrontEnd/src/views/admin/utilities/index.jsx` | Danh sách, bộ lọc, phân trang và thống kê. |
| `FrontEnd/src/views/admin/utilities/UtilityChargeDialog.jsx` | Tạo, sửa, xem khoản đã phát hành và xác nhận xóa nháp. |
| `FrontEnd/src/views/admin/utilities/utilityDisplay.js` | Mã loại, định dạng tiền và thời gian Việt Nam. |
| `docs/testing/utl-01.md` | Báo cáo kiểm thử. |

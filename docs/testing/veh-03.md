# VEH-03 — Kiểm thử phí gửi xe theo tháng

Baseline kiểm thử ngày 03/12/2026 trên nhánh `feature/veh-03-parking-fees`, từ HEAD `53a57bf`. Kết quả baseline bên dưới phản ánh phiên bản preview ngày 03/12.

## Cập nhật INT-01 ngày 04/12/2026

Nút **Phát hành khoản thu** mở khi kỳ có xe đủ điều kiện và đợt thu FEE-01 tương ứng. Backend tính lại phí theo giá campaign của từng loại, kiểm tra mã xác nhận và gọi `BillIssuanceService` cho từng hộ và loại xe. Bảng hiển thị trạng thái và số tiền bill đã lưu. Chi tiết API, kết quả HTTP, Chrome và đối soát snapshot ở [INT-01](int-01.md).

Chrome phát hành 1 bill xe máy và 1 bill ô tô, tổng **1.381.400 VND** bằng preview. Lần phát hành lại trả về 2 khoản đã tồn tại. MySQL 8.4.13 xác nhận số lượng mỗi bill là 1 và đơn giá snapshot tương ứng **81.000 VND** và **1.300.400 VND**.

## Phạm vi đã triển khai

- `GET /api/admin/parking-fees/preview?month=YYYY-MM` dành cho quản trị viên đang hoạt động. Kỳ là `YearMonth`, ngày chốt là ngày đầu tháng theo `Asia/Ho_Chi_Minh`. Hộ, đăng ký xe và hợp đồng thuê đều phải bao phủ ngày chốt theo khoảng nửa mở `[bắt đầu, kết thúc)`. Hộ không có xe đủ điều kiện được bỏ khỏi bảng và tổng số hộ.
- Tính các hợp đồng `ACTIVE` và lịch sử `ENDED` bao phủ ngày chốt. Luồng VEH-02 chỉ cho chuyển sang `ENDED` từ `ACTIVE`, và chỉ cho kích hoạt hợp đồng đặt chỗ vào ngày bắt đầu. `RESERVED` và `CANCELLED` không được tính. Truy vấn dùng `EXISTS` theo ID xe, nên nhiều hợp đồng khớp ngày chốt vẫn chỉ đóng góp một xe. Không chia tỷ lệ theo ngày.
- Đơn giá lấy từ cấu hình Backend. `PARKING_FEE_MOTORBIKE_UNIT_PRICE` mặc định là 70.000 VND, `PARKING_FEE_CAR_UNIT_PRICE` mặc định là 1.200.000 VND. Backend kiểm tra đơn giá là số nguyên VND không âm trong phạm vi `DECIMAL(15,0)` và dùng `BigDecimal` cho phép nhân, cộng. JSON trả tiền và ID dưới dạng chuỗi. Hai mã loại phí lấy từ danh mục V3 hiện có.
- Tab **Phí gửi xe tháng** tại `/admin/parking` chọn tháng/năm, tính phí, hiển thị đơn giá, tổng số hộ, xe máy, ô tô, tổng tiền và bảng chi tiết theo hộ/căn hộ. Bảng có tìm kiếm, lọc theo loại xe và phân trang 20 hộ. Bộ lọc chỉ tác động lên bảng, các thẻ vẫn thể hiện tổng toàn kỳ. Giao diện có trạng thái đang tải, lỗi và thử lại, kết quả rỗng, tính phí thành công và lý do khóa phát hành.

## File thay đổi

| File | Nội dung |
|---|---|
| `Backend/src/main/java/com/example/demo/controller/AdminParkingFeeController.java` | API admin, validation tháng, lỗi `ProblemDetail`. |
| `Backend/src/main/java/com/example/demo/dto/ParkingFeeDtos.java` | DTO đơn giá, chi tiết từng hộ, tổng kỳ và trạng thái phát hành. |
| `Backend/src/main/java/com/example/demo/repository/ParkingRentalRepository.java` | Thêm truy vấn chỉ đọc dùng các entity và quan hệ V3 hiện có. |
| `Backend/src/main/java/com/example/demo/service/ParkingFeeService.java` | Áp giá cấu hình, tổng hợp theo hộ và toàn kỳ. |
| `Backend/src/main/resources/application.properties` | Hai cấu hình đơn giá VND tháng. |
| `Backend/src/test/java/com/example/demo/ParkingFeeHttpTests.java` | Fixture, test API, phân quyền và tính toán. |
| `FrontEnd/src/views/admin/parking/index.jsx` | Gắn thêm tab phí tháng bên cạnh hai tab VEH-02. |
| `FrontEnd/src/views/admin/parking/ParkingFees.jsx` | Màn hình preview và trạng thái phát hành. |
| `docs/testing/veh-03.md` | Báo cáo kiểm thử. |

## Kết quả kiểm thử

Môi trường Windows, JDK 17, Node.js 22.17.0 và MySQL Community Server 8.4.13, dùng gói ZIP 8.4.13.1. MySQL kiểm thử lắng nghe tại `127.0.0.1:3395`, có data directory và schema `veh03_qa` riêng. Flyway áp dụng thành công V1, V2, V3. [Bản phân phối MySQL 8.4](https://dev.mysql.com/downloads/mysql/8.4.html)

| Kiểm thử | Kết quả |
|---|---|
| Maven Wrapper `package`, chạy toàn bộ Surefire | **PASS**. 57 test, 0 thất bại, 0 lỗi, 0 bỏ qua. Trong đó có 5 test VEH-03, 7 test hồi quy VEH-01 và 8 test hồi quy VEH-02. |
| Hộ không có xe, chỉ có xe máy, chỉ có ô tô, hộ hỗn hợp và nhiều hộ | **PASS**. Fixture chính có 3 hộ trả phí, 3 xe máy và 2 ô tô, tổng 2.610.000 VND. Hộ hỗn hợp có 2 xe máy và 1 ô tô, tổng 1.340.000 VND. |
| Ranh giới ngày chốt, hộ/xe/hợp đồng hết hiệu lực hoặc bắt đầu sau ngày chốt, thiếu hợp đồng, `CANCELLED`, `RESERVED`, lịch sử `ENDED` và trùng dòng hợp đồng | **PASS**. Ngày bắt đầu đúng ngày chốt được tính, ngày kết thúc đúng ngày chốt bị loại. Hai dòng `ENDED` chồng lấn của cùng một xe lịch sử chỉ tính một lần. |
| Đổi và kiểm tra giá cấu hình | **PASS**. Với 81.000 và 1.300.400 VND, một xe mỗi loại cho tổng 1.381.400 VND. Giá âm, lẻ VND hoặc vượt giới hạn bị từ chối. |
| Validation và phân quyền | **PASS**. Admin hoạt động nhận HTTP 200. Tháng trống, thiếu hoặc sai định dạng nhận HTTP 400 với `detail`. Cư dân, khách và admin đã vô hiệu hóa nhận HTTP 403. |
| Preview lặp và phát hành khi thiếu FEE-01 | **PASS** cho preview và trạng thái khóa. Hai preview giống nhau trả cùng kết quả. API phát hành chưa đăng ký và số dòng `bills` giữ nguyên. |
| `npm.cmd run build` | **PASS**. Bản production theo cấu hình mặc định và bản trỏ vào Backend kiểm thử đều build thành công, còn cảnh báo ESLint có sẵn ngoài mã VEH-03. |
| Smoke test Chrome headless | **PASS**. Đăng nhập admin qua API thật. Mở `/admin/vehicles` và `/admin/parking`, các API VEH-01 và VEH-02 trả HTTP 200. Tab phí tháng hiển thị loading, lỗi mạng có thử lại, kết quả thành công, tìm theo căn hộ, lọc ô tô, chuyển trang và kỳ trống. Nút phát hành bị vô hiệu hóa. |
| Phát hành thật, retry và cạnh tranh khi phát hành | **Chờ FEE-01**. Chưa chạy vì phiên bản hiện tại thiếu service phát hành dùng chung. |

## Bằng chứng API, giao diện và MySQL

Fixture trình duyệt có 21 hộ thử. Hợp đồng kết thúc tại `2025-07-01`, theo biên loại trừ. Chrome tải preview 06/2025 và hiển thị 21 hộ, 21 xe máy, 1 ô tô, **2.670.000 VND**. Bảng chuyển được sang trang 2, bộ lọc ô tô còn một hộ, tìm theo mã căn hoạt động. Preview 07/2025 hiển thị kỳ trống. Khi mô phỏng lỗi mạng ở lần tải đầu, giao diện hiển thị lỗi và lần bấm **Thử lại** nhận HTTP 200 từ Backend thật.

```text
GET /api/admin/parking-fees/preview?month=2025-06
HTTP 200
cutoffDate=2025-06-01, businessZone=Asia/Ho_Chi_Minh
motorbikeRate=MOTORBIKE_PARKING/70000, carRate=CAR_PARKING/1200000
householdCount=21, vehicleCount=22, motorbikeCount=21, carCount=1
totalAmount="2670000", issuance.enabled=false

MySQL SELECT VERSION() = 8.4.13
Flyway versions 1, 2, 3 = success
Fixture parking_rentals: MOTORBIKE=21, CAR=1
bills before preview=0, after preview=0
```

### Tái hiện

1. Chuẩn bị một MySQL 8.4 riêng, đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` trỏ vào schema thử và tạo `JWT_SECRET` Base64 cho môi trường thử. Tắt bootstrap và demo seed khi chạy test.
2. Tại `Backend/`, chạy `.\mvnw.cmd -B package`. Lần kiểm thử đã dùng thêm `-o` và `-Dmaven.repo.local=<cache thử nghiệm>`. Chạy riêng ba nhóm bằng `.\mvnw.cmd -B "-Dtest=ParkingFeeHttpTests,VehicleHttpTests,ParkingHttpTests" test`.
3. Khởi động Backend thử với tài khoản admin thử. Trỏ `REACT_APP_API_BASE_URL` về Backend đó rồi chạy `npm.cmd run build` tại `FrontEnd/`. Phục vụ bản build tại `http://localhost:3000` với fallback `index.html`. Đăng nhập, mở `/admin/parking` và thử các kỳ có hợp đồng đủ điều kiện, hết hiệu lực và không có dữ liệu.

## Trạng thái tại bản preview ngày 03/12 và giới hạn của dữ liệu nguồn

- `origin/feature/7-fee-campaigns` có `BillIssuanceService.issueBill(IssueBillCommand)` tại `b81786a`. Commit này chưa là tổ tiên của HEAD. `BillService` trên nhánh hiện tại chủ yếu phục vụ khoản thu legacy và thiếu interface phát hành V3. Tích hợp thực tế đang chờ service được đưa vào phiên bản làm việc và hai module thống nhất hợp đồng phát hành.
- Điểm nối sau khi có service gồm hai đợt thu tương ứng `MOTORBIKE_PARKING` và `CAR_PARKING`, đúng kỳ và giá, một lệnh cho mỗi hộ và mỗi đợt có số xe dương. Khi mở phát hành cần kiểm tra lại eligibility, đợt và giá trên server trong giao dịch, dùng `sourceKey` ổn định, xử lý retry và giao dịch đồng thời, đồng thời bảo toàn snapshot đã phát hành. Preview hiện chỉ tính số tiền tham khảo từ cấu hình tại thời điểm truy vấn.
- V3 lưu trạng thái và khoảng thuê. Bản ghi `ENDED` tạo theo luồng VEH-02 là bằng chứng đã kích hoạt. Với dữ liệu nhập ngoài luồng, V3 thiếu dấu thời gian kích hoạt để kiểm chứng độc lập. Cần đối soát nguồn nhập trước khi dùng để phát hành.
- Preview trả tất cả hộ có xe đủ điều kiện trong kỳ. UI phân trang và lọc trên dữ liệu đã tải, chưa đo tải lớn.

# INT-01 — Phát hành phí gửi xe và tiện ích

Ngày kiểm thử 04/12/2026. Nhánh `feature/utl-01-utilities`, HEAD trước thay đổi `fed61b7`.

## Nghiệp vụ và API

| API quản trị | Phát hành |
|---|---|
| `GET /api/admin/parking-fees/preview?month=YYYY-MM` | Dùng ngày chốt đầu tháng và điều kiện đếm xe của VEH-03. Lấy giá từ đợt thu `VEHICLE_COUNT` đúng mã `MOTORBIKE_PARKING` hoặc `CAR_PARKING` và đúng kỳ. Giá cấu hình chỉ dùng để xem trước khi thiếu đợt thu phù hợp. Kết quả gồm trạng thái campaign, bill đã lưu theo hộ và mã xác nhận preview. |
| `POST /api/admin/parking-fees/issue?month=YYYY-MM` | Nhận `confirmationToken`. Backend khóa các campaign theo thứ tự ID, tính lại preview trong transaction MySQL `SERIALIZABLE` và trả 409 nếu dữ liệu xác nhận đã khác. Mỗi hộ có một bill cho mỗi loại xe có số lượng dương đủ điều kiện. Khóa nguồn có dạng `VEH:{campaignId}:HOUSEHOLD:{householdId}`. Phản hồi trả số khoản mới, đã tồn tại và bị từ chối, kèm lý do từng khoản bị từ chối. |
| `GET /api/admin/utilities` và `GET /api/admin/utilities/{id}` | `issuanceCampaignId` có giá trị khi bản nháp có đợt thu `PROVIDER_AMOUNT` đang `OPEN` đúng loại và kỳ. `billId` và `issued` đọc từ liên kết đã lưu. |
| `POST /api/admin/utilities/{id}/issue` | Nhận `campaignId` và `expectedAmount` để đối chiếu nội dung hiển thị lúc xác nhận. Lấy tiền thật từ `reported_amount`. Service chung khóa và kiểm tra lại chứng từ, dùng khóa nguồn `UTL:{id}`, ghi bill và liên kết `bill_id` cùng transaction. Phản hồi trả `CREATED` hoặc `EXISTING` cùng ID và số tiền bill. |

Quản trị viên xác nhận trước khi phát hành. Màn hình phí xe xử lý toàn bộ kỳ đã xem trước, kể cả các dòng đang khuất bởi bộ lọc bảng. Màn hình tiện ích xử lý các dòng được chọn trên trang hiện tại. Mỗi chứng từ tiện ích có một transaction riêng, nên lỗi ở một chứng từ không hủy chứng từ khác đã hoàn tất. Cả hai màn hình tải lại dữ liệu Backend sau khi gửi và hiển thị kết quả theo phản hồi nhận được.

## Kết quả kiểm thử

| Kiểm tra | Kết quả thực tế |
|---|---|
| Toàn bộ Maven `test` | **PASS**. 90 test, 0 failure, 0 error, 0 skipped, trên schema mới `int01_final` của MySQL 8.4.13. Flyway áp dụng V1–V3. Có hồi quy AUTH, RES, VEH-01, VEH-02, VEH-03, UTL-01 và FEE-01. |
| VEH — campaign và snapshot | **PASS**. HTTP 200 tạo bill xe máy và ô tô theo đúng giá campaign và kết quả preview. Số lượng, đơn giá và số tiền Frontend không quyết định dữ liệu ghi. Token cũ nhận HTTP 409 khi nguồn đổi. Xác nhận lại dữ liệu mới bị từ chối nếu xung đột snapshot cũ. Bill gốc giữ nguyên. |
| VEH — retry, đồng thời và campaign không hợp lệ | **PASS**. Retry trả khoản đã tồn tại. Hai POST đồng thời cho cùng kỳ tạo đúng một bill cho campaign đang mở, yêu cầu còn lại nhận khoản đã tồn tại. Campaign DRAFT và loại thiếu campaign bị từ chối. |
| UTL — số tiền, khóa nguồn, retry và đồng thời | **PASS**. Điện, nước và Internet đều tạo bill `PROVIDER_AMOUNT`, kể cả giá trị 0 và giá trị tối đa V3. Hai POST đồng thời trả một `CREATED` và một `EXISTING` với cùng bill ID. Thiếu, sai hoặc DRAFT campaign và số tiền xác nhận cũ đều nhận HTTP 409. |
| UTL — rollback và bảo vệ chứng từ | **PASS**. Bài test chèn lỗi dữ liệu sau khi cả bill và liên kết đã được flush trong cùng transaction. API trả HTTP 400 theo contract dịch lỗi của service chung. Đọc lại MySQL thấy không có bill và `bill_id` vẫn NULL. PUT và DELETE trên chứng từ đã phát hành đều trả HTTP 409. |
| Phân quyền | **PASS**. Admin đang hoạt động gọi được hai API phát hành. Cư dân và khách nhận HTTP 403. Admin đã vô hiệu hóa nhận HTTP 403 khi phát hành VEH. |
| Production build | **PASS**. `npm.cmd run build` thành công cả với cấu hình mặc định và cấu hình trỏ vào Backend QA. Build còn cảnh báo ESLint có sẵn ngoài các file Frontend thay đổi. |
| Chrome headless | **PASS**. Đăng nhập thật, chạy preview, xác nhận, đọc kết quả phát hành và trạng thái Backend trên cả hai màn hình. Kiểm tra lại route quản lý xe, đỗ xe và Fee Campaigns. |

Lần chạy cuối được thực hiện trên schema mới sau khi sửa cách chèn lỗi và kỳ vọng mã HTTP trong bài test rollback. Một lần chạy trước đó gặp lỗi kết nối MySQL lúc khởi tạo ngữ cảnh AUTH. Log Maven của lần chạy đạt nằm tại `.tmp/int01-qa/maven-final.log`.

## Bằng chứng HTTP, Chrome và MySQL

Môi trường Windows, JDK 17, production build React và MySQL Community Server **8.4.13** riêng tại `127.0.0.1:3399`. Chrome headless phục vụ production build tại `localhost:3000`, gọi Backend thật tại `localhost:9199` và đăng nhập qua `POST /api/auth/login`. Schema `int01_browser` chứa fixture giả lập. Flyway V1, V2 và V3 đều thành công.

- **VEH** — Preview kỳ 06/2025 trả **1.381.400 VND**. Sau xác nhận, API trả HTTP 200 với 2 khoản mới. UI hiển thị hai trạng thái đã phát hành theo dữ liệu tải lại từ Backend. Lần xác nhận thứ hai trả HTTP 200 với 0 khoản mới và 2 khoản đã tồn tại. Route danh sách xe, vị trí đỗ và hợp đồng thuê đều trả HTTP 200.
- **UTL** — Chrome chọn ba chứng từ và mở hộp xác nhận. Một yêu cầu PUT đổi nước từ 48.000 lên 49.000 VND trước khi xác nhận. Hai POST phát hành điện và Internet thành công. POST nước trả HTTP 409 và UI hiển thị đúng 2 khoản mới, 1 khoản bị từ chối. Tải lại và xác nhận nước trả HTTP 200 với 1 khoản mới. UI hiển thị 3 dòng có ID bill và chi tiết chỉ xem. Route và API Fee Campaigns trả HTTP 200.

| Loại phí | Bill ID | Số lượng | Đơn giá snapshot | Tiền bill (VND) | `utility_charges.bill_id` |
|---|---:|---:|---:|---:|---:|
| `MOTORBIKE_PARKING` | 3 | 1 | 81.000 | 81.000 | — |
| `CAR_PARKING` | 4 | 1 | 1.300.400 | 1.300.400 | — |
| `ELECTRICITY` | 6 | — | — | 245.000 | 6 |
| `WATER` | 7 | — | — | 49.000 | 7 |
| `INTERNET` | 5 | — | — | 235.000 | 5 |

MySQL ghi **5 bill với 5 khóa nguồn riêng**, đều `UNPAID`. Hai bill xe có tổng **1.381.400 VND**, bằng preview. Ba bill tiện ích có tổng **529.000 VND**, với **0** dòng lệch `reported_amount`. Log và ảnh của lần chạy này được lưu cục bộ tại `.tmp/int01-qa/` gồm `chrome-smoke.log`, `veh03-issued.png`, `utl01-issued.png` và `mysql-evidence.tsv`.

## File thay đổi

| Đường dẫn | Nội dung |
|---|---|
| `Backend/src/main/java/com/example/demo/controller/AdminParkingFeeController.java` | API phát hành VEH và lỗi cạnh tranh. |
| `Backend/src/main/java/com/example/demo/controller/AdminUtilityChargeController.java` | API phát hành một chứng từ UTL. |
| `Backend/src/main/java/com/example/demo/dto/ParkingFeeDtos.java` | Campaign, trạng thái bill, mã xác nhận và kết quả phát hành theo kỳ. |
| `Backend/src/main/java/com/example/demo/dto/UtilityDtos.java` | Campaign đủ điều kiện và dữ liệu xác nhận chứng từ. |
| `Backend/src/main/java/com/example/demo/repository/FeeCampaignRepository.java` | Tra cứu campaign theo kỳ và loại, khóa các campaign VEH trước khi phát hành. |
| `Backend/src/main/java/com/example/demo/repository/UtilityChargeRepository.java` | Đọc dữ liệu nguồn và đếm bản nháp có đợt thu đang mở. |
| `Backend/src/main/java/com/example/demo/service/ParkingFeeService.java` | Tính lại phí, xác nhận preview và gọi service phát hành chung. |
| `Backend/src/main/java/com/example/demo/service/UtilityChargeService.java` | Đối chiếu campaign, số tiền và gọi service phát hành chung. |
| `Backend/src/test/java/com/example/demo/ParkingFeeHttpTests.java` | HTTP, snapshot, campaign, phân quyền, retry và yêu cầu đồng thời VEH. |
| `Backend/src/test/java/com/example/demo/UtilityChargeHttpTests.java` | HTTP, số tiền nhà cung cấp, quyền, retry, đồng thời và rollback UTL. |
| `FrontEnd/src/views/admin/components/IssuanceFeedback.jsx` | Hộp xác nhận và hiển thị kết quả cho hai màn hình. |
| `FrontEnd/src/views/admin/parking/ParkingFees.jsx` | Nút phát hành, trạng thái campaign/bill và phản hồi theo kỳ. |
| `FrontEnd/src/views/admin/utilities/index.jsx` | Chọn chứng từ, phát hành, hiển thị ID bill và kết quả từng chứng từ. |
| `docs/testing/int-01.md`, `docs/testing/veh-03.md`, `docs/testing/utl-01.md` | Báo cáo tích hợp và cập nhật kết quả theo module. |

## Giới hạn

- `BillIssuanceService` hỗ trợ hai công thức và ghi liên kết UTL, nhưng hiện chưa tạo thông báo trong ứng dụng. INT-01 dùng giao diện hiện tại của service chung. Kiểm thử này chưa nghiệm thu thông báo, invoice hay thanh toán.
- Snapshot bill đã phát hành giữ nguyên khi nguồn thay đổi. Khi một hộ không còn xe đủ điều kiện ở lần xem tiếp theo, bill cũ vẫn tồn tại trong đợt thu. Bảng preview VEH chỉ liệt kê các hộ còn đủ điều kiện tính phí.
- Quy tắc hiện tại tính vào ngày đầu kỳ, theo khoảng nửa mở, và chưa chia theo ngày. Kỳ có nhiều hộ chưa được benchmark, và giao dịch phát hành VEH giữ khóa dữ liệu nguồn trong thời gian xử lý kỳ.
- Mỗi hộ, loại tiện ích và kỳ vẫn có một chứng từ theo V3. Điều chỉnh sau phát hành hoặc nhiều thông báo cho cùng kỳ còn phụ thuộc chính sách chung.

# Kiểm thử VEH-01 — Quản lý phương tiện

Issue #8 · Nhánh `feature/8-vehicles` · 01/12/2026

## Phạm vi và quyết định triển khai

- Màn hình **Quản lý phương tiện** nằm ở `/admin/vehicles`. API và dữ liệu chọn hộ/thành viên nằm dưới `/api/admin/vehicles` và yêu cầu `ROLE_ADMIN`. Thao tác kết thúc dùng `PUT /{id}/end-registration` để tương thích cấu hình CORS sẵn có.
- Ngày nghiệp vụ tính theo `Asia/Ho_Chi_Minh`. Khoảng đăng ký là `[registeredFrom, registeredUntil)`. Hộ và thành viên được chỉ định phải bao trọn khoảng đăng ký. Đăng ký mở cần hộ và thành viên được chỉ định có khoảng mở.
- API trả ID kiểu `BIGINT` dưới dạng chuỗi thập phân để trình duyệt giữ chính xác giá trị. Khi ghi, API nhận số nguyên JSON hoặc chuỗi chữ số trong phạm vi `BIGINT`.
- Chỉ đổi người đăng ký trước ngày bắt đầu. Hộ, biển số, loại xe và ngày bắt đầu giữ nguyên trên một bản ghi. Khi chuyển hộ, biển số hoặc loại xe, kết thúc bản ghi cũ rồi tạo bản ghi mới. Kết thúc dùng ngày hiện tại hoặc tương lai và chỉ rút ngắn khoảng đã có. Gửi lại cùng ngày kết thúc trả về bản ghi hiện hành.
- Giao dịch tạo đăng ký dùng `REPEATABLE READ`, khóa tiền tố biển số qua `uq_vehicles_plate_from` bằng `SELECT … FOR UPDATE` và thử lại giao dịch khi gặp xung đột khóa. Kết thúc đăng ký khóa dòng xe, đọc và khóa theo chỉ mục hợp đồng của xe. Hợp đồng hủy được bỏ qua. Hợp đồng khác có ngày kết thúc sau mốc mới hoặc còn mở sẽ chặn thao tác.

## Kết quả thực tế

Chạy trên MySQL 8.0.45 riêng ở `127.0.0.1:33381`, schema `bluemoon_veh01`, với Java 17, Maven 3.9.13 và Node.js 22.17.0. Flyway báo V1, V2 và V3 thành công, checksum lần lượt là `33931021`, `2054242632` và `-459997647`.

| Kiểm thử | Kết quả quan sát |
| --- | --- |
| Maven `test` và `package` | **Đạt**. 17 test chạy, 0 lỗi, 0 thất bại, 0 bỏ qua. Trong đó có 7 ca HTTP của VEH-01. Maven tạo được JAR. |
| Danh sách, chi tiết, bộ lọc và phân trang | **Đạt**. Tạo trả `201`. Danh sách, chi tiết và dữ liệu chọn hộ/thành viên trả `200`. Bộ lọc biển số chuẩn hóa, loại, hộ và trạng thái trả đúng dữ liệu, gồm hai mốc bắt đầu và kết thúc. |
| Validation và tham chiếu | **Đạt**. Biển số sai ký tự hoặc độ dài, loại xe sai, ngày sai, ID phân số hoặc quá giới hạn, hộ/thành viên ngoài kỳ và thành viên khác hộ trả `400`. ID không tồn tại trả `404`. Kiểm tra DB xác nhận các yêu cầu này không tạo bản ghi. |
| Trùng biển số | **Đạt**. Cùng ngày bắt đầu, khoảng hữu hạn chồng lấn và khoảng mở chồng lấn trả `409`. Các khoảng liền kề được lưu. |
| Ghi đồng thời | **Đạt**. 8 cặp POST song song từ hai hộ, chung biển số chưa có bản ghi và hai khoảng hữu hạn chồng lấn, mỗi cặp trả `201` và `409` với lý do chồng lấn. MySQL lưu đúng một dòng mỗi cặp. Cặp song song có hai khoảng hữu hạn liền kề trả hai `201` và lưu hai dòng. Log MySQL/JDBC ghi xung đột khóa `1213 / 40001` trong lần chạy. `EXPLAIN` chọn `uq_vehicles_plate_from`. |
| Chỉnh sửa, kết thúc và lịch sử | **Đạt**. Đổi người đăng ký cho xe chưa hiệu lực trả `200`. Đổi trường định danh hoặc đổi người đăng ký hồi tố trả `409`. Kết thúc lùi ngày trả `400`. Sau khi kết thúc, bản ghi cũ còn nguyên ID và ngày bắt đầu, cột generated được giải phóng và cùng biển số có thể đăng ký tiếp vào đúng mốc kết thúc. |
| Hợp đồng đỗ xe | **Đạt**. Hợp đồng đang mở hoặc đặt chỗ vượt mốc kết thúc trả `409`. Hợp đồng hủy và hợp đồng cũ kết thúc đúng mốc cho phép kết thúc xe. Kiểm tra DB xác nhận các dòng hợp đồng được giữ lại. |
| Phân quyền và CORS | **Đạt**. Token cư dân, thiếu token và token sai đều trả `403` theo security hiện tại cho mọi đường đọc/ghi VEH-01. Admin nhận các phản hồi nghiệp vụ tương ứng. CORS preflight cho `PUT` từ `http://localhost:3000` trả `200`. |
| Frontend `npm run build` | **Đạt**. Build production hoàn tất. ESLint báo cảnh báo ở mã hiện có ngoài phần VEH-01. |
| Smoke UI | **Đạt**. Chrome headless 158.0.8127.38 qua Playwright, với Frontend và Backend ở hai origin localhost. Admin đăng nhập, mở trang qua menu, tạo xe, áp dụng các bộ lọc, thấy lỗi chồng lấn, xem chi tiết, kết thúc, tìm lại lịch sử và chỉnh sửa người đăng ký cho xe tương lai. Cư dân mở URL quản trị trực tiếp thấy thông báo yêu cầu quyền admin, bảng xe không hiển thị dữ liệu. |

### Bằng chứng HTTP, UI và MySQL

Trích từ lượt smoke UI cuối cùng, chỉ gồm mã thử và mã trạng thái.

```text
POST /api/auth/login                         200
GET  /api/admin/vehicles                     200
POST /api/admin/vehicles                     201
POST /api/admin/vehicles                     409
GET  /api/admin/vehicles/106                 200
PUT  /api/admin/vehicles/106/end-registration 200
POST /api/admin/vehicles                     201
PUT  /api/admin/vehicles/107                 200
GET  /api/admin/vehicles/107                 200
ROLE_USER GET /api/admin/vehicles/households  403
ROLE_USER GET /api/admin/vehicles             403
```

Sau lượt smoke, MySQL trả về hai bản ghi dưới đây. Truy vấn tự nối theo biển số và điều kiện giao nhau của hai khoảng trả `0` cặp cho dữ liệu smoke.

| Biển số giả lập | Từ ngày | Đến trước ngày | Có người đăng ký | `open_license_plate IS NULL` |
| --- | --- | --- | --- | --- |
| `UIMX4Q54O3` | 2026-11-28 | 2026-12-01 | 0 | 1 |
| `UIMX4Q54O3P` | 2026-12-02 | 2026-12-04 | 1 | 1 |

Log lần chạy và ảnh Chrome nằm trong `Backend/target/` gồm `veh01-maven-test.log`, `veh01-tests-final.log`, `veh01-frontend-build-final.log`, `veh01-ui-final.log`, `veh01-ui-conflict.png` và `veh01-ui-history.png`.

## Tái hiện

1. Tạo một MySQL 8/InnoDB riêng và schema trống dành cho kiểm thử, ví dụ `bluemoon_veh01`. Đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` trỏ vào schema này, và đặt `JWT_SECRET` thành khóa Base64 dành riêng cho lần chạy thử. Tắt seed mặc định của ứng dụng bằng `DEMO_SEED_APARTMENTS=false`, `DEMO_SEED_BUSINESS=false` và `ADMIN_BOOTSTRAP_ENABLED=false`.
2. Chạy `mvn -B test` trong `Backend/`. Flyway tự áp dụng V1–V3. Để chạy riêng VEH-01, dùng `mvn -B -Dtest=VehicleHttpTests test`. Bộ test mở cổng HTTP ngẫu nhiên, tạo dữ liệu giả lập riêng cho từng ca và dọn các dòng đó sau mỗi ca.
3. Để thử UI, khởi động Backend với schema thử, đặt `REACT_APP_API_BASE_URL` trỏ vào Backend thử rồi chạy `npm run build` trong `FrontEnd/`. Phục vụ thư mục `build/` ở `http://localhost:3000` với fallback về `index.html`. Có thể dùng `npm start` ở cùng origin khi kiểm thử thủ công.
4. Tạo một tài khoản admin thử, một căn hộ, một hộ mở và một membership mở cùng hộ. Đăng nhập, mở **Quản lý phương tiện**, tạo xe từ một ngày trước hôm nay với biển số có chữ thường và dấu phân cách. Lọc theo biển số, loại, hộ và trạng thái. Tạo lại biển số với khoảng chồng lấn, kiểm tra thông báo lỗi. Mở chi tiết xe, kết thúc từ hôm nay, rồi tìm lại bằng bộ lọc **Đã kết thúc**. Tạo thêm một đăng ký tương lai và đổi người đăng ký qua màn hình chi tiết.
5. Đối chiếu lịch sử Flyway và bản ghi xe giả lập trong MySQL.

```sql
SELECT version, checksum, success FROM flyway_schema_history ORDER BY installed_rank;

SELECT license_plate, registered_from, registered_until,
       registered_by_membership_id IS NOT NULL AS has_registrant,
       open_license_plate IS NULL AS closed_interval
FROM vehicles
WHERE household_id = (SELECT id FROM households WHERE household_code = 'VEH01-UI')
ORDER BY registered_from, id;
```

## Tệp triển khai

| Phần | Tệp |
| --- | --- |
| Backend | `AdminVehicleController.java`, `VehicleDtos.java`, `VehicleService.java`, `VehicleRepository.java` |
| Frontend | `FrontEnd/src/routes.js`, `FrontEnd/src/views/admin/vehicles/index.jsx`, `VehicleDialog.jsx`, `vehicleDisplay.js` |
| Kiểm thử | `Backend/src/test/java/com/example/demo/VehicleHttpTests.java`, `docs/testing/veh-01.md` |

VEH-01 dùng Entity, migration và security hiện tại của BlueMoon. Quyền truy cập cư dân, phí gửi xe và chỉnh sửa hợp đồng đỗ xe nằm ngoài phạm vi. Khi bổ sung luồng tạo/chỉnh sửa hợp đồng đỗ xe, giao dịch của luồng đó cần khóa xe và kiểm tra khoảng hiệu lực theo hợp đồng dữ liệu V3.

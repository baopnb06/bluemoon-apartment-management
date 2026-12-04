# Kiểm thử VEH-02 — Vị trí đỗ xe và hợp đồng thuê

Epic #4 · Nhánh `feature/veh-02-parking` · 01/12/2026

## Môi trường và kết quả

Kiểm thử trên container Docker `mysql:8.4` riêng, chạy MySQL **8.4.13/InnoDB**, bind `127.0.0.1:33384`, schema thử `bluemoon_veh02` và dữ liệu trong tmpfs. Flyway áp V1–V3 lên schema trống, xác nhận checksum lần lượt `33931021`, `2054242632`, `-459997647` và `success=1` cả ba. Hibernate khởi động với `ddl-auto=validate`. Sử dụng Java 17, Maven 3.9.13 và Node.js 22.17.0.

| Phạm vi | Kết quả thực tế |
| --- | --- |
| Maven và hồi quy | **Đạt**. `mvn test` và `mvn package` đều chạy 25 test, 0 thất bại, 0 lỗi, 0 bỏ qua. Gồm 8 test HTTP VEH-02, 7 test HTTP VEH-01, 10 test dự án. |
| Vị trí đỗ xe | **Đạt**. Tạo, chi tiết, tìm theo mã, lọc trạng thái/loại, phân trang và chỉnh sửa. Mã trùng khác hoa thường trả `409`. Từ chối mã/khu vực dài quá giới hạn và giá trị enum sai. Cho ngừng vị trí sau khi hủy hợp đồng cuối, giữ mã và loại của vị trí đã có lịch sử. |
| Tra cứu chỗ trống | **Đạt**. Vị trí có thể sử dụng nhưng đã đặt trong kỳ trả `freeForPeriod=false`. Hợp đồng kết thúc đúng mốc đầu kỳ kế tiếp không chặn kỳ kế tiếp. Tìm chỗ trống loại khỏi kết quả cả vị trí ngừng sử dụng và vị trí có hợp đồng giao khoảng; vị trí xuất hiện lại sau khi hủy hợp đồng chặn. |
| Validation hợp đồng | **Đạt**. Kiểm tra hộ khớp xe, loại xe, vị trí ngừng sử dụng, phạm vi đăng ký xe, hiệu lực hộ/thành viên, ngày trước hôm nay, ngày bằng nhau, ngày không hợp lệ và ID phân số. Xe/vị trí/hộ trong tra cứu không tồn tại trả `404`. Kiểm tra DB xác nhận yêu cầu sai không ghi hợp đồng. |
| Trùng hợp đồng | **Đạt**. Chặn overlap hữu hạn và mở theo cả vị trí lẫn xe. Chấp nhận các khoảng liền kề. Hợp đồng `CANCELLED` được giữ trong DB và được bỏ qua khi kiểm tra trùng. |
| Trạng thái và lịch sử | **Đạt**. Đặt chỗ, kích hoạt đúng ngày, hủy khi chưa kích hoạt, kết thúc hợp đồng đang hoạt động và chốt ở đúng mốc hết hạn đã lưu. Từ chối kích hoạt sớm, hủy sau kích hoạt, kết thúc hồi tố và kết thúc tạo khoảng rỗng. Gửi lại cùng thao tác hợp lệ trả trạng thái hiện hành. |
| Hai POST thuê đồng thời | **Đạt**. 4 cặp cùng vị trí/khác xe và 4 cặp cùng xe/khác vị trí, đều dùng hai khoảng hữu hạn chồng lấn. Mỗi cặp trả `201` và `409` với lý do cụ thể và lưu đúng một hợp đồng. Cặp khoảng liền kề trả hai `201`. Kiểm tra tự nối MySQL trả 0 cặp chồng lấn. |
| Cạnh tranh với VEH-01 và ngừng vị trí | **Đạt**. 4 cặp POST đặt chỗ chạy đồng thời với PUT kết thúc xe và 4 cặp với PUT ngừng vị trí. Mỗi cặp có đúng một thao tác thành công và một `409`. Các truy vấn DB xác nhận không có hợp đồng vượt hạn đăng ký xe hay gắn với vị trí vừa ngừng sử dụng. |
| Phân quyền và CORS | **Đạt**. Admin thực hiện được các thao tác theo nghiệp vụ. Cư dân, thiếu token và token lỗi trả `403` ở cả thao tác đọc/ghi và tra cứu xe. Preflight `PUT` từ `http://localhost:3000` trả `200`. |
| Frontend | **Đạt**. `npm run build` tạo bản production. ESLint còn cảnh báo ở mã ngoài VEH-02. |
| Browser | **Đạt**. Chrome headless 158.0.8127.38 qua Playwright. Admin đăng nhập, tạo/sửa vị trí, thấy lỗi trùng mã, kiểm tra ngày kết thúc bằng ngày bắt đầu, chọn hộ/xe/chỗ trống, đặt chỗ, kích hoạt, hủy, kết thúc và xem lại lịch sử. Cột trạng thái vận hành và cột chỗ trống cho kết quả riêng. Giao diện hiển thị lỗi khi ngừng vị trí có hợp đồng. Cư dân mở URL trực tiếp bị từ chối ở cả hai tab. |

## Bằng chứng HTTP, UI và MySQL

Trích log Chrome từ lần chạy cuối với dữ liệu giả lập.

```text
ADMIN POST /api/admin/parking-lots                  201
ADMIN POST /api/admin/parking-lots                  409
ADMIN PUT  /api/admin/parking-lots/81               200
ADMIN GET  /api/admin/parking-rentals/eligible-vehicles 200
ADMIN POST /api/admin/parking-rentals               201
ADMIN PUT  /api/admin/parking-rentals/65/activate   200
ADMIN POST /api/admin/parking-rentals               201
ADMIN PUT  /api/admin/parking-rentals/66/cancel     200
ADMIN PUT  /api/admin/parking-rentals/34/end        200
ADMIN PUT  /api/admin/parking-lots/81               409
USER  GET  /api/admin/parking-lots                  403
USER  GET  /api/admin/parking-rentals               403
```

| ID | Vị trí | Biển số | Từ ngày | Đến trước ngày | Trạng thái |
| --- | --- | --- | --- | --- | --- |
| 34 | VEH02-HIST2 | UIVEH02B2 | 2026-11-26 | 2026-12-01 | `ENDED` |
| 65 | UI02-MX4T9GH8 | UIVEH02A2 | 2026-12-01 | 2026-12-03 | `ACTIVE` |
| 66 | UI02-MX4T9GH8 | UIVEH02A2 | 2026-12-03 | 2026-12-05 | `CANCELLED` |

Đối chiếu toàn bộ dữ liệu của schema thử sau smoke trả 0 cặp hợp đồng giao nhau theo xe/vị trí, 0 hợp đồng vượt kỳ đăng ký xe và 0 hợp đồng hiện tại/tương lai tại vị trí ngừng sử dụng.

Log và ảnh nằm cục bộ trong `Backend/target/` gồm `veh02-context.log`, `veh02-maven-test.log`, `veh02-maven.log`, `veh02-frontend-build.log`, `veh02-ui-final.log`, `veh02-ui-rental.png`, `veh02-ui-availability.png` và `veh02-ui-conflict.png`.

## Quy tắc đã áp dụng

- API dùng `/api/admin/parking-lots` và `/api/admin/parking-rentals`. Dùng `PUT /{id}/activate`, `PUT /{id}/end` và `PUT /{id}/cancel` theo CORS hiện tại. ID được trả dưới dạng chuỗi thập phân; các trường nội dung phiếu nhận ID dạng chuỗi hoặc số nguyên.
- Ngày nghiệp vụ tính theo `Asia/Ho_Chi_Minh`. Ngày kết thúc là mốc loại trừ. Tra cứu chỗ trống kết hợp trạng thái vận hành hiện tại với khoảng thuê truy vấn. `RESERVED` giữ chỗ, `ACTIVE` chỉ hiện đang hiệu lực trong kỳ, `ENDED` giữ lịch sử và `CANCELLED` giải phóng chỗ.
- Luồng tạo bắt đầu từ `RESERVED` với ngày hiện tại hoặc tương lai. Kích hoạt thủ công vào ngày bắt đầu. Nếu bỏ lỡ ngày, có thể hủy phiếu chưa kích hoạt và đặt lại từ ngày mới. Hủy bảo toàn ngày và ID cũ. Kết thúc thủ công hợp đồng `ACTIVE` dùng ngày hiện tại hoặc đúng ngày hết hạn sẵn có nếu hợp đồng đã qua kỳ, miễn khoảng cuối vẫn có độ dài dương. Chu kỳ được thể hiện theo ngày, không có tác vụ đổi trạng thái tự động.
- Khoảng thuê phải nằm trong kỳ đăng ký xe và hiệu lực hộ. Nếu đăng ký xe chỉ định một membership, khoảng thuê cũng phải nằm trong kỳ của membership đó. V3 không có tham chiếu membership trên hợp đồng thuê; kiểm tra lấy ngữ cảnh từ xe.
- V3 dùng FK `(parking_lot_id, vehicle_type)`, nên lịch sử bất kỳ, kể cả hợp đồng hủy, ngăn đổi loại vị trí. Service báo `409` trước khi ghi. Mã vị trí cũng cố định khi đã có hợp đồng để giữ định danh trong lịch sử. Khu vực có thể sửa và là mô tả hiện tại của vị trí.
- Giao dịch thuê lấy khóa theo thứ tự xe, vị trí, rồi hợp đồng. Điểm khóa xe dùng cùng `VehicleRepository.findForUpdate` như VEH-01. Giao dịch đổi vị trí khóa vị trí trước khi đọc hợp đồng có liên quan. Đọc kiểm tra dùng khóa và có tối đa ba lần thử lại khi gặp lỗi khóa. Với hai khoảng hữu hạn, tính độc quyền dựa trên khóa dòng xe/vị trí và kiểm tra giao khoảng, được bổ trợ bằng ràng buộc V3 cho hợp đồng mở.

## Tái hiện

1. Tạo container MySQL 8.4 riêng với database rỗng và bind loopback. Dùng cấu hình ứng dụng `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` và `JWT_SECRET` dành cho thử nghiệm. Tắt seed mặc định với `DEMO_SEED_APARTMENTS=false`, `DEMO_SEED_BUSINESS=false`, `ADMIN_BOOTSTRAP_ENABLED=false` và đặt `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`.
2. Từ `Backend/`, chạy `mvn -B test` hoặc `mvn -B package`. Dùng `mvn -B -Dtest=ParkingHttpTests,VehicleHttpTests test` để chạy riêng hai nhóm. Bộ test mở cổng HTTP ngẫu nhiên, tạo và dọn các fixture của nó.
3. Để thử UI, khởi động Backend bằng JDBC của container thử và tạo tài khoản quản trị thử. Đặt `REACT_APP_API_BASE_URL` trỏ tới Backend thử, chạy `npm run build` trong `FrontEnd/`, phục vụ `build/` tại `http://localhost:3000` với fallback `index.html`. Có thể dùng `npm start` ở cùng origin để kiểm thử thủ công.
4. Tạo fixture gồm hộ mở và hai xe ô tô đăng ký hợp lệ. Tạo thêm một vị trí có hợp đồng đã kích hoạt từ ngày trước để tái hiện thao tác kết thúc trong cùng ngày kiểm thử. Mở **Quản lý đỗ xe**, kiểm tra hai tab **Vị trí đỗ xe** và **Hợp đồng thuê**. Tạo vị trí, thử tạo trùng mã, đặt chỗ cho hôm nay, kích hoạt, kiểm tra chỗ trống theo khoảng, thử ngừng vị trí có hợp đồng, đặt rồi hủy một kỳ kế tiếp, và kết thúc hợp đồng fixture. Mở lại qua tài khoản cư dân để kiểm tra cảnh báo quyền.

## Tệp triển khai

| Phần | Tệp |
| --- | --- |
| API và nghiệp vụ | `AdminParkingLotController.java`, `AdminParkingRentalController.java`, `ParkingExceptionHandler.java`, `ParkingDtos.java`, `ParkingService.java` |
| Truy vấn | `ParkingLotRepository.java`, `ParkingRentalRepository.java`, `VehicleRepository.java` |
| UI | `FrontEnd/src/routes.js`, `FrontEnd/src/views/admin/parking/` |
| Kiểm thử | `Backend/src/test/java/com/example/demo/ParkingHttpTests.java`, `docs/testing/veh-02.md` |

VEH-02 sử dụng nguyên trạng Entity, security và migration V3. Phí gửi xe nằm ngoài phạm vi.

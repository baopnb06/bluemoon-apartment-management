# UAT · Quản lý căn hộ

Kiểm thử ngày 10/12/2026 trên nhánh `feature/v1.1.0-enhancements`, từ HEAD `cbeb085`. Màn quản lý thống nhất ở `/admin/apartment`.

## Nguyên nhân gốc

- **A0001 lệch số cư dân.** Truy vấn chỉ đọc trên database local xác nhận A0001 có một liên kết trong `apartment_residents`, một liên kết tương ứng trong `resident_apartment_numbers` và không có membership V3 đang hiệu lực. Hộp **Resident List** cũ đọc liên kết legacy. Chi tiết căn hộ đếm từ `households` và `memberships` theo ngày Việt Nam, với ngày kết thúc nằm ngoài khoảng hiệu lực. Hai con số từng thể hiện hai loại dữ liệu khác nhau.
- **Xóa căn trống gặp lỗi SQL.** Logic cũ truy vấn `vehicles.apartment_id`, `parking_rentals.apartment_id` và `bills.apartment_id`. Schema hiện tại gắn xe và hợp đồng với hộ, còn khoản thu cũ lưu `apartment_number`. Khi căn không có hộ và vượt qua các điều kiện kiểm tra đầu tiên, SQL gặp cột không tồn tại.

## Thay đổi

- Danh sách, hồ sơ nhân khẩu theo bộ lọc và chi tiết căn hộ dùng hộ và membership đang hiệu lực. Chi tiết hiển thị mã hộ và cư dân. Căn chỉ còn liên kết cũ có thông báo để Ban quản trị đối chiếu, với số cư dân đang ở vẫn lấy từ V3. Hồ sơ A0001 được giữ nguyên trong database local.
- Xóa căn hộ dùng khóa giao dịch và xác nhận trước khi gửi. Phòng, hộ hiện tại hoặc đã kết thúc, hóa đơn, khoản thu theo mã căn, yêu cầu cư dân và các liên kết legacy đều được kiểm tra. Xóa thành công làm mới danh sách, trang hiện tại và thống kê theo bộ lọc.
- Màn chính giữ các thao tác thêm, sửa, xóa, quản lý phòng, tìm kiếm, lọc, phân trang và cập nhật trạng thái nhiều căn trên trang. Loại căn chưa xác định được giữ khi mở và lưu biểu mẫu.

## Mã đã gỡ và tệp chính đã sửa

| Phạm vi | Mã đã gỡ hoặc sửa |
| --- | --- |
| Màn quản lý cũ | Gỡ `ApartmentTable.js`, `ApartmentModal.js`, `ColumnsData.js`, `FilterModal.js` trong `FrontEnd/src/views/admin/apartment`. Gỡ tab legacy và luồng Import/Export cũ trong `index.jsx`. |
| Bản sao không còn route hoạt động | Gỡ các bản sao `AppartmentTable`, `AppartmentModal`, `AppartmentIconButton` trong `admin/dataTables` và `user/dataTables`, cùng `ModifiedApartmentModal`. Gỡ các lời gọi liên quan khỏi hai index và `NFT.js`. Gỡ `BatchBillCreation.jsx` đã ngừng được gắn vào route, vốn còn gọi API danh sách căn hộ cũ. |
| API legacy | Gỡ `AdminListApartmentController.java`, `ApartmentAPIController.java`, `ApartmentDTO.java` và các phương thức CRUD/lọc dành riêng cho luồng cũ. Gỡ rule của đường dẫn `/api/apartments/**`. Cập nhật hàng loạt chuyển sang `POST /api/admin/apartments/batch-update-status`. |
| Màn chính và hợp đồng dữ liệu | Sửa `ApartmentRoomsPanel.jsx`, `AdminApartmentController.java`, `AdminApartmentRoomService.java`, `AdminResidentService.java`, `Res02Dtos.java` và `ApartmentRepository.java`. |
| Hồi quy | Cập nhật `Res02HttpTests.java`, `HouseholdHttpTests.java`, `AccountAdministrationHttpTests.java`, `scripts/smoke-test.ps1` và kế hoạch smoke để sử dụng API hiện hành. |

Kiểm tra nơi sử dụng trong mã nguồn cho thấy không có dependency cài đặt riêng chỉ phục vụ phần bị gỡ. Các bảng và dịch vụ tương thích còn được hồ sơ, tài khoản hoặc thu phí sử dụng tiếp tục được giữ.

## Kết quả kiểm thử lại

Maven và UAT dùng MySQL **8.4.13** riêng, schema `bm_apt_tests` và `bm_apt_qa`. Flyway xác thực checksum V1–V3. Kiểm tra A0001 trên database local chỉ thực hiện truy vấn đọc.

| Phạm vi | Kết quả |
| --- | --- |
| Maven | `verify` **167/167 PASS**, gồm kiểm thử hồi quy SMTP, OTP và VietQR. Chạy lại `Res02HttpTests` và `HouseholdHttpTests` sau bước dọn mã, **12/12 PASS**. |
| Frontend | Production build **PASS**, còn cảnh báo ESLint. |
| Chrome | **5/5 nhóm PASS** với production bundle và API thật. Đã kiểm Dashboard, màn thống nhất, tìm kiếm, lọc, phân trang, tạo/sửa căn, phát hiện mã trùng, đổi trạng thái theo lô, thêm/sửa/hủy sửa/xóa phòng, xác nhận xóa căn và cập nhật thống kê sau xóa. |
| Cư trú V3 | **PASS**. Tạo hồ sơ nhân khẩu, tạo hộ, thêm thành viên, kết thúc membership ở hộ cũ, thêm ở hộ mới và kết thúc cư trú. Ở mỗi mốc, danh sách căn hộ, chi tiết căn và danh sách nhân khẩu lọc theo căn trả cùng tập cư dân đang hiệu lực. |
| Bảo toàn dữ liệu | **PASS**. Căn có phòng, hộ đã kết thúc, liên kết cư dân legacy hoặc khoản thu legacy bị từ chối xóa. Căn không có tham chiếu xóa được. Hai API danh sách legacy trả 404 với JWT Admin. |
| Dashboard, thống kê và thu phí | **PASS**. Dashboard mở trong Chrome. Căn đã xóa biến mất khỏi danh sách chọn của hộ. Lập khoản UC004, phát hành hóa đơn và đối chiếu công nợ **230.000 ₫**. Xóa căn trống khác giữ nguyên kết quả tài chính của hộ thử nghiệm. |
| VietQR | **PASS** qua API UAT. Hóa đơn **230.000 ₫** vẫn tạo được QR và mã `BMHD` đúng, số payment vẫn bằng 0. UAT dùng cấu hình ngân hàng giả. Gmail và ứng dụng ngân hàng thực tế nằm ngoài lượt kiểm thử này. |

### Minh chứng Chrome

- [Màn quản lý thống nhất](../evidence/uat-apartments/unified.png)
- [Chỉnh sửa phòng](../evidence/uat-apartments/room.png)
- [Thông báo đối chiếu liên kết cư trú cũ](../evidence/uat-apartments/legacy-reconciliation.png)
- [Từ chối xóa căn có lịch sử cư trú](../evidence/uat-apartments/protected-delete.png)

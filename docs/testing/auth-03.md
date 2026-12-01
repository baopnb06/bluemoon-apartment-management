# Kiểm thử AUTH-03 · Quản trị tài khoản và phân quyền

Phạm vi theo [issue #15](https://github.com/baopnb06/bluemoon-apartment-management/issues/15), [phân công AUTH-03](../assignments/13-phan-cong-khoi-auth.md) và [hợp đồng tích hợp](../assignments/team-integration-contract.md). Nhánh bắt đầu sau khi AUTH-02 merge.

## Hợp đồng triển khai

- Principal phía server là `AccountPrincipal`, gồm `userId`, `residentId`, `username`, `role` và `active`. JWT vẫn dùng subject/role hiện có. Mỗi request có JWT đối chiếu tài khoản active và quyền hiện tại trong DB. Thiếu token hoặc token bị từ chối trả HTTP 401 trên API tài khoản và API cư dân được bảo vệ. Tài khoản đã xác thực nhưng thiếu quyền nhận 403.
- Admin thường quản trị tài khoản cư dân. Chỉ admin được cấu hình qua `app.admin.username` có thể cấp/thu quyền admin và quản trị admin khác. Backend chặn tự đổi role hoặc tự vô hiệu hóa. Các thao tác thay đổi role/trạng thái khóa tập admin active để bảo toàn admin cuối cùng. Thao tác batch ghi atomically.
- Giữ tài khoản và liên kết cư dân khi vô hiệu hóa. Các route xóa tài khoản cũ dùng hành vi vô hiệu hóa để tương thích với client cũ. Giao diện hiện thao tác kích hoạt/vô hiệu hóa và quyền chỉnh sửa do server trả về. DTO danh sách và chi tiết không chứa mật khẩu/hash.
- Cư dân chỉ đọc hồ sơ của mình. Quyền xem căn hộ theo membership và hộ hiệu lực trên V3. Tài khoản cư dân chưa có lịch sử membership dùng liên kết căn hộ legacy. Biên hóa đơn V3 kiểm tra hộ, legacy dùng liên kết căn hộ tương ứng. Đổi mật khẩu chỉ áp dụng cho tài khoản của principal ở các route cũ. Schema và migration V3 giữ nguyên.

## Kiểm thử

Backend dùng MySQL Community 8.0.44 sandbox trên Windows và Flyway V1–V3. Không bật seed hoặc bootstrap. Từ `Backend/`, cấu hình kết nối sandbox theo [README](../../README.md) rồi chạy:

```powershell
.\mvnw.cmd -B test
```

Kết quả cuối **52 ca PASS, 0 lỗi, 0 bỏ qua** [LOG]. Trong đó, 5 ca AUTH-03 dùng MockMvc với Spring Security và MySQL để kiểm tra tìm kiếm tài khoản, DTO, 401/403, giới hạn role, batch nguyên tử, vô hiệu hóa và giữ lịch sử, JWT cũ, phạm vi hồ sơ/căn hộ và ưu tiên membership V3.

Từ `FrontEnd/`, chạy `npm.cmd run build`. Build thành công với cảnh báo lint sẵn có [LOG]. Kiểm tra bản build trong jsdom với API giả lập xác nhận cư dân được chuyển khỏi route admin, danh sách tài khoản hiển thị với quyền sửa do API trả về và giao diện dùng vô hiệu hóa thay cho thao tác xóa cứng [LOG].

## Giới hạn

AUTH-03 kiểm tra trạng thái tài khoản tại từng request. Token chưa hết hạn có thể dùng lại nếu tài khoản được kích hoạt lại và role vẫn khớp. Chính sách thu hồi token dài hạn và dữ liệu lịch sử của các module khác cần chốt riêng. Sandbox dùng MySQL 8.0.44 local.

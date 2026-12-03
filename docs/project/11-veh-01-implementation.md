# VEH-01 — Quản lý phương tiện

Issue #8, branch `feature/8-vehicles`, Sprint 1, dự kiến hạn 02/12/2026. Chủ trì: Leader.

## Phạm vi
- Danh sách, chi tiết, tìm kiếm biển số, lọc loại xe/hộ/trạng thái hiệu lực; đăng ký, chỉnh sửa thông tin hợp lệ và kết thúc đăng ký.
- Backend DTO, validation, Service, Controller, Repository queries; Frontend tích hợp giao diện quản trị hiện có; kiểm thử.
- Không làm phí gửi xe, CRUD bãi đỗ, hợp đồng thuê hoặc thay đổi schema trong nhiệm vụ này. Kiểm tra hợp đồng thuê hiện hữu trước khi kết thúc đăng ký.

## Hợp đồng dữ liệu V3
Bảng `vehicles`: `id` BIGINT PK auto_increment; `household_id` FK bắt buộc; `registered_by_membership_id` nullable, FK ghép cùng hộ; `license_plate` VARCHAR(20) ASCII chuẩn hóa; `vehicle_type` MOTORBIKE/CAR; `registered_from` DATE; `registered_until` DATE nullable; `open_license_plate` generated, không ghi từ Java. UNIQUE biển số mở và cặp biển số/ngày bắt đầu. `households`, `memberships`, `parking_rentals` là nguồn liên quan. Đọc trực tiếp database-contract.md và inventory hiện hành.

## Quy tắc
- Chuẩn hóa biển số chữ hoa, bỏ dấu phân cách hợp lệ; từ chối ký tự không hợp lệ, kiểm tra độ dài theo schema.
- Khoảng nửa mở [start,end); end phải sau start; kiểm tra hộ và người đăng ký có hiệu lực trong phạm vi đăng ký theo hợp đồng. Trạng thái suy ra theo ngày, không thêm cột.
- Kiểm tra trùng khoảng thời gian của cùng biển số, kể cả khoảng hữu hạn. Dùng transaction và locking phù hợp MySQL, kiểm thử đồng thời thực tế; không chỉ exists rồi insert. Nếu chưa chứng minh được locking thì báo blocker.
- Kết thúc đăng ký thay vì xóa cứng; không làm sai lịch sử hoặc hợp đồng đỗ đang hiệu lực/chồng lấn. Không cho sửa hồi tố làm sai lịch sử, chuyển hộ/biển số/loại xe bằng kết thúc và tạo đăng ký mới khi phù hợp.
- Quyền admin theo cơ chế security hiện hành, không mở endpoint công khai; quyền cư dân nếu được triển khai phải giới hạn theo hộ và không tin ID từ client. Phối hợp Khôi, không tự sửa security chung.
- Tiền phí không thuộc phạm vi. Không sửa V1/V2/V3, không bật ddl-auto=update.

## Prompt Codex
Đọc tài liệu này, docs/design/database-contract.md, database-physical-inventory.md và source V3 hiện tại. Kiểm tra branch, working tree, API convention, Vehicle/VehicleRepository hiện có, security và UI. Triển khai end-to-end VEH-01 trên branch riêng, tái sử dụng Entity/Repository/Chakra UI/Axios. DTO không expose Entity trực tiếp. Đề xuất đường dẫn API theo convention hiện tại (ví dụ GET/POST /api/vehicles, GET/PUT /api/vehicles/{id}, PATCH /api/vehicles/{id}/end-registration); dùng status 400 input sai, 404 không tồn tại, 409 xung đột, 401/403 theo cơ chế bảo mật. Không chỉnh sửa module của người khác ngoài thay đổi tích hợp tối thiểu, ghi rõ nếu cần. Không thay migration/schema. Không dùng DB chính để test destructive; dùng DB thử nghiệm V3 và seed giả lập. Kiểm tra danh sách, lọc, đăng ký hợp lệ, chuẩn hóa, hộ sai, membership sai hộ/hiệu lực, ngày sai, loại xe sai, trùng biển số và overlap, đồng thời, kết thúc đăng ký, hợp đồng đỗ xung đột, quyền truy cập và lỗi UI. Chạy Maven test, frontend build và smoke test API/UI nếu môi trường hỗ trợ. Ghi kết quả thực tế và cách tái hiện vào docs/testing/veh-01.md; liệt kê file thay đổi, giới hạn và bằng chứng. Không commit/push/merge. Nếu cần thay đổi schema hoặc security chung, báo Leader thay vì tự làm.

## Nghiệm thu
- Quản trị viên thao tác được từ UI, dữ liệu phản ánh trên MySQL V3.
- Không mất lịch sử, không trùng khoảng đăng ký, không truy cập trái phép.
- Backend test và frontend build thành công hoặc báo rõ blocker; có bằng chứng HTTP/UI và DB đã ẩn thông tin nhạy cảm.
- PR liên kết #8; review, testing rồi merge; chỉ đóng Issue khi đạt tiêu chí.

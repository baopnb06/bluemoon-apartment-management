# VEH-02 — Quản lý vị trí đỗ xe và hợp đồng thuê

## Quản lý nhiệm vụ
- Parent: Epic #4; phụ thuộc VEH-01 (#8) đã merge.
- Sprint 1; P0; 5 SP và hạn 03/12/2026 (đề xuất).
- Owner: Leader; branch `feature/veh-02-parking`.
- Phạm vi: Backend, Frontend, kiểm thử; chưa tính phí gửi xe.

## Hợp đồng dữ liệu
Đọc migration V1–V3, database-contract.md, physical inventory và mã VEH-01 thực tế trước khi code. Không sửa migration đã áp dụng, schema hoặc Entity dùng chung. Dùng parking_lots, parking_rentals, vehicles, households, memberships. Giữ ID BIGINT dưới dạng chuỗi ở API như VEH-01. Ngày nghiệp vụ Asia/Ho_Chi_Minh; khoảng [start,end). Kiểm tra tên trường và enum theo source.

## Nghiệp vụ
- Vị trí: danh sách, chi tiết, tạo, sửa thông tin không phá lịch sử, tìm kiếm, lọc loại xe và trạng thái. Mã vị trí duy nhất. AVAILABLE/OUT_OF_SERVICE là trạng thái vận hành, không phải trạng thái chiếm chỗ. Không xóa cứng lịch sử. Không đổi loại hoặc ngừng sử dụng nếu xung đột hợp đồng hiện tại/tương lai; trả 409.
- Hợp đồng: danh sách, chi tiết, đăng ký/đặt chỗ, kích hoạt, kết thúc, hủy phù hợp trạng thái RESERVED/ACTIVE/ENDED/CANCELLED. Xác định quy tắc chuyển trạng thái và ngày rõ ràng; không cho sửa hồi tố lịch sử; hủy chỉ khi chưa phát sinh sử dụng. Không giả định tự động chuyển trạng thái nếu chưa có cơ chế thực thi; hiển thị hiệu lực theo ngày và trạng thái nhất quán.
- Xe và hộ phải khớp, loại xe đúng, thời hạn thuê nằm trong khoảng đăng ký xe và hiệu lực hộ; kiểm tra thành viên nếu có liên quan theo contract. Khoảng hữu hạn liền kề được phép, chồng lấn bị từ chối; bỏ qua hợp đồng CANCELLED khi kiểm tra overlap. Không cho một xe thuê hai vị trí hoặc một vị trí có hai xe trong khoảng chồng lấn.
- Transaction: khóa xe trước khi đọc/ghi hợp đồng, phối hợp thứ tự khóa với VehicleService; khóa vị trí và các dòng liên quan theo thứ tự ổn định. Kiểm tra lại sau khóa bằng locking/current reads phù hợp isolation. Kiểm tra cạnh tranh với thao tác kết thúc đăng ký xe, ngừng vị trí, hai yêu cầu thuê cùng vị trí/xe. Xử lý deadlock/retry có giới hạn và constraint violation phù hợp. Không chỉ dựa vào generated unique cho khoảng hữu hạn.

## API/UI
Đề xuất prefix `/api/admin/parking-lots` và `/api/admin/parking-rentals`; đối chiếu convention và CORS trước khi chọn method. GET list/detail, POST create, PUT update và PUT actions cho activate/end/cancel nếu phù hợp. DTO, validation, pagination, 400/404/409 theo VEH-01, ROLE_ADMIN cho toàn bộ endpoint kể cả lookup. Không trả trực tiếp Entity hoặc dữ liệu nhạy cảm.
UI theo Chakra/Horizon hiện tại: quản lý vị trí và hợp đồng, tìm kiếm/lọc, chọn xe/hộ, chọn ngày, xem lịch sử, lỗi nghiệp vụ rõ ràng; loading/empty/error states; không dùng mock data trong tính năng thật. Hiển thị vị trí trống theo khoảng ngày truy vấn, không đồng nhất AVAILABLE với trống. Giữ route/menu và module khác nguyên vẹn ngoài tích hợp cần thiết.

## Kiểm thử và nghiệm thu
- Fresh V1–V3, Hibernate validate; chạy trên MySQL 8.4 riêng, không đụng DB chính. Maven tests, frontend build, browser smoke.
- CRUD vị trí, duplicate code, loại xe sai, vị trí ngừng sử dụng, hợp đồng hợp lệ/sai hộ/sai ngày/ngoài hiệu lực; overlap hữu hạn/mở, liền kề; hủy/kết thúc và bảo toàn lịch sử.
- Concurrent same lot/different vehicles; same vehicle/different lots; finite overlap; cạnh tranh với kết thúc xe hoặc ngừng vị trí; xác nhận DB không có bản ghi trái quy tắc.
- Admin được phép; resident/anonymous bị chặn; kiểm tra CORS, UI thực tế. Regression VEH-01.
- Báo cáo `docs/testing/veh-02.md` ghi môi trường, số test thực tế, PASS/FAIL, cách tái hiện, hạn chế, bằng chứng không chứa secret. Không tuyên bố PASS nếu chưa chạy.

## Prompt Codex
Thực hiện VEH-02 theo tài liệu này. Đọc code VEH-01, schema và contract V3 trước khi triển khai. Làm Backend, Frontend và test hoàn chỉnh; tuân thủ khóa giao dịch, bảo toàn lịch sử và phân quyền. Nếu schema/contract không đủ thì báo rõ blocker, không tự sửa. Không triển khai phí gửi xe hay sửa module người khác. Chạy kiểm thử trên DB riêng, ưu tiên đúng MySQL 8.4; ghi báo cáo thực tế và danh sách file thay đổi. Không commit, push, merge, không reset DB chính.

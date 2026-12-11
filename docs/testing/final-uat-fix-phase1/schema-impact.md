# Tác động schema · Phase 1

V4 đã được phê duyệt về nguyên tắc và triển khai trên MySQL QA riêng. [Migration V4](../../../Backend/src/main/resources/db/migration/V4__financial_lifecycle.sql) · [Hợp đồng dữ liệu](../../design/database-contract.md)

| Phạm vi | Thay đổi |
| --- | --- |
| UAT-034 | Bill riêng có `ad_hoc=1` và khóa nguồn UUID. Chỉ chuyển các bill UC004 cũ có nguồn khớp định dạng. UNIQUE của `source_key` và đợt theo kỳ vẫn giữ. UNIQUE mới trên `campaign_id, recurring_household_id` tiếp tục chặn sinh trùng định kỳ, kể cả sau khi hủy. |
| UAT-035 | Thêm trạng thái `CANCELLED` cùng lý do, người thực hiện và thời điểm hủy. CHECK yêu cầu metadata đầy đủ và bill đã bỏ liên kết hóa đơn. Backend kiểm tra quyền, trạng thái và payment trước khi chuyển trạng thái. |
| UAT-036 và lập lại hóa đơn | Thêm `cancelled_invoice_lines` lưu snapshot theo cặp hóa đơn/khoản thu, với FK ghép kiểm tra cùng hộ. V4 sao lưu các dòng thuộc hóa đơn đã hủy. Chỉ giải phóng liên kết ở các khoản chưa thanh toán, không có giao dịch trực tiếp hoặc giao dịch của hóa đơn. Các liên kết bất thường được giữ để đối soát. Sau V4, snapshot và gỡ liên kết xảy ra cùng transaction. |
| Danh mục phí | Thêm ba quỹ tự nguyện có mã riêng. Danh mục giữ cả quỹ chung, hai loại phí riêng và các mã tùy chỉnh. Giữ đơn giá, số tiền đã phát hành và các tên đã tùy chỉnh. |

QA nâng cấp từ V3 có một hóa đơn hủy 500.000 đ và một hóa đơn đã thanh toán 500.000 đ. Sau V4, snapshot của hóa đơn hủy vẫn đủ 500.000 đ và bill chưa thanh toán có thể lập lại. Hóa đơn đã thanh toán và giao dịch 500.000 đ giữ nguyên. SQL ghi nhận đủ 10 loại nền tảng. Checksum V1–V3 trước và sau lần lượt là `33931021`, `2054242632`, `-459997647`.

Trước khi triển khai DB chính, sao lưu và đối chiếu tổng tiền, khóa nguồn, lịch sử hóa đơn, payment và danh sách liên kết hủy còn bất thường. V4 chỉ chạy trên QA trong lượt này. Khảo sát chỉ đọc trên DB cấu hình local thấy một đợt phí ô tô cũ có đơn giá 10.000 đ. Cần xác minh nghiệp vụ của đợt đó trước mọi điều chỉnh dữ liệu. V4 giữ nguyên đơn giá và snapshot đã phát hành.

## Hồ sơ quản trị kỹ thuật · UAT-010

Nhận diện theo liên kết hồ sơ của tài khoản bootstrap được cấu hình. SQL chỉ đọc phát hiện một membership đang hiệu lực, không có biến động cư trú hoặc liên kết căn legacy. Lượt này giữ nguyên membership. Ban quản lý cần xác nhận ngày hiệu lực và đối chiếu các thống kê, đợt phí liên quan trước khi kết thúc membership bằng nghiệp vụ hiện có.

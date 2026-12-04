# VEH-03 — Monthly Parking Fee Calculation

## 1. Phạm vi
Leader; Epic #4; Sprint 1; P0; 5 SP; hạn đề xuất 04/12/2026. Phụ thuộc VEH-01, VEH-02 và FEE-01 (#7). Không sửa migration V1–V3, không tạo hệ thống thu phí thứ hai.

## 2. Quy tắc nghiệp vụ đề xuất cần Hiếu xác nhận
- Kỳ là YearMonth YYYY-MM; dùng ngày đầu tháng cho billing_month, múi giờ Asia/Ho_Chi_Minh.
- MVP đề xuất chốt theo ngày đầu tháng: xe có đăng ký và hợp đồng thuê hợp lệ, đã kích hoạt (ACTIVE hoặc lịch sử ENDED chứng minh đã kích hoạt) bao phủ ngày chốt. Khoảng nửa mở [start,end); không tính CANCELLED hoặc RESERVED chưa kích hoạt. Kiểm tra khả năng phân biệt ENDED đã kích hoạt từ dữ liệu thực tế; nếu không đủ chứng cứ, báo blocker thay vì suy diễn. Hợp đồng lịch sử phải được xét theo kỳ, không chỉ trạng thái hiện tại.
- Mỗi xe tối đa một lần mỗi kỳ; xác định hộ chịu phí từ dữ liệu hiệu lực tại ngày chốt. Không tính theo số dòng hợp đồng. Không prorate MVP; xe phát sinh sau ngày chốt chuyển sang kỳ tiếp theo nếu đủ điều kiện. Chính sách này cần xác nhận vì đề bài có thể yêu cầu tính mọi xe đăng ký thay vì chỉ xe thuê chỗ.
- Mức tham khảo: MOTORBIKE 70000 VND/tháng, CAR 1200000 VND/tháng (cách diễn giải đề bài cần xác nhận). Lấy đơn giá từ cấu hình/đợt thu hợp lệ thuộc FEE-01, không hard-code mức tiền để phát hành. BigDecimal, VND nguyên, không dùng double. Nếu thiếu giá hoặc chiến dịch hợp lệ, không phát hành.
- Tách nhóm theo hộ và loại xe; đối chiếu mã fee_types và mô hình campaign thực tế, không tự đặt mã mới. Nếu cùng campaign chỉ cho một bill mỗi hộ thì không phát hành hai bill trái unique constraint; thống nhất cách biểu diễn hai đơn giá với Hiếu trước khi ghi.
- Ví dụ: 2 xe máy + 1 ô tô đủ điều kiện, theo mức tham khảo = 1340000 VND.

## 3. Ranh giới tích hợp
Leader sở hữu truy vấn eligibility, tính toán, preview và UI. Hiếu sở hữu fee_types, fee_campaigns, bills, invoices, payments, thông báo phát hành. Đọc docs/design/database-contract.md, docs/assignments/team-integration-contract.md và source hiện hành. Thống nhất chữ ký Java thực tế với Hiếu, không tự tạo service trùng.

Đầu vào tích hợp đề xuất: campaignId, feeTypeCode, billingMonth, householdId, apartmentId/apartmentNumber, quantity, unitPriceSnapshot, amountDue, sourceKey ổn định. Hiếu xác nhận cách biểu diễn nhóm loại xe, dữ liệu snapshot, giao dịch và thông báo. Kết quả billId và trạng thái CREATED/EXISTING hoặc conflict; cùng khóa và dữ liệu trả bản ghi cũ, khác dữ liệu báo conflict. Không ghi trực tiếp bills, invoice, payment từ module vehicle. Không tự sửa khoản đã phát hành khi xe hoặc giá thay đổi.

Nếu service FEE-01 chưa có: làm calculator và preview độc lập, kiểm thử bằng test double nếu cần; nút phát hành phải bị vô hiệu hóa hoặc trả lỗi rõ ràng, không báo thành công giả. Tích hợp thực tế sau khi service được merge; chưa đóng Issue nếu thiếu phần tích hợp bắt buộc.

## 4. API/UI đề xuất
Đối chiếu convention hiện hành. GET /api/admin/parking-fees/preview?month=YYYY-MM (có thể cần campaign ID); POST /api/admin/parking-fees/issue (chỉ khi hợp đồng FEE-01 sẵn sàng). Admin-only, dùng DTO, kiểm tra month, campaign, quyền. Backend tự tính lại khi phát hành, không tin số tiền từ client. Nếu preview đã thay đổi thì yêu cầu xác nhận lại. Không làm GET có side effect. UI Chakra hiện tại: chọn kỳ, trạng thái campaign, đơn giá, bảng hộ/căn hộ, số xe mỗi loại, tổng tiền, trạng thái khoản thu, cảnh báo thiếu dữ liệu; loading/error/empty; nút phát hành có xác nhận. Điều phối routes.js với team.

## 5. Transaction và nhất quán
- Tái sử dụng cơ chế khóa và thứ tự khóa của VEH-01/02 và FEE-01, thống nhất thứ tự liên module trước khi ghi. Không tự thêm cơ chế lock mâu thuẫn. Kiểm tra eligibility tại thời điểm phát hành; snapshot số lượng và giá. Chống race khi phát hành đồng thời bằng khóa/idempotency và constraint V3; không dựa vào kiểm tra tồn tại đơn thuần.
- Thống nhất đơn vị atomic với Hiếu: tối thiểu từng bill và side effects của nó cùng transaction; nếu batch có thể thành công một phần thì trả kết quả từng hộ, retry an toàn và không báo toàn bộ thành công. Nếu không thống nhất được thì dừng phần ghi.
- Không xóa lịch sử; không phát hành trên DB chính khi test. Không sửa legacy bill trực tiếp.

## 6. Kiểm thử nghiệm thu
1. Hộ có 2 xe máy + 1 ô tô, tổng đúng theo đơn giá cấu hình.
2. Xe bắt đầu đúng ngày chốt được tính; kết thúc đúng ngày chốt không tính; bắt đầu sau ngày chốt không tính theo chính sách đề xuất.
3. Hợp đồng CANCELLED/RESERVED chưa kích hoạt không tính; ENDED có hiệu lực tại kỳ lịch sử được xử lý đúng khi đủ chứng cứ.
4. Xe/hộ không hợp lệ, thiếu campaign/giá, tháng sai: lỗi rõ ràng, không ghi bill.
5. Nhiều hợp đồng không tính trùng xe; hộ không có xe không tạo khoản thu 0 (trừ chính sách được xác nhận khác).
6. Preview không ghi DB; số tiền client bị sửa không được tin cậy.
7. Retry cùng dữ liệu không tạo trùng; khác dữ liệu báo conflict; hai lần phát hành đồng thời không tạo trùng.
8. Thay đổi giá/xe sau phát hành không ghi đè snapshot cũ.
9. ROLE_USER và anonymous không truy cập API admin; test quyền theo security hiện hành.
10. Regression VEH-01/02 và FEE-01 nếu đã tích hợp; Maven toàn bộ, frontend build, smoke Chrome, DB MySQL 8.4 riêng.
11. Nếu chưa có FEE-01, ghi rõ integration pending, không đánh PASS cho phần phát hành thật.

## 7. Prompt Coding Agent
Đọc tài liệu này, schema V3, integration contract và source VEH-01/02, FEE-01 hiện hành. Triển khai calculator, preview, UI và tests; chỉ triển khai phát hành thật khi xác nhận hợp đồng với Hiếu và các chính sách ngày chốt, eligibility, giá, mapping campaign. Kiểm tra các ràng buộc unique/cột snapshot thực tế. Không tự thay schema, không hard-code giá phát hành, không ghi trực tiếp bills. Báo blocker nếu thiếu dữ liệu hoặc service. Chạy tests trên MySQL 8.4 riêng, không reset DB chính. Lưu docs/testing/veh-03.md gồm môi trường, lệnh, kết quả thật, evidence, hạn chế và cách tái hiện. Không commit/push/merge.

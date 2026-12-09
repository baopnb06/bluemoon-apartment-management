# VEH-03 — Monthly Parking Fee Calculation

## 1. Phạm vi
Leader; Epic #4. Phí theo đăng ký thuộc VEH-01 và phát hành qua FEE-01. VEH-02 quản lý thuê vị trí đỗ. [Đề bài trang 7–8](Tai%20lieu%20bai%20tap%20%282%29.pdf) · [Kết quả retest](../testing/final-qa-retest.md)

## 2. Quy tắc tính phí
- Kỳ là YearMonth YYYY-MM; dùng ngày đầu tháng cho billing_month, múi giờ Asia/Ho_Chi_Minh.
- Hộ và đăng ký phương tiện phải có hiệu lực tại ngày đầu kỳ, theo khoảng `[start,end)`. Hộ có xe chưa thuê chỗ vẫn nằm trong diện thu. Trạng thái và số hợp đồng thuê không tham gia phép tính.
- Mỗi biển số chuẩn hóa được tính một lần. Khi chuyển hộ đúng ngày chốt, hộ mới chịu phí. Với dữ liệu lịch sử có nhiều đăng ký hiệu lực cùng biển số, ưu tiên ngày bắt đầu mới nhất. Xe phát sinh sau ngày chốt được xét ở kỳ sau, không chia phí theo ngày.
- Đổi thời hạn đăng ký qua API bị chặn nếu rút ngắn khoảng hiệu lực qua ngày chốt đã có bill gửi xe cho hộ và loại xe đó. Trường hợp cần điều chỉnh kỳ đã phát hành phải được đối soát trước. Snapshot số lượng, đơn giá và số tiền của bill cũ được giữ nguyên.
- Đơn giá phát hành lấy từ campaign FEE-01 theo từng loại xe. Cấu hình tham khảo cho preview khi chưa có campaign là 70.000 ₫/xe máy/tháng và 1.200.000 ₫/ô tô/tháng. Bản PDF lặp đơn vị ở giá ô tô. Số tiền dùng `BigDecimal`, VND nguyên.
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
2. Xe bắt đầu đúng ngày chốt được tính. Xe kết thúc đúng ngày chốt hoặc bắt đầu sau ngày chốt bị loại.
3. Đăng ký hiệu lực được tính dù chưa có hợp đồng hoặc có hợp đồng ở bất kỳ trạng thái nào. Chuyển đăng ký đúng mốc chốt chỉ tính ở hộ mới.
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

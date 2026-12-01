# BlueMoon — Phân công Hiếu: Fee, Payment & Statistics

## 1. Thông tin

- Epic: #3. Assignee: Hiếu. Schema V3 đã thống nhất.
- Sprint 1: 30/11–04/12/2026; Sprint 2: 05–09/12/2026.
- Lịch và Story Points dưới đây là đề xuất; xác nhận khả năng thực hiện với Leader. Không đánh dấu hoàn thành khi chưa nghiệm thu.
- FEE-01 (#7) đã tồn tại; không tạo trùng. Các Issue khác tạo dưới Epic #3.

| Issue | Sprint | Deadline | Priority | SP | Branch |
|---|---|---|---|---|---|
| FEE-01 | 1 | 03/12 | P0 | 5 | feature/7-fee-campaigns |
| FEE-02 | 1 | 04/12 | P0 | 3 | feature/fee-02-contributions |
| FEE-03 | 1 | 04/12 | P0 | 5 | feature/fee-03-invoices |
| FEE-04 | 2 | 06/12 | P0 | 5 | feature/fee-04-payments |
| FEE-05 | 2 | 07/12 | P1 | 3 | feature/fee-05-notifications |
| FEE-06 | 2 | 08/12 | P0 | 5 | feature/fee-06-statistics |

## 2. Quy định chung

Đọc README, docs/design/database-contract.md, database-final-audit.md, database-physical-inventory.md và source hiện tại. Dùng Entity, Enum, Repository V3; không sửa migration đã áp dụng, không bật ddl-auto=update. Nếu schema thiếu thì báo Leader. Không reset DB chính. Mỗi Issue một PR, Backend + Frontend + test; chỉ admin quản trị thu phí; cư dân chỉ đọc dữ liệu thuộc quyền của mình. Không dùng dữ liệu cư dân thật trong fixture/log. Tiền VND dùng BigDecimal DECIMAL(15,0), làm tròn HALF_UP một lần lúc phát hành; không dùng double cho nghiệp vụ mới. Tháng YYYY-MM ở API, ngày đầu tháng trong DB, múi giờ Việt Nam. Kiểm tra lại tên trường theo source thực tế.

## 3. Description cho từng GitHub Issue

### FEE-01 — Implement fee campaigns and monthly calculation (#7)

**Objective:** Quản lý loại phí, đợt thu, phát hành khoản thu bắt buộc theo tháng và cung cấp hợp đồng dùng chung cho module phương tiện, tiện ích.

**Acceptance criteria**
- [ ] CRUD phù hợp cho fee_types và fee_campaigns; trạng thái DRAFT/OPEN/CLOSED/CANCELLED theo contract; giữ lịch sử, không xóa khoản đã phát hành.
- [ ] Phí dịch vụ theo diện tích và phí quản lý theo diện tích; cấu hình mức phí, kỳ, hạn thu; kiểm tra giá và diện tích hợp lệ. Mức cụ thể phải được Leader duyệt theo đề bài, không tự đặt mặc định tùy ý.
- [ ] Preview số hộ, diện tích, đơn giá, số tiền; phát hành có xác nhận; snapshot diện tích, đơn giá, kỳ và hộ tại thời điểm tính.
- [ ] Dùng khóa nghiệp vụ campaign + household và source_key; retry cùng nội dung trả kết quả cũ, nội dung khác báo conflict; transaction và test song song.
- [ ] Thống nhất interface phát hành bill cho VEH-03 và UTL-01 với Leader trước khi code tích hợp; không tạo hai hệ thống phát hành phí.
- [ ] Thống nhất với Hoàng Anh hộ chịu phí, diện tích và mốc hiệu lực. Đề xuất MVP ngày đầu tháng, không prorate; căn trống chưa có hộ phải được Leader quyết định rõ, không âm thầm bỏ qua hay tạo hộ giả.
- [ ] UI danh sách, tạo/sửa đợt thu, preview, phát hành; validation, phân quyền, lỗi rõ ràng.
- [ ] Test số tiền, thiếu dữ liệu, trạng thái sai, retry, concurrency, rollback; báo cáo docs/testing/fee-01.md.

**Prompt Coding Agent:** Đọc contract V3 và source, thực hiện FEE-01 theo acceptance criteria. Ưu tiên interface phát hành dùng chung và test của nó. Báo cáo chính xác signature và quy tắc idempotency cho Leader. Không tự thay schema hoặc module khác. Test trên MySQL 8.4 riêng, Maven và frontend build, smoke UI. Không commit/push/merge.

### FEE-02 — Implement voluntary contribution management

**Objective:** Quản lý đợt đóng góp tự nguyện, đối tượng tham gia và lịch sử đóng góp.

**Acceptance criteria**
- [ ] Tạo, xem, sửa đợt đóng góp theo fee_types/fee_campaigns VOLUNTARY và OPEN_CONTRIBUTION; mục tiêu thu tùy chọn, thời hạn và trạng thái hợp lệ.
- [ ] Biểu diễn tham gia bằng bills/payments theo contract V3, không tạo bảng Contribution trùng chức năng. Khoản tự nguyện không có amount_due bắt buộc.
- [ ] Không đưa số tiền chưa đóng góp thành công nợ bắt buộc; không cưỡng ép mỗi hộ phải nộp.
- [ ] Xem hộ tham gia và tổng tiền đã ghi nhận từ payment hợp lệ, không đếm trùng; phân biệt chưa phát sinh giao dịch.
- [ ] Dùng service thanh toán chung khi FEE-04 hoàn thành; không tạo luồng ghi PAID riêng. Nếu chưa có FEE-04, giới hạn UI theo trạng thái thực tế và ghi rõ dependency.
- [ ] UI, tìm kiếm, lọc, quyền admin và test; docs/testing/fee-02.md.

**Prompt Coding Agent:** Triển khai FEE-02, tái sử dụng fee campaign và V3 bill/payment model. Kiểm thử đóng góp không bắt buộc, trạng thái, số tiền, quyền và thống kê. Không sửa schema; không giả lập giao dịch thành công trong nghiệp vụ thật. Báo cáo dependency chưa hoàn thiện. Không commit/push/merge.

### FEE-03 — Implement invoice and billing management

**Objective:** Tổng hợp các khoản bắt buộc thành hóa đơn theo hộ/căn hộ.

**Acceptance criteria**
- [ ] Danh sách khoản thu theo kỳ, hộ, loại, trạng thái; tạo hóa đơn từ bill bắt buộc chưa được gắn hóa đơn phù hợp.
- [ ] Invoice và bill cùng household/apartment; dùng billing_invoice_id thực, không dựa vào invoice_id legacy logic.
- [ ] Tổng hóa đơn bằng tổng amount_due của các bill; không trộn khoản tự nguyện; không gắn cùng bill vào hai hóa đơn.
- [ ] Quản lý DRAFT/ISSUED/PAID/CANCELLED theo contract; không sửa tùy tiện snapshot đã phát hành; hủy phải giữ lịch sử và tránh mất liên kết khoản thu.
- [ ] Giao dịch nguyên tử, kiểm tra cạnh tranh, retry và chống phát hành trùng; chỉ chuyển PAID qua payment service.
- [ ] UI danh sách, tạo, chi tiết hóa đơn; test tổng tiền, hộ sai, duplicate, rollback; docs/testing/fee-03.md.

**Prompt Coding Agent:** Triển khai invoice management bằng schema V3 và contract. Đảm bảo khóa các bill cần thiết theo thứ tự ổn định, kiểm tra tổng và tính nhất quán. Không triển khai luồng thanh toán độc lập. Test Backend/Frontend trên DB riêng; không sửa migration hoặc commit/push/merge.

### FEE-04 — Implement payment and transaction management

**Objective:** Ghi nhận thu tiền và thanh toán có sổ giao dịch nhất quán.

**Acceptance criteria**
- [ ] Admin ghi nhận tiền mặt/chuyển khoản được xác minh; direct payment chỉ cho khoản tự nguyện theo contract V3; bắt buộc thanh toán qua invoice.
- [ ] Payment phải có đúng một đích bill hoặc invoice, payer hợp lệ, amount, method/channel, idempotency, thời điểm và người ghi nhận theo contract.
- [ ] MVP thanh toán đầy đủ hóa đơn; không tự thêm partial payment. Khóa invoice/bill liên quan, kiểm tra số tiền và trạng thái; một giao dịch PAID cho một invoice.
- [ ] Transaction cập nhật payment, invoice, bills nhất quán; rollback nếu lỗi. Retry/callback lặp không ghi tiền hai lần.
- [ ] QR: nếu tích hợp provider thực, xác minh callback/chữ ký, reference, amount, chống replay. Nếu thiếu credentials/provider, ghi rõ blocker; không đánh dấu PAID từ QR hiển thị hay callback không xác minh. Mock chỉ dành cho test.
- [ ] Biên nhận, lịch sử giao dịch, tìm kiếm; bảo vệ dữ liệu cư dân; chính sách hoàn tiền toàn phần nếu triển khai phải thống nhất với Leader, không xóa payment.
- [ ] Audit legacy endpoint đánh dấu PAID không tạo payment; thay thế hoặc hạn chế để không bỏ qua ledger. Không tự chế payer/thời điểm cho legacy PAID.
- [ ] Test thiếu quyền, sai amount, duplicate, rollback, cạnh tranh, callback giả và lịch sử; docs/testing/fee-04.md.

**Prompt Coding Agent:** Triển khai service thanh toán dùng chung và UI theo contract V3; audit các endpoint legacy. Ưu tiên tiền mặt xác nhận được, sau đó QR nếu điều kiện tích hợp có thật. Test transaction và concurrency trên MySQL 8.4 riêng; báo cáo giới hạn. Không thay schema hoặc commit/push/merge.

### FEE-05 — Implement fee notifications and resident billing portal

**Objective:** Thông báo phát hành khoản thu và cho cư dân xem khoản thu/hóa đơn của mình.

**Acceptance criteria**
- [ ] Phát thông báo khi phát hành khoản thu theo chính sách đã duyệt; xác định đúng cư dân nhận; dedup khi retry; không gửi nhầm hộ.
- [ ] Danh sách thông báo, trạng thái đã đọc và thời điểm đọc; xử lý lỗi endpoint thông báo cũ nếu thuộc phạm vi và phối hợp Leader.
- [ ] Cư dân xem bill/invoice/payment được phép; quyền được xác định server-side theo danh tính và phạm vi hộ, không tin householdId từ client.
- [ ] Kiểm thử IDOR bằng hai tài khoản khác hộ, quyền admin/cư dân, thông báo trùng và trạng thái đọc.
- [ ] In-app notification là MVP; email chỉ tuyên bố hoạt động thực tế khi đã cấu hình và kiểm thử thành công.
- [ ] UI cư dân, trạng thái loading/error/empty; docs/testing/fee-05.md.

**Prompt Coding Agent:** Dùng notification và security hiện tại, phối hợp Khôi về authorization. Triển khai portal đọc khoản thu theo phạm vi dữ liệu được phép. Test phân quyền theo đối tượng, retry thông báo và UI; không sửa schema hoặc commit/push/merge.

### FEE-06 — Implement financial statistics and integration testing

**Objective:** Thống kê khoản phải thu, đã thu, công nợ và đóng góp theo kỳ/hộ/loại phí; nghiệm thu liên module.

**Acceptance criteria**
- [ ] Dashboard/báo cáo theo tháng, đợt thu, loại phí, hộ; tổng phải thu, đã thu, còn phải thu và số hộ đã đóng.
- [ ] Tổng đã thu dựa vào payment PAID xác thực; invoice payment chỉ được tính một lần. Phân bổ theo bill amount_due khi thống kê theo loại phí; direct voluntary payment không đếm hai lần.
- [ ] Công nợ chỉ tính khoản bắt buộc hợp lệ chưa thanh toán, không tính khoản đóng góp tự nguyện; thống nhất xử lý refund/cancel với Leader.
- [ ] Legacy PAID không có ledger hiển thị riêng hoặc chú thích chưa đối soát; không trộn vào tiền thu xác thực.
- [ ] Đối chiếu số liệu với SQL và fixture tính tay; test dữ liệu rỗng, kỳ khác nhau, hóa đơn nhiều loại phí, khoản tự nguyện, giao dịch trùng/hủy.
- [ ] Integration test với VEH-03, UTL-01, RES và AUTH; flow phát hành → thông báo → hóa đơn → thanh toán → báo cáo.
- [ ] UI, Maven regression, frontend production build, browser smoke; docs/testing/fee-06.md.

**Prompt Coding Agent:** Triển khai báo cáo tài chính theo định nghĩa trên và kiểm thử end-to-end. Không cộng tổng invoice cùng tổng bill/payment dẫn tới double counting. Đối chiếu bằng SQL và fixture độc lập. Ghi PASS/FAIL/BLOCKED thực tế, không sửa schema hoặc commit/push/merge.

## 4. Hợp đồng tích hợp cần chốt ngay với Leader

Đây là hợp đồng đề xuất, chưa phải API hiện có. Hiếu cung cấp một service nội bộ phát hành bill dùng chung; tên class/method phải xác nhận từ source trước khi code hai phía.

- Input: householdId, apartmentId/apartmentNumber, billingMonth, feeTypeCode, campaignId, quantity hoặc areaM2, unitPriceSnapshot, amountDue, sourceKey; đối với utility dùng số tiền thông báo nhà cung cấp, không tự tính từ công tơ.
- Output: billId, amountDue, sourceKey, kết quả tạo mới hoặc đã tồn tại.
- Caller Leader tính số lượng xe đủ điều kiện theo kỳ, giá xe và utility charge; Hiếu xác minh nguồn, hộ/căn hộ, campaign, phép tính phù hợp calculation_basis; phát hành bill và notification theo transaction chung. Không ghi trực tiếp bills từ module xe/utility.
- Một bill mỗi campaign/hộ theo V3; phí xe tổng hợp theo hộ. Nếu giá ô tô và xe máy khác nhau, chốt cách biểu diễn snapshot (ví dụ campaign riêng theo loại xe nếu schema và fee type cho phép); không sửa schema hoặc giả mạo đơn giá chung. Nếu không biểu diễn được, báo Leader trước khi triển khai.
- Retry cùng sourceKey và cùng dữ liệu trả bill hiện có; thay đổi dữ liệu báo conflict, cần quy trình điều chỉnh được duyệt; không tự ghi đè số tiền đã phát hành.
- Mức phí xe máy 70.000 VND/tháng, ô tô 1.200.000 VND/tháng là cách diễn giải đang đề xuất; Leader xác nhận đề bài và quy tắc xe đủ điều kiện (đăng ký hay hợp đồng thuê, ngày chốt kỳ) trước khi code.
- Căn hộ trống, kỳ không đủ tháng, giá dịch vụ, refund và QR provider là các quyết định cần chốt; không tự suy diễn.

## 5. Git workflow và bàn giao

Giữ công việc đang làm an toàn trước khi đổi branch. Đồng bộ main trước mỗi nhiệm vụ. Tạo branch mới từ main đã cập nhật, ngoại trừ FEE-01 đã có branch. Không push main. Mỗi PR ghi Closes #<issue thực tế>, reviewer Leader và người liên quan. Không tự merge. Cập nhật In Progress, In Review, Testing, Done đúng thực tế. Daily comment: đã làm / tiếp theo / blocker / bằng chứng.

Trước PR: kiểm tra git status, diff, không commit secrets, backup hoặc build output. Maven test, frontend build, smoke UI và test nghiệp vụ trên MySQL riêng; ưu tiên 8.4. Báo cáo phiên bản, lệnh, số test, PASS/FAIL/BLOCKED, hạn chế và ảnh minh chứng đã che dữ liệu nhạy cảm. Không tuyên bố đã test provider thật nếu chỉ mock.

## 6. Điều phối tiến độ

Ưu tiên FEE-01 và hợp đồng phát hành dùng chung ngay để Leader làm VEH-03 song song. FEE-02/FEE-03 hoàn thành trong Sprint 1 nếu khả thi; nếu quá tải, báo Leader để giảm phạm vi phụ, không bỏ kiểm thử phân quyền và tính nhất quán tiền. FEE-04 là dependency của việc ghi nhận thanh toán thực tế trong FEE-02/FEE-05/FEE-06. Chỉ chuyển Done sau review, nghiệm thu và merge.

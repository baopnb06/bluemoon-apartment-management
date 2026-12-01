# BlueMoon — Hợp đồng tích hợp liên module và phòng ngừa xung đột

**Vị trí:** `docs/assignments/team-integration-contract.md`  
**Ngày lập:** 01/12/2026 · **Áp dụng:** cả 4 thành viên · **Trạng thái:** đề xuất để nhóm thống nhất; không phải báo cáo đã kiểm thử.  
**Mục tiêu:** phát triển song song, không ghi đè nghiệp vụ của nhau, không làm sai dữ liệu và không đợi đến cuối Sprint mới tích hợp.

## 1. Tài liệu và hiện trạng

Đọc cùng [hợp đồng DB V3](../design/database-contract.md), [inventory](../design/database-physical-inventory.md), [audit](../design/database-final-audit.md), [README](../../README.md), `khoi-auth.md`, `hoang-anh-resident.md`, `hieu-fee-payment.md` và các đặc tả VEH trong `docs/project/`. V3 và code thực tế trên main là căn cứ kỹ thuật; các interface mới trong tài liệu này là đề xuất, không khẳng định đã tồn tại. Nếu mâu thuẫn, dừng phần liên quan và báo Leader; không tự đổi schema.

Leader xác nhận VEH-01 và VEH-02 đã merge, VEH-03 chưa bắt đầu. Chưa xác nhận trạng thái thực tế của AUTH-01, RES-01, FEE-01. Sprint 1: 30/11–04/12; Sprint 2: 05–09/12. Không tạo Issue trùng; bổ sung dependency vào Issue hiện có.

## 2. Chủ sở hữu và ranh giới ghi dữ liệu

| Owner | Dữ liệu/nghiệp vụ được quản lý | Module khác sử dụng |
|---|---|---|
| Khôi | `users`, JWT, security, đăng ký, kích hoạt, mật khẩu | Principal đã xác thực, userId, residentId, quyền, trạng thái tài khoản |
| Hoàng Anh | `apartments`, `apartment_rooms`, `residents`, `households`, `memberships`, `residence_events`, `resident_requests`; legacy `apartment_residents`, `resident_apartment_numbers` | Hộ/căn/thành viên hiệu lực, diện tích, danh tính cư dân |
| Hiếu | `fee_types`, `fee_campaigns`, `apartment_fee_units`, `bills`, `apartment_bills`, `invoices`, `payments`, `notifications`, `manual_notifications`, `manual_notification_residents` | Service phát hành bill, trạng thái thanh toán, thông báo, báo cáo |
| Leader | `vehicles`, `parking_lots`, `parking_rentals`, `utility_charges`; Flyway, cấu hình chung và tích hợp | Số xe theo kỳ, chứng từ utility, liên kết nguồn với bill |

Đọc dữ liệu khác module qua service/query đã thống nhất; không viết trực tiếp vào bảng của owner khác. Ngoại lệ phối hợp phải dùng service do owner cung cấp trong cùng transaction khi cần, có review hai bên (ví dụ gắn utility bill). Không nhân bản bảng, Entity, service phát hành hoặc logic quyền. Không tạo HTTP call nội bộ giữa các module của cùng monolith chỉ để gọi service. Không để DTO vòng phụ thuộc; interface đặt ở module sở hữu nghiệp vụ, ưu tiên dependency một chiều và orchestration khi cần.

```mermaid
flowchart TD
    A[Khôi: Auth và Security] --> R[Hoàng Anh: Resident và Household]
    A --> V[Leader: Vehicle và Utility]
    A --> F[Hiếu: Fee và Payment]
    R --> A
    R --> V
    R --> F
    V --> F
    F --> N[Thông báo, hóa đơn, thanh toán, thống kê]
```
Mũi tên biểu diễn cung cấp dữ liệu hoặc phối hợp nghiệp vụ, không phải sơ đồ dependency Java bắt buộc.

## 3. Ma trận liên quan giữa mọi cặp thành viên

| Cặp | Điểm giao nhau | Rủi ro | Quy tắc / nghiệm thu |
|---|---|---|---|
| Khôi – Hoàng Anh | AUTH-02/04 ↔ RES-01/02/04: danh tính, hồ sơ, email | Chiếm resident, trùng tài khoản, ghi đè hồ sơ | AUTH-02 dùng hồ sơ V3 hiện có và không phụ thuộc RES-01. Kiểm tra liên kết legacy. RES quản lý dữ liệu hồ sơ và email. |
| Khôi – Hiếu | AUTH-03/05 ↔ FEE-04/05/06: người nộp, quyền đọc, admin ghi nhận | IDOR, giả payer, token vô hiệu vẫn thu tiền | Lấy principal server-side; kiểm tra đối tượng và quyền mỗi request; test resident A không đọc bill B |
| Khôi – Leader | AUTH-03/05 ↔ VEH/UTL: admin API | Thay security/CORS làm hỏng route, mở quyền nhầm | Giữ admin guard ở backend; regression route `/api/admin/vehicles`, parking và utility thực tế; resident bị chặn |
| Hoàng Anh – Hiếu | RES-01/02/03 ↔ FEE-01/03/04/05: hộ, diện tích, kỳ, payer | Thu sai hộ, mất nợ khi chuyển nhà, đọc sai lịch sử | Chốt theo kỳ, snapshot, không đổi bill cũ; payer/visibility theo chính sách thời điểm; test chuyển hộ |
| Hoàng Anh – Leader | RES-01/03 ↔ VEH-01/02/03/UTL-01 | Đóng hộ/membership trong khi xe/thuê còn hiệu lực | Kiểm tra tham chiếu và khoảng thời gian, khóa chung; reject 409 hoặc kết thúc phụ thuộc qua workflow đã duyệt |
| Hiếu – Leader | FEE-01 ↔ VEH-03/UTL-01; FEE-03/04/05/06 ↔ INT-01 | Phát hành trùng, sai đơn giá, bill mồ côi, thống kê đúp | Một issuance service, idempotency, nguồn và snapshot nhất quán; test retry và flow thanh toán chung |

## 4. Hợp đồng dữ liệu dùng chung

- ID DB BIGINT/Java Long; API mới ưu tiên chuỗi thập phân để tránh mất chính xác JS, như VEH-01. Không tự đổi format API legacy; caller thích nghi và test. Mã fee type dùng chuỗi. Không dùng tên cư dân hay mã căn thay ID thật làm khóa quan hệ.
- Ngày LocalDate, giờ nghiệp vụ Asia/Ho_Chi_Minh; kỳ YearMonth/`YYYY-MM`, DB lưu ngày đầu tháng; khoảng nửa mở `[start,end)`, null end là mở. Hai khoảng liền kề không chồng lấn. Ngày kết thúc không còn hiệu lực tại chính ngày đó.
- Tiền VND BigDecimal/DECIMAL(15,0), tối đa 999999999999999, không âm với khoản phải thu; kiểm tra scale/range; HALF_UP một lần lúc phát hành. Diện tích snapshot DECIMAL(10,2), kiểm tra Double legacy hữu hạn/dương trước chuyển đổi. Không tính lại hóa đơn cũ từ giá mới.
- `identity_enforced=0` là account legacy chưa đối soát, không tự xem như resident đã xác minh. `verified_resident_id` và `registered_name` là generated; không ghi trực tiếp. Tất cả generated columns thuộc DB.
- Hộ và membership V3 là nguồn nghiệp vụ mới; bảng join legacy chỉ tương thích, cần kiểm kê và đối soát; không tự suy ra membership từ dữ liệu mồ côi. FK không đảm bảo toàn bộ quy tắc thời gian.
- API dùng DTO, validate server-side; không trả hash/OTP/token/PII ngoài nhu cầu. 400 input sai, 404 không tồn tại theo policy tránh lộ dữ liệu, 409 xung đột nghiệp vụ; 401/403 theo security contract hiện hành. VEH-01 hiện trả 403 cả token thiếu/sai; thay đổi toàn cục phải có regression và thống nhất, không tự đổi mỗi module một kiểu.

## 5. Các điểm tích hợp chi tiết

### 5.1. AUTH ↔ RES: đăng ký, hồ sơ, định danh

**Quyết định AUTH-02 đã được Leader chốt.** Nguồn xác minh là `residents.email` do ban quản lý khai báo trên V3. Hoàng Anh phụ trách quản lý hồ sơ và email. AUTH-02 được triển khai trên V3 hiện có, không cần chờ RES-01.

1. Tra bằng email chuẩn hóa và chỉ chấp nhận đúng một hồ sơ cư dân hợp lệ có email khớp, chưa liên kết với bất kỳ tài khoản nào, kể cả tài khoản legacy hoặc đã vô hiệu hóa. Email nhập từ trình duyệt chỉ dùng để tra. Địa chỉ nhận OTP lấy từ hồ sơ trong DB.
2. Hồ sơ không tồn tại, thiếu email, không khớp, có nhiều kết quả hoặc đã có tài khoản đều dùng phản hồi chung và hướng dẫn liên hệ ban quản lý. AUTH-02 chỉ đọc hồ sơ, không tạo resident hoặc sửa email.
3. OTP gắn với hồ sơ, email và mục đích đăng ký. Mã hết hạn sau 5 phút, dùng một lần và tối đa 5 lần nhập sai. Gửi lại cách ít nhất 60 giây và có giới hạn tần suất tổng. Log và phản hồi không chứa OTP. Dùng mail sender giả lập trong test khi chưa có SMTP, môi trường chạy thật vẫn yêu cầu OTP.
4. Khi OTP hợp lệ, kiểm tra lại hồ sơ, email và tài khoản đã liên kết trong transaction. Kiểm tra cả username legacy, tạo đúng một tài khoản `ROLE_USER` liên kết `resident_id`, dựa vào `identity_enforced`, `registered_name` và `verified_resident_id` để bảo vệ ghi đồng thời. Giữ nguyên giá trị legacy và migration V1–V3.

RES-04 vẫn sở hữu luồng duyệt cập nhật hồ sơ. Khi đổi email dùng cho xác thực hoặc khôi phục mật khẩu, RES phối hợp với AUTH về quy tắc xác minh lại.

Kiểm thử AUTH-02 gồm đăng ký thành công, race cùng resident và cùng username, tài khoản legacy, email đổi sau khi cấp OTP, OTP sai/hết hạn/dùng lại, giới hạn gửi và yêu cầu gửi role hoặc email nhận khác.

### 5.2. AUTH ↔ tất cả module: quyền và tài khoản vô hiệu

Khôi công bố contract principal gồm userId, residentId (nullable với admin), role, activation; tên class/method dựa trên source. Các module dùng helper chung hoặc security context, tự kiểm tra ownership đối tượng trong service/query; không tin userId/residentId từ request để xác định người đang đăng nhập. Cư dân chỉ thấy dữ liệu được phép theo ngữ cảnh và chính sách lịch sử; admin được quản trị theo quyền thật. Tài khoản bị khóa hoặc đổi quyền phải được kiểm tra theo cơ chế JWT hiện hành đã được test, không giả định token tự hết hiệu lực ngay.

SecurityConfig, JWT filter, CORS, exception handler, route guard và client HTTP là vùng dùng chung. Khôi review thay đổi security; Leader duyệt thay đổi chung. Không mở `permitAll` để chữa 403; không ghi token trong log. Test login, token hết hạn, vô hiệu hóa, quyền cư dân/admin, direct URL, ownership, preflight và regression tất cả API sau merge AUTH.

### 5.3. RES ↔ VEH/UTL: đóng hộ, chuyển hộ, thay đổi membership

Hoàng Anh cung cấp householdId, apartmentId/code, membershipId, residentId, khoảng hiệu lực và trạng thái phù hợp. Leader dùng chúng cho đăng ký xe, hợp đồng đỗ và phí tiện ích. Hộ, membership chỉ định, vehicle và parking rental phải tương thích khoảng thời gian theo V3 và contract VEH-01/02. Không sửa hộ của xe cũ; kết thúc khoảng rồi tạo giai đoạn mới. Không xóa cứng hộ/membership có lịch sử.

Khi chuyển hộ hoặc thu hẹp khoảng hiệu lực, RES phải kiểm tra xe/hợp đồng hiện tại và tương lai có bị vượt khoảng không; mặc định đề xuất từ chối 409 và yêu cầu kết thúc/hủy phù hợp trước (không cascade tự động). Kiểm tra membership có đăng ký xe phụ thuộc; không ghi đè lịch sử người đăng ký. Việc rời hộ không tự xóa nợ, bill, invoice hoặc payment. Utility gắn hộ theo kỳ đã xác nhận, không chuyển chứng từ lịch sử sang hộ mới.

**Race cần xử lý:** RES đóng hộ/membership đồng thời VEH tạo xe/thuê; RES đổi khoảng đồng thời FEE phát hành; VEH kết thúc xe đồng thời PARK tạo hợp đồng. Mọi writer liên quan phải chia sẻ giao thức khóa, đọc lại điều kiện sau khóa. Chỉ khóa phía RES hoặc chỉ phía VEH không đủ.

### 5.4. RES ↔ FEE: xác định hộ chịu phí, diện tích, người nộp

Hoàng Anh cung cấp snapshot hộ/căn/diện tích tại kỳ nghiệp vụ; Hiếu xác minh nguồn trong transaction phát hành. Chốt hộ hiệu lực tại ngày đầu tháng là đề xuất MVP, không prorate; chính sách căn trống và chuyển giữa kỳ phải được duyệt trước khi phát hành thật. Bill giữ householdId/campaign, mã căn và snapshot; không tính lại lịch sử khi đổi diện tích, chủ hộ hoặc đơn giá. Dữ liệu thiếu diện tích/hộ phải báo lỗi hoặc đưa vào danh sách cần xử lý có lý do, không mặc định 0.

Payer phải là cư dân có quyền nộp theo chính sách đã duyệt; phân biệt người nộp với admin ghi nhận, hộ chịu nghĩa vụ và người nhận thông báo. Hiếu và Hoàng Anh chốt quyền xem công nợ cũ sau chuyển hộ để tránh cư dân mới nhìn thấy dữ liệu hộ cũ hoặc cư dân cũ mất chứng từ đã nộp. Không truy quyền lịch sử chỉ bằng hộ hiện tại mà không có quy tắc rõ.

### 5.5. VEH/UTL ↔ FEE: interface phát hành dùng chung (ưu tiên ngay)

Hiếu sở hữu issuance service; Leader sở hữu tính eligibility và dữ liệu nguồn. Hai bên chốt chữ ký Java/DTO thực tế và commit interface tối thiểu + test trước khi tích hợp. Đề xuất input/output dưới đây là hợp đồng ngữ nghĩa, không phải tên class đã tồn tại.

| Input | Ý nghĩa |
|---|---|
| householdId, apartmentId, apartmentNumber | Hộ và căn khớp tại kỳ |
| period, feeTypeCode, campaignId | Kỳ, mã loại phí và đợt phù hợp |
| quantity, areaM2, unitPriceSnapshot | Snapshot theo calculation_basis, trường không áp dụng để null theo contract |
| amountDue | VND nguyên; null cho đóng góp tự nguyện |
| sourceKey | Khóa ổn định có namespace, dựa trên nguồn nghiệp vụ |
| source reference | Tham chiếu nguồn để service đọc lại, xác minh; utilityChargeId khi áp dụng |

Output: billId, amountDue, sourceKey, created/existing. Cùng khóa và cùng dữ liệu đã chuẩn hóa → trả bill hiện có; cùng khóa khác dữ liệu → 409, không overwrite. Unique campaign+household và sourceKey là hàng rào cuối; retry phải đọc và đối chiếu kết quả, không nuốt lỗi. Caller không được tự ghi bills. Hiếu khóa hộ/đợt/nguồn theo giao thức chung, kiểm tra giá/kỳ/đối tượng, ghi bill, gắn nguồn (utility) và notification trong cùng transaction; rollback toàn bộ nếu lỗi. Không gửi email/provider từ trong DB transaction như thể rollback được; delivery status chỉ cập nhật khi có bằng chứng gửi.

**VEH-03:** giá xe máy 70000 VND/tháng; ô tô 1200000 VND/tháng là cách diễn giải đề bài chưa chốt. Phải xác nhận tính theo đăng ký xe hay hợp đồng thuê đủ điều kiện và ngày chốt. Ví dụ hộ có 2 xe máy + 1 ô tô, tổng dự kiến 1340000 VND nếu các giả định được duyệt. V3 một bill mỗi campaign/hộ và một snapshot đơn giá: không gộp xe khác giá vào một quantity/unitPrice giả. Kiểm tra seed và unique fee type/kỳ; đề xuất campaign riêng theo loại nếu mã fee type/schema thực tế cho phép, nếu không báo blocker để Leader quyết định. Preview có thể code/test với interface giả lập khi FEE-01 chưa merge, nhưng không ghi bill thật hoặc tuyên bố tích hợp PASS.

**UTL-01:** nhận số tiền thông báo nhà cung cấp (ELECTRICITY/WATER/INTERNET), household, kỳ, provider ref, received_at; không tự tính công tơ. V3 một hàng/hộ/loại/kỳ và mỗi bill tối đa một chứng từ; retry không sinh thêm bill. Không sửa giá đã phát hành âm thầm. Nếu thông báo điều chỉnh hoặc nhiều thông báo cùng kỳ, cần policy chung trước khi xử lý.

**Test chung:** 2 yêu cầu phát hành đồng thời, retry giống/khác payload, source sai hộ, giá/loại/kỳ sai, lỗi gắn utility hoặc notification rollback, mixed vehicle types, kỳ không có xe, chuyển hộ, không nhân đôi bill khi chạy lại tháng.

### 5.6. FEE nội bộ và ảnh hưởng tới các module khác

Invoice V3 nhóm bill bắt buộc cùng hộ/căn, tổng khớp, thanh toán toàn bộ MVP; dùng `billing_invoice_id`, không dùng `invoice_id` legacy làm FK thật. Khoản đóng góp tự nguyện đi trực tiếp qua bill, không biến thành nợ. Chỉ Hiếu ghi `payments`, xác minh payer, amount, destination, channel, idempotency và provider evidence; cập nhật payment/invoice/bill atomically. Không có module nào đánh dấu PAID bằng update bill riêng.

Legacy bill PAID không có Payment không được tự tạo chứng từ giả hoặc tính vào số thực thu xác minh. Hiếu audit endpoint legacy có thể đánh dấu PAID trực tiếp và sửa/restrict trước nghiệm thu tích hợp. Báo cáo tổng thu đếm mỗi payment PAID một lần; theo campaign phân bổ invoice đã tất toán theo amount_due; không cộng bill PAID lần nữa; ngày thu và kỳ nghĩa vụ là hai bộ lọc khác nhau. Refund toàn bộ MVP và chính sách báo cáo net cần chốt. QR hiển thị không chứng minh đã thanh toán; callback phải xác minh chữ ký/reference/amount và chống replay. Nếu chưa có provider thật, ghi BLOCKED cho nghiệm thu QR thật.

Thông báo một dòng/cư dân, kiểm tra liên kết bill/campaign, dedup khi retry, đọc theo principal; broadcast legacy cần tránh trùng người nhận. UI cư dân lấy trạng thái từ service chung, không tự suy luận PAID từ QR hoặc lịch sử xe.

## 6. Giao thức transaction và chống deadlock liên module

Đây là đề xuất cần đối chiếu code đã merge VEH-01/02 và FEE/RES hiện tại trước khi áp dụng. Không tự thay isolation hoặc lock order ở một module.

1. Xác định tất cả aggregate bị thay đổi (căn, hộ, cư dân/membership, xe, lot, campaign, invoice, bill, nguồn). Chốt lock graph không có chu trình giữa các luồng liên quan, sắp ID tăng dần khi khóa nhiều dòng cùng loại. RES và VEH phải có khóa chung ở hộ/membership khi kiểm tra hiệu lực; VEH-02 phải giữ tương thích khóa xe trước hợp đồng với VEH-01. Thứ tự đầy đủ cần được xác nhận bằng source, không áp đặt một thứ tự đoán mò.
2. Sau khóa, đọc trạng thái hiện hành bằng locking/current read phù hợp isolation; validate overlap cả khoảng hữu hạn, không chỉ generated UNIQUE cho khoảng mở. VEH-01 đã dùng REPEATABLE READ và khóa dải biển số; giữ regression khi thêm khóa liên module.
3. Ghi toàn bộ thay đổi liên quan trong cùng transaction; không dùng REQUIRES_NEW cho phần cần rollback chung. Đối chiếu constraint violation, deadlock/lock timeout; retry giới hạn cả transaction nếu an toàn/idempotent, không retry vô hạn.
4. Test race thực trên MySQL 8.4 bằng hai giao dịch riêng và kiểm tra DB sau commit/rollback; không chỉ mock repository. Nếu không thể đảm bảo, chặn thao tác xung đột cho MVP và báo Leader, không bỏ qua invariant.

## 7. Vùng có nguy cơ merge conflict

| File/vùng | Chủ trì | Cách làm |
|---|---|---|
| `FrontEnd/src/routes.js`, menu/layout | Leader điều phối, mỗi module thêm route của mình | Sửa tối thiểu, không format cả file; merge main trước PR, kiểm tra tất cả menu/route sau merge |
| SecurityConfig/JWT/filter/CORS/route guard | Khôi | Review với module bị ảnh hưởng, regression 401/403 và preflight |
| GlobalExceptionHandler, DTO/error envelope, Axios client | Leader + Khôi | Giữ format tương thích; không đổi global để sửa lỗi cục bộ |
| UserService/ResidentService và repository liên quan | Khôi + Hoàng Anh | Chốt ownership của từng method, tránh cùng sửa một method; review chéo |
| BillService, BillRepository, notification service | Hiếu | Leader gọi interface, không thêm luồng phát hành cạnh tranh |
| VehicleService, ParkingRentalService và truy vấn hộ | Leader + Hoàng Anh | Review khóa/hiệu lực, không ghi trực tiếp dữ liệu nhau |
| Entity/Enum shared, V1–V3 SQL, seed, application.properties, pom.xml, package.json/lock | Leader duyệt | Schema freeze; không sửa migration đã áp dụng; thay dependency/config riêng PR nếu cần; seed opt-in |
| README, docs/design, docs/assignments | Leader | Đề xuất thay đổi qua PR; giữ hợp đồng cập nhật cùng code |

Mỗi người dùng thư mục module riêng cho DTO/controller/UI/test, tránh sửa global style. Khi conflict Git, đọc cả hai phía; không dùng ours/theirs cho cả file routes/security. Kiểm tra diff và build lại sau resolve. Không commit secrets, file môi trường thật, log/backup, dữ liệu cư dân thật, target/node_modules.

## 8. Việc cần chốt và lịch phối hợp

| Mức | Quyết định/deliverable | Người chốt | Mốc đề xuất | Trạng thái |
|---|---|---|---|---|
| P0 | Interface issuance thực tế + sourceKey + mixed vehicle prices | Hiếu + Leader | 02/12, trước VEH-03 ghi bill | Chờ xác nhận |
| P0 | Eligibility xe, ngày chốt, giá ô tô, căn trống/chuyển giữa kỳ | Leader + Hiếu + Hoàng Anh | 02/12, trước phát hành | Chờ xác nhận |
| P0 | Xác minh cư dân AUTH-02 qua email ban quản lý khai báo ở V3 | Leader, Khôi và Hoàng Anh | AUTH-02 | Đã chốt. AUTH-02 không chờ RES-01. |
| P0 | Quyền sửa hồ sơ và xác minh lại khi đổi email | Khôi + Hoàng Anh | Trước RES-04/AUTH-04 | Chờ xác nhận |
| P0 | Lock graph RES/VEH/FEE, kiểm tra thu hẹp khoảng | Leader + Hoàng Anh + Hiếu | Trước merge writer liên quan | Chờ xác nhận |
| P0 | Principal, token vô hiệu, ownership dữ liệu hiện tại/lịch sử | Khôi + cả nhóm | Trước AUTH-03/FEE-05 | Chờ xác nhận |
| P0 | Legacy PAID không ledger, invoice/payment, báo cáo refund | Hiếu + Leader | Trước FEE-04/06 | Chờ xác nhận |
| P1 | Điều chỉnh chứng từ utility, nhiều thông báo/kỳ | Leader + Hiếu | Trước UTL-01 | Chờ xác nhận |
| P1 | SMTP và QR provider thật, chính sách OTP/callback | Khôi/Hiếu + Leader | Trước nghiệm thu chức năng tương ứng | Chờ cấu hình/xác nhận |

Không cần chờ toàn bộ RES hoặc FEE xong để làm module khác: dùng schema và fixture riêng, chốt interface nhỏ trước. FEE-01 issuance là đường găng của VEH-03/UTL-01; FEE-04 là đường găng cho thanh toán thực, FEE-06 và phần nghiệm thu đóng góp. AUTH-05/RES-05/FEE-06 chạy lại sau khi các module phụ thuộc đã merge. Đừng đánh dấu Done phần tích hợp chỉ vì unit test mock đã chạy. Nếu quá tải, ưu tiên nghiệp vụ bắt buộc và tính đúng dữ liệu; ghi rõ phần chưa đạt, không xóa yêu cầu âm thầm.

## 9. Ma trận nghiệm thu liên module (INT-01/QA-01)

Tất cả dưới đây là test cần thực hiện, chưa có kết quả. Mỗi test lưu input, expected, actual, môi trường, bằng chứng và PASS/FAIL/BLOCKED.

| ID | Kịch bản | Kỳ vọng | Owner + reviewer |
|---|---|---|---|
| INT-01 | Resident hợp lệ đăng ký, login; giả resident/role, trùng đồng thời | Một account đúng danh tính; không nâng quyền/trùng | Khôi + Hoàng Anh |
| INT-02 | Cư dân A đọc bill/profile/request của B; vào admin vehicle/parking | Không lộ dữ liệu, bị từ chối | Khôi + tất cả |
| INT-03 | Admin vô hiệu account đang có token | Token không còn cấp quyền theo policy đã duyệt | Khôi + Leader |
| INT-04 | Đóng hộ/membership có xe/hợp đồng đang hoặc sẽ hiệu lực; thử race tạo xe | Không tồn tại khoảng phụ thuộc không hợp lệ | Hoàng Anh + Leader |
| INT-05 | Chuyển hộ/đổi diện tích sau phát hành bill | Snapshot và nợ cũ giữ nguyên; quyền xem đúng policy | Hiếu + Hoàng Anh |
| INT-06 | Tạo xe máy/ô tô đủ điều kiện, tính tháng, phát hành, retry/concurrent | Đúng giá được duyệt, đúng hộ, không trùng bill, snapshot biểu diễn đúng | Leader + Hiếu |
| INT-07 | Nhập điện/nước/Internet, phát hành, retry và rollback lỗi | Một nguồn đúng bill; không mồ côi, không trùng | Leader + Hiếu |
| INT-08 | Tổng hợp bill bắt buộc thành invoice, thu tiền mặt, retry | Tổng khớp, một payment PAID, trạng thái atomic | Hiếu + Leader |
| INT-09 | Cư dân đóng góp nhiều lần hợp lệ và retry cùng khóa | Không tạo nợ bắt buộc; mỗi lần thực đếm đúng một | Hiếu + Khôi |
| INT-10 | Thông báo khoản thu, retry, cư dân đọc | Không gửi nhầm/trùng, read_at riêng; không báo đã gửi email khi chưa gửi | Hiếu + Khôi |
| INT-11 | Thống kê invoice nhiều campaign + đóng góp + legacy PAID | Không đếm đúp; phân biệt thực thu và nghĩa vụ | Hiếu + Leader |
| INT-12 | Callback QR giả/replay/sai amount; callback thật nếu cấu hình | Không đánh dấu PAID sai; mock ghi riêng | Hiếu + Khôi |
| INT-13 | Fresh V1–V3, upgrade hợp lệ trên bản sao, Hibernate validate | Migration checksum giữ nguyên, dữ liệu legacy không mất | Leader + cả nhóm |
| INT-14 | Merge tất cả route, menu, security, build, browser smoke | Không mất menu/module, các luồng admin/resident hoạt động | Leader + cả nhóm |
| INT-15 | Duyệt đổi profile/email và đổi mật khẩu | Đúng người, atomic, không mất kênh xác minh, không lộ secret | Hoàng Anh + Khôi |

Dùng MySQL 8.4 riêng, không reset DB chính; chạy Maven test, frontend build, browser smoke. Lưu `docs/testing/integration.md` hoặc từng báo cáo liên quan; ảnh che PII/secret. Trạng thái legacy và SMTP/QR thật ghi riêng, không gộp vào PASS chung nếu chưa nghiệm thu.

## 10. Quy trình giao tiếp và PR tối giản

- Mỗi người đọc file này trước khi code; thêm link vào Epic #1–#4 và Issue có dependency. Không cần tạo Epic mới. Nếu chưa có Issue INT-01, tạo khi bắt đầu tích hợp; dùng số Issue thật.
- Trước mỗi task: sync main, đọc contract và source. Nếu cần thay interface, thông báo owner/caller, nêu signature cũ/mới, lý do, ảnh hưởng, test và thời điểm merge. Hai bên xác nhận ngay trên Issue/PR. Đừng tự sửa branch người khác.
- Daily comment một lần: Done / Next / Blocker / Evidence. Blocker liên module báo ngay, không đợi daily. Leader quyết định ưu tiên merge, tránh nhiều PR cùng sửa shared file.
- PR: mô tả Issue, thay đổi contract, module ảnh hưởng, test và giới hạn; reviewer Leader (PR Leader do thành viên liên quan review), thêm owner liên quan. Chạy lại regression sau merge main nếu thay đổi chung. Không push main, không self-merge, không tuyên bố Done trước review/merge và nghiệm thu phạm vi.
- Migration V1–V3 bất biến; Hibernate validate, Flyway enabled, baseline-on-migrate false thường trực. Nếu thiếu schema, Leader duyệt migration kế tiếp, backup/test upgrade và thông báo cả nhóm. Không bật update để chữa lỗi.

### Mẫu báo phụ thuộc (copy vào Issue)

```text
Issue đang làm:
Module/owner cần phối hợp:
Interface hoặc dữ liệu cần dùng (input/output):
Quy tắc nghiệp vụ/transaction bị ảnh hưởng:
Phần có thể tiếp tục độc lập:
Blocker và thời điểm cần chốt:
Test chung dự kiến:
Link PR/commit khi có:
```

### Mẫu xác nhận hợp đồng

```text
Quyết định:
Owner + caller đã xác nhận:
Signature/path/field thực tế và commit:
Quy tắc lỗi/idempotency/lock:
Ảnh hưởng legacy và quyền:
Test đã chạy / chưa chạy:
Issue/PR liên quan:
```

## 11. Việc cả nhóm cần làm ngay

- [ ] Leader đưa file vào docs/assignments, link các Epic, yêu cầu cả nhóm đọc.
- [ ] Hiếu và Leader chốt issuance interface + chính sách tính phí xe trước VEH-03 ghi dữ liệu.
- [ ] Hoàng Anh và Leader chốt xử lý đóng hộ/membership và khóa chung; Hiếu tham gia phần kỳ phát hành.
- [ ] Khôi và Hoàng Anh chốt identity/profile/email; Khôi công bố contract security cho mọi module.
- [ ] Mỗi người báo tiến độ Issue thật và blocker; xác nhận mình không sửa ngoài ownership.
- [ ] Leader cập nhật quyết định được duyệt vào database contract/assignment liên quan nếu cần; không coi các đề xuất là quyết định đã thông qua.

**Giới hạn:** Tài liệu tổng hợp từ database contract V3 và các file phân công/đặc tả đã có, chưa kiểm tra source mới nhất trên GitHub hoặc chạy test tích hợp. Các mốc, interface, policy tính phí, khóa liên module và quyền lịch sử đang đề xuất, cần xác nhận của owner. Không thay thế báo cáo nghiệm thu.

# FEE-06 — Báo cáo kiểm thử thống kê tài chính và tích hợp

**Nhánh:** `feature/fee-06-statistics` · **Ngày ghi nhận:** 07/12/2026 (UTC+07) · **Schema:** V1–V3 giữ nguyên.  
**Chính sách đang áp dụng trong báo cáo:** Chỉ `payments.status = PAID` là thực thu đã xác minh. `REFUNDED` và hóa đơn `CANCELLED` không được tính vào thực thu. Khoản bill `PAID` không tìm được payment ledger được trình bày riêng là **chưa đối soát**. Đóng góp tự nguyện chưa nộp không phải công nợ. Chưa tìm thấy biên bản xác nhận chính sách hoàn tiền của Leader trong tài liệu hiện có; cần Leader duyệt chính sách này trước khi đóng nghiệm thu.

## Phạm vi triển khai

- `GET /api/admin/fee-statistics` (ROLE_ADMIN), nhận các bộ lọc độc lập `billingMonth=YYYY-MM`, `paymentMonth=YYYY-MM`, `campaignId`, `feeTypeCode`, `householdId`.
- `totalReceivable` và `mandatoryDebt` chỉ tổng hợp bill có campaign bắt buộc, có `amount_due`, campaign không bị hủy. Nợ loại bill đã thanh toán và invoice `PAID`. Tự nguyện không vào phải thu/nợ.
- `verifiedCollected` đọc ledger `PAID`, lọc ngày theo tháng `paid_at`; invoice được phân bổ theo `amount_due` của các bill trong hóa đơn, một lần cho một payment. Payment trực tiếp của campaign tự nguyện cộng một lần theo `payments.amount`.
- `householdsPaid / householdsLiable` so sánh phân bổ ledger đã xác minh với nghĩa vụ bắt buộc của hộ trong tập lọc. Legacy `PAID` thiếu ledger có tổng `legacyUnreconciled` riêng.
- Giao diện admin ở `/admin/fee-statistics`, hiển thị KPI, hàng theo campaign/hộ và bộ lọc kỳ nghĩa vụ / tháng thu tách biệt. Đợt thu, loại phí và hộ gia đình chọn từ dropdown có mã/tên nhận diện thay vì phải tự nhập ID.
- Tab `/admin/bill` đọc danh sách qua `GET /api/admin/bills` từ bill V3, lọc kỳ thu, hộ/căn hộ, loại phí và trạng thái; hiển thị `amount_due` kiểu `BigDecimal`, campaign và invoice liên kết. Tab phân biệt trạng thái lỗi tải với kết quả rỗng.
- Route legacy tạo/sửa/xóa bill rời, đổi trạng thái và xác nhận thanh toán đã bị chặn. Bill phát hành từ campaign/service dùng chung; thanh toán qua payment ledger. Gán cư dân vào căn hộ không tự phát sinh bill legacy nữa.

Không sửa migration hoặc schema V1–V3; không bật `ddl-auto=update`.

## Đối soát ví dụ tính tay

Fixture logic trong `FeeStatisticsServiceTests`: hai bill bắt buộc thuộc một invoice đã thanh toán, mỗi bill `amount_due=50`; một khoản tự nguyện trực tiếp `25`; invoice payment `100`, voluntary payment `25`; tất cả ghi nhận tháng 07/2026 cho nghĩa vụ tháng 06/2026.

| Chỉ số | Kết quả tính tay |
|---|---:|
| Tổng phải thu bắt buộc tháng 06 | 100 |
| Tổng thực thu ledger trong tháng 07 | 125 (invoice 100 + voluntary 25) |
| Công nợ bắt buộc | 0 |
| Hộ đã đóng / hộ chịu phí | 1 / 1 |
| Phân bổ invoice | campaign 1: 50; campaign 2: 50 |

Đối soát độc lập đề xuất chạy trên schema MySQL 8.4 QA sau khi cấu hình quyền truy cập. Ngày thu và tháng nghĩa vụ dùng hai nhánh riêng; truy vấn dưới đây chỉ đọc:

```sql
-- Số tiền ledger xác thực theo ngày thu (tháng 07/2026)
SELECT COALESCE(SUM(p.amount), 0) AS verified_collected
FROM payments p
WHERE p.status = 'PAID'
  AND p.paid_at >= '2026-07-01' AND p.paid_at < '2026-08-01'
  AND (p.invoice_id IS NULL OR EXISTS (
      SELECT 1 FROM invoices i WHERE i.id = p.invoice_id AND i.status = 'PAID'));

-- Phải thu và công nợ bắt buộc theo kỳ nghĩa vụ (tháng 06/2026)
SELECT COALESCE(SUM(b.amount_due), 0) AS total_receivable,
       COALESCE(SUM(CASE WHEN b.status = 'UNPAID' AND
          (b.billing_invoice_id IS NULL OR NOT EXISTS (
             SELECT 1 FROM invoices i WHERE i.id = b.billing_invoice_id AND i.status = 'PAID'))
          THEN b.amount_due ELSE 0 END), 0) AS mandatory_debt
FROM bills b
JOIN fee_campaigns c ON c.id = b.campaign_id
WHERE c.obligation = 'MANDATORY' AND c.status <> 'CANCELLED'
  AND b.amount_due IS NOT NULL AND c.billing_month = '2026-06-01';

-- Phân bổ invoice PAID theo bill (không SUM invoice.total_amount thêm lần nữa)
SELECT c.id AS campaign_id, c.fee_type_code, b.household_id,
       SUM(b.amount_due) AS allocated_invoice_amount
FROM (SELECT DISTINCT invoice_id FROM payments
      WHERE status = 'PAID' AND invoice_id IS NOT NULL
        AND paid_at >= '2026-07-01' AND paid_at < '2026-08-01') p
JOIN invoices i ON i.id = p.invoice_id AND i.status = 'PAID'
JOIN bills b ON b.billing_invoice_id = i.id
JOIN fee_campaigns c ON c.id = b.campaign_id
WHERE c.obligation = 'MANDATORY' AND c.status <> 'CANCELLED'
GROUP BY c.id, c.fee_type_code, b.household_id;
```

## Kết quả chạy thực tế

| Hạng mục | Lệnh / bằng chứng | Trạng thái | Ghi chú |
|---|---|---|---|
| Unit thống kê | `.\mvnw.cmd -B -o "-Dmaven.repo.local=C:/Users/Admin/.m2/repository" "-Dtest=FeeStatisticsServiceTests" test` (JDK 17) | **PASS 2/2** | Một test invoice nhiều campaign + direct voluntary; một test legacy paid và refund. |
| Bill V3 API / route legacy | `Fee05IntegrationTests.adminBillsApiListsV3BillsWithFiltersAndRejectsLegacyWrites` | **PASS** | MySQL 8.4.13; payload/filter và ROLE_ADMIN đúng; tạo/sửa/xóa bill lẻ bị chặn, mark-paid cũ trả 410. |
| FEE-02 contribution integration | `FeeContributionServiceIntegrationTests` | **PASS 3/3** | MySQL 8.4.13; thêm nhiều hộ, retry idempotent, không tạo công nợ; danh sách lựa chọn loại các hộ đã tham gia trong DB có seed. |
| Integration bổ sung sau sync FEE-02 | `-Dtest=FeeContributionServiceIntegrationTests,Fee05IntegrationTests,ParkingFeeHttpTests,UtilityChargeHttpTests` | **PASS 23/23** | Bao gồm contribution, đối chiếu dashboard, notification đúng resident và VEH/UTL issuance. |
| Maven regression toàn bộ | `mvnw.cmd -B -o -Dmaven.compiler.fork=true -Dnet.bytebuddy.experimental=true test` (Java 25; env test nạp từ `.env.local`, bootstrap admin tắt riêng trong tiến trình test) | **PASS 109/109** | FEE-02 đã sync từ `origin/main` commit `2e2b07d`; MySQL 8.4.13; 0 failure, 0 error, 0 skipped. DB không bị reset. |
| Notification khi phát hành VEH-03 / UTL-01 | `ParkingFeeHttpTests`, `UtilityChargeHttpTests` | **PASS** | Bill gửi xe máy/ô tô và điện/nước/Internet tạo đúng một notification `PENDING` cho resident đang thuộc hộ; notification mang bill/campaign đích và link tra cứu `/user/billing`; retry không tạo trùng. Không kiểm thử gửi email thật. |
| Luồng phát hành → invoice → payment → tra cứu → thống kê | `Fee05IntegrationTests.endToEndNotificationsDeduplicationIndependentReadAtAndCrossHouseholdIdor` | **PASS** | Cùng fixture: phát hành bill và notification, gom invoice, tất toán qua PaymentLedger, kiểm tra resident billing overview/notification, rồi gọi dashboard API. Đây là service + HTTP integration, không phải browser automation. |
| Đối chiếu bills / invoices / payments / dashboard | SQL assertions trong test end-to-end nêu trên | **PASS** | Test fixture: bills cùng campaign = **1.600.000** (một bill cũ chưa trả + bill mới); bills gắn invoice = invoice total = payment `PAID` = **800.000**; dashboard `totalReceivable=1.600.000`, `verifiedCollected=800.000`, `mandatoryDebt=800.000`, households paid/liability = **1/2**. |
| Regression VEH / UTL | `ParkingFeeHttpTests` (7), `ParkingHttpTests` (8), `VehicleHttpTests` (7), `UtilityChargeHttpTests` (11) trong full suite | **PASS** | Tổng 33 test liên quan chạy trong suite; không có failure/error. |
| Frontend production build | `npm.cmd run build` tại `FrontEnd/` | **PASS** | Exit 0. Các cảnh báo lint hiện có ở nhiều file cũ; màn hình FEE-06 không tạo cảnh báo riêng trong output build. |
| MySQL 8.4 trực tiếp / SQL đối chiếu | Read-only aggregate và phân bổ ledger | **PASS** | `VERSION() = 8.4.13`. SQL trả phải thu **41.548.000**, công nợ **38.158.250**, thu xác thực **3.389.750**, hộ đã đóng/chịu phí **4/47**; khớp API và ảnh UI người dùng gửi. Chỉ chạy câu đọc. |
| Browser smoke / UI | Mở `/admin/fee-statistics`, kiểm tra dropdown và KPI | **PASS** | Ảnh người dùng cung cấp cho thấy trang tải thành công; dropdown hiển thị và số liệu khớp SQL. Ảnh hiện có trong hội thoại, chưa lưu thành file trong repo. |
| E2E liên module | Fee05Integration + regression VEH-03, UTL-01, RES/AUTH và đối chiếu report | **PASS** | Có fixture end-to-end phát hành→notification→invoice→PaymentLedger→tra cứu cư dân→dashboard; VEH/UTL có test riêng phát hành notification đúng resident. |

Lượt Maven không có cờ tương thích chạy bằng Java 25 và lỗi 29 test mock do Byte Buddy hiện tại chỉ hỗ trợ tới Java 24; full suite sau đó thêm `-Dnet.bytebuddy.experimental=true` và pass **109/109** (0 failure, 0 error, 0 skipped) trên cây đã tích hợp FEE-02. Env test được nạp riêng từ `.env.local`, bootstrap admin tắt riêng trong tiến trình test. Maven compiler được fork để tránh lỗi Windows AccessDeniedException khi đóng archive trong local repository. SQL đối chiếu và UI smoke trên MySQL 8.4 cũng pass như số liệu ở trên.

## Tích hợp liên module

| Module | Trạng thái cho lượt nghiệm thu FEE-06 | Cơ sở |
|---|---|---|
| VEH-03 | **PASS regression** | `ParkingFeeHttpTests`, `ParkingHttpTests`, `VehicleHttpTests` pass trong full Maven suite. |
| UTL-01 | **PASS regression** | `UtilityChargeHttpTests` pass trong full Maven suite. |
| RES | **PASS regression** | `Fee05IntegrationTests` pass, gồm portal và quyền hộ cư dân. |
| AUTH | **PASS regression** | `AccountAdministrationHttpTests` pass khi bootstrap admin tắt trong tiến trình test. |

## Hạn chế cần review

- Thống kê đang đọc entity collections rồi tổng hợp ở service; phù hợp tập dữ liệu MVP nhưng cần chuyển phần tổng hợp/aggregation về truy vấn khi tải dữ liệu tăng.
- Bộ lọc campaign, loại phí và hộ gia đình dùng dropdown từ API danh mục.
- Không dùng tổng invoice để cộng thêm vào bill allocation. Tổng thực thu invoice theo filter campaign/kỳ nghĩa vụ được phản ánh theo tổng `amount_due` của bill khớp filter; tổng tất cả thu có thêm payment voluntary trực tiếp.
- Backend hiện chưa có thao tác hoàn tiền trong `PaymentLedgerService`; nếu sau này payment chuyển `REFUNDED` mà bill/invoice vẫn giữ `PAID`, báo cáo loại refund khỏi thực thu nhưng dữ liệu trạng thái chưa làm khoản đó quay lại công nợ. Cần quyết định lifecycle hoàn tiền với Leader và kiểm thử trước khi bật thao tác refund.
- Ảnh UI chỉ được gửi trong hội thoại, chưa có artifact ảnh trong repo.
- QR **BLOCKED**: chưa cấu hình payment provider/secret và chưa có xác minh chữ ký callback; không có tích hợp thanh toán QR thực tế. Payment end-to-end đã chạy là CASH qua ledger.
- SMTP **BLOCKED**: chưa có SMTP credentials/hostname xác minh; kiểm thử chỉ xác nhận notification in-app được ghi vào DB ở trạng thái `PENDING`, không xác nhận email gửi/nhận thật.
- FEE-02 được merge vào `main` qua PR #36; sau `git fetch origin main`, `origin/main` ở `2e2b07d` và chứa FEE-02. Nhánh FEE-06 hiện đang ở trạng thái merge chưa commit với `origin/main` (không conflict); full regression 109/109 đã chạy trên cây làm việc đã tích hợp. Theo yêu cầu, merge và các assertion/report mới hiện còn **chưa commit/push**.
- Issue thật cho PR hợp nhất hiện có: FEE-03 **#23**, FEE-04 **#24**, FEE-05 **#25**, FEE-06 **#26** (`Closes #23`, `Closes #24`, `Closes #25`, `Closes #26`). FEE-02 là #22, đã tích hợp qua PR #36 và không thuộc PR FEE-03→06.

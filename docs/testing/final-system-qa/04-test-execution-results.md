# Execution results

| Layer | PASS | FAIL | BLOCKED | NOT RUN | N/A |
| --- | --- | --- | --- | --- | --- |
| Maven | 199 | 0 | 0 | 0 | 0 |
| Frontend automated | 88 | 0 | 0 | 0 | 0 |
| API | 47 | 1 | 1 | 13 | 0 |
| Browser | 47 | 2 | 0 | 31 | 0 |
| Database | 6 | 0 | 0 | 3 | 0 |
| Build | 5 | 0 | 0 | 0 | 0 |
| Static | 1 | 0 | 1 | 0 | 1 |
| Manual | 1 | 0 | 1 | 2 | 0 |
| Total | 394 | 3 | 3 | 49 | 1 |

**397 executed, 99.2% pass rate (394 ÷ 397).** BLOCKED and NOT RUN are outside the pass-rate denominator. Targeted scope coverage was 67.9% of planned applicable non-suite cases. One inventory row can have several assertions, and each existing automated testcase is counted once.

Maven default run passed 194 with five profile-gated cases. The isolated QR rerun passed those same five by name, yielding 199 unique Maven passes. Original Jest passed 8 and redesigned Vitest passed 80. Repeated QA attempts are retained in evidence; the CSV counts valid final observations only. Harness mismatches prior to sending qualifying requests were replaced by corrected retests or marked unexecuted. Backend packaging succeeded after recovering from local Maven cache and compiler-resource setup errors.

| QA ID | Action | Status | Observed result | Evidence | Defect |
| --- | --- | --- | --- | --- | --- |
| QA-01-API-01 | Administrator sign-in | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-01-API-02 | Invalid administrator password | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-01-API-03 | Empty login | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-02-API-01 | Anonymous administrator route | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-01 | BULK-01 apartment preview and write | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-02 | BULK-02 room preview and write | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-03 | BULK-03 resident preview and write | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-03-API-01 | Apartment validation and lifecycle | FAIL | Apartment on floor 31 was accepted in a 30-floor building | [workflows.jsonl](evidence/api/workflows.jsonl) | BUG-APT-001 |
| QA-04-API-01 | Create 15 households with one head and two members each | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-03-API-02 | Protected apartment deletion and room validation | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-07-API-01 | Create eight resident accounts and reject duplicate username | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-01-API-04 | Resident sign-in from two households | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-02-API-02 | Resident role cannot open management API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-06 | BULK-06 register 20 motorbikes and eight cars | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-07 | BULK-07 create parking positions | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-09-API-01 | Create and activate parking rental | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-10-API-01 | Check ten foundational fee types | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-11-API-01 | Create and open area campaigns, issue from server preview | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-08-API-01 | Parking fee eligibility at period start | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-13-API-01 | ELECTRICITY provider notice and charge | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-13-API-02 | WATER provider notice and charge | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-13-API-03 | INTERNET provider notice and charge | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-12-API-01 | Exact seven-category mandatory total for QA-HH-1 | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-04 | BULK-04 individual charges with stable retry | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-05 | BULK-05 create two invoices and retry | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-14-API-01 | Draft hidden, issued invoice and lines visible to owner | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-02-API-03 | Cross-household billing ownership | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-15-API-01 | Cash invoice settlement and duplicate rejection | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-16-API-01 | All three foundational voluntary funds discoverable without enrollment | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-18-API-01 | Resident request review and ownership | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-19-API-01 | Read financial report for reconciliation | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-23-API-01 | CORS allows QA UI and rejects unmatched origin | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-11 | apartments batch boundaries and rollback | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-12 | apartments/2/rooms batch boundaries and rollback | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-13 | residents batch boundaries and rollback | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-14 | vehicles batch boundaries and rollback | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-15 | parking-lots batch boundaries and rollback | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-16 | apartment-charges authorization and batch bounds | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-17-API-17 | invoices authorization and batch bounds | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-06-API-01 | Record temporary absence and validate period | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-09-API-02 | End a rental and retain history | BLOCKED | The app denied a future effective end (409). An active fixture beginning before the supported end date was unavailable during this check. | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-11-API-02 | Create draft campaigns in two neighboring billing periods | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-16-API-02 | Voluntary amount boundary and QR ownership | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-16-API-03 | ISLAND_FUND simulated payment and replay | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-16-API-04 | CHARITY_FUND simulated payment and replay | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-16-API-05 | Non-contributing household debt stays zero | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-02-API-04 | Cross-household ledger and resident profile isolation | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-19-API-02 | Read final household and system financial API totals | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-16-API-06 | POVERTY_FUND simulated payment and replay | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |  |
| QA-21-UI-02 | Vietnamese accessible names for password visibility | FAIL | {"show":"Hi?n m?t kh?u","hide":"?n m?t kh?u"} | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-login-password-toggle.png](evidence/screenshots/v2-login-password-toggle.png) | BUG-UI-002 |
| QA-24-UI-01 | Production preview login and administrator dashboard | PASS | Admin authenticated through production preview | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-login-1440.png](evidence/screenshots/v2-login-1440.png) · [v2-admin-dashboard-1440.png](evidence/screenshots/v2-admin-dashboard-1440.png) |  |
| QA-21-UI-1920 | Dashboard at 1920×1080 | PASS | Viewport 1920px; document scroll width 1920px | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-dashboard-1920.png](evidence/screenshots/v2-dashboard-1920.png) |  |
| QA-21-UI-1440 | Dashboard at 1440×900 | PASS | Viewport 1440px; document scroll width 1440px | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-dashboard-1440.png](evidence/screenshots/v2-dashboard-1440.png) |  |
| QA-21-UI-1024 | Dashboard at 1024×768 | PASS | Viewport 1024px; document scroll width 1024px | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-dashboard-1024.png](evidence/screenshots/v2-dashboard-1024.png) |  |
| QA-21-UI-390 | Dashboard at 390×844 | PASS | Viewport 390px; document scroll width 390px | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-dashboard-390.png](evidence/screenshots/v2-dashboard-390.png) |  |
| QA-25-UI-01 | Redesign navigation /admin/profile | PASS | Hồ sơ cá nhân | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-25-UI-02 | Redesign navigation /admin/apartment | PASS | Căn hộ | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-admin-apartment.png](evidence/screenshots/v2-admin-apartment.png) |  |
| QA-25-UI-03 | Redesign navigation /admin/households | PASS | Hộ gia đình | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-25-UI-04 | Redesign navigation /admin/residents | PASS | Nhân khẩu và cư trú | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-25-UI-05 | Redesign navigation /admin/resident | PASS | Tài khoản | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-25-UI-06 | Redesign navigation /admin/bill | PASS | Khoản thu và hóa đơn | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-admin-bill.png](evidence/screenshots/v2-admin-bill.png) |  |
| QA-25-UI-07 | Redesign navigation /admin/fee-campaigns | PASS | Đợt thu và loại phí | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-25-UI-08 | Redesign navigation /admin/utilities | PASS | Điện, nước và Internet | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-25-UI-09 | Redesign navigation /admin/fee-statistics | PASS | Báo cáo tài chính | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-admin-fee-statistics.png](evidence/screenshots/v2-admin-fee-statistics.png) |  |
| QA-25-UI-10 | Redesign navigation /admin/vehicles | PASS | Phương tiện | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-25-UI-11 | Redesign navigation /admin/parking | PASS | Bãi đỗ xe | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-admin-parking.png](evidence/screenshots/v2-admin-parking.png) |  |
| QA-25-UI-12 | Redesign navigation /admin/notifications | PASS | Thông báo | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-20-UI-01 | Resident sign-in and resident route guard | PASS | Resident redirected to /user/profile | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-resident-home.png](evidence/screenshots/v2-resident-home.png) |  |
| QA-20-UI-02 | Resident navigation /user/profile-user | PASS | Hồ sơ cá nhân | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-resident-profile-user.png](evidence/screenshots/v2-resident-profile-user.png) |  |
| QA-20-UI-03 | Resident navigation /user/billing | PASS | Danh sách thông báo của bạn | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-resident-billing.png](evidence/screenshots/v2-resident-billing.png) |  |
| QA-20-UI-04 | Resident navigation /user/requests | PASS | Gửi yêu cầu / phản ánh | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-resident-requests.png](evidence/screenshots/v2-resident-requests.png) |  |
| QA-14-UI-01 | Issued invoice visible and line items open | PASS | 7 lines rendered with total 3.470.000 VND | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-invoice-detail.png](evidence/screenshots/v2-invoice-detail.png) |  |
| QA-14-UI-02 | No duplicate invoice card and table | PASS | [{"width":1920,"table":1,"cards":0,"scrollWidth":1920,"height":1080,"headings":[]},{"width":1440,"table":1,"cards":0,"scrollWidth":1440,"height":900,"headings":[]},{"width":1024,"table":1,"cards":0,"scrollWidth":1024,"height":768,"headings":[]},{"width":390,"table":0,"cards":1,"scrollWidth":390,"height":844,"headings":[]}] | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-invoices-1920.png](evidence/screenshots/v2-invoices-1920.png) · [v2-invoices-1440.png](evidence/screenshots/v2-invoices-1440.png) · [v2-invoices-1024.png](evidence/screenshots/v2-invoices-1024.png) · [v2-invoices-390.png](evidence/screenshots/v2-invoices-390.png) |  |
| QA-15-UI-01 | Generate invoice QR and validate target and amount | PASS | Loopback confirmation URL, amount 3470000 VND and image rendered | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-qr-modal.png](evidence/screenshots/v2-qr-modal.png) |  |
| QA-02-UI-01 | QR confirmation restricted to invoice owner | PASS | Another household received HTTP 403 | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-qr-other-household.png](evidence/screenshots/v2-qr-other-household.png) |  |
| QA-15-UI-02 | Authenticate on mobile and confirm QR simulation | PASS | Resident authenticated in a separate 390 px context and received the simulated receipt | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-qr-phone-confirmation.png](evidence/screenshots/v2-qr-phone-confirmation.png) · [v2-qr-phone-receipt.png](evidence/screenshots/v2-qr-phone-receipt.png) |  |
| QA-15-UI-03 | QR polling updates desktop payment state | PASS | Open desktop page displayed paid invoice after polling | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-invoice-paid.png](evidence/screenshots/v2-invoice-paid.png) |  |
| QA-15-UI-04 | Repeat QR confirmation and compare persisted payment | NOT RUN | The standalone browser replay assertion ended before sending a repeat request. The existing QR suite independently verified replay and SQL verified one successful payment. | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-16-UI-01 | Discover open voluntary campaigns on resident mobile | PASS | All three funds and contribution actions visible | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-mobile-funds.png](evidence/screenshots/v2-mobile-funds.png) |  |
| QA-16-UI-02 | Submit voluntary amount and confirm QR contribution | PASS | Voluntary contribution receipt rendered | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-voluntary-receipt.png](evidence/screenshots/v2-voluntary-receipt.png) |  |
| QA-14-UI-03 | Invoice issuance while resident billing is open | FAIL | Invoice was absent in the open view for 7 seconds after issue; explicit refresh displayed INV-160dfc28d6dcfd9283bdc3d3204f39efd79af9b3450271c3 | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-billing-after-issue-before-refresh.png](evidence/screenshots/v2-billing-after-issue-before-refresh.png) · [v2-billing-after-manual-refresh.png](evidence/screenshots/v2-billing-after-manual-refresh.png) | BUG-INV-002 |
| QA-21-UI-01 | Resident invoice close by keyboard and session logout | PASS | Dialog closed by Escape and protected billing redirected after logout | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |  |
| QA-25-UI-V1-01 | Original production build administrator login | PASS | Original admin logged in and loaded /admin/data-tables | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-admin-home.png](evidence/screenshots/v1-admin-home.png) |  |
| QA-25-UI-V1-2 | Original route /admin/apartment | PASS | GET /api/admin/apartments returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-admin-apartment.png](evidence/screenshots/v1-admin-apartment.png) |  |
| QA-25-UI-V1-3 | Original route /admin/households | PASS | GET /api/admin/households returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |  |
| QA-25-UI-V1-4 | Original route /admin/residents | PASS | GET /api/admin/residents returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |  |
| QA-25-UI-V1-5 | Original route /admin/resident | PASS | GET /api/admin/users returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |  |
| QA-25-UI-V1-6 | Original route /admin/bill | PASS | GET /api/admin/bills returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-admin-bill.png](evidence/screenshots/v1-admin-bill.png) |  |
| QA-25-UI-V1-7 | Original route /admin/vehicles | PASS | GET /api/admin/vehicles returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |  |
| QA-25-UI-V1-8 | Original route /admin/parking | PASS | GET /api/admin/parking-lots returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |  |
| QA-25-UI-V1-9 | Original route /admin/utilities | PASS | GET /api/admin/utilities returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |  |
| QA-25-UI-V1-10 | Original route /admin/fee-campaigns | PASS | GET /api/admin/fee-campaigns returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |  |
| QA-25-UI-V1-11 | Original route /admin/fee-statistics | PASS | GET /api/admin/fee-statistics returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-admin-fee-statistics.png](evidence/screenshots/v1-admin-fee-statistics.png) |  |
| QA-25-UI-V1-12 | Original resident billing loads against the same backend | PASS | Original received the settled QA household invoice | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-resident-payment.png](evidence/screenshots/v1-resident-payment.png) |  |
| QA-19-UI-01 | Final Dashboard amounts and staff counts | PASS | Mandatory receivable 32,284,300; debt 28,764,300; verified collection 3,622,000 VND | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v2-final-dashboard.png](evidence/screenshots/v2-final-dashboard.png) |  |
| QA-21-UI-03 | Dark mode and accessible header theme control | PASS | Dark class applied, dashboard visible, then restored light theme | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v2-final-dashboard-dark.png](evidence/screenshots/v2-final-dashboard-dark.png) |  |
| QA-17-UI-01 | Desktop and mobile apartment bulk preview and confirmation | PASS | Duplicate failed and preserved values; one corrected preview and one commit created two apartments | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v2-bulk-duplicate.png](evidence/screenshots/v2-bulk-duplicate.png) · [v2-bulk-mobile-preview.png](evidence/screenshots/v2-bulk-mobile-preview.png) |  |
| QA-14-UI-04 | Full invoice identifier is copied from compact display | PASS | Compact invoice identifier copied in full | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |  |
| QA-20-UI-05 | Reach resident request from mobile portal navigation | PASS | Mobile home shortcut opened resident request form | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v2-mobile-requests.png](evidence/screenshots/v2-mobile-requests.png) |  |
| QA-22-DB-01 | Fresh migration and Hibernate validation | PASS | V1–V4 applied and validated; JPA initialization succeeded. | [live-startup.log](evidence/backend/live-startup.log) |  |
| QA-22-DB-02 | Sequential upgrade and preservation | PASS | V1, V2, V3 and V4 each applied one migration. V4 validation and legacy data assertion passed. | [flyway-upgrade.log](evidence/database/flyway-upgrade.log) |  |
| QA-22-DB-03 | Check schema constraints and active head invariant | PASS | Information Schema returned constraints. The active-head exception query returned no household. | [reconciliation.tsv](evidence/database/reconciliation.tsv) |  |
| QA-22-DB-04 | Check frozen migration files against release | PASS | No migration path diff. SHA-256 recorded for four files. | [migration-diff-v2-tag.txt](evidence/security/migration-diff-v2-tag.txt) · [migration-sha256.txt](evidence/security/migration-sha256.txt) |  |
| QA-19-DB-01 | Independent billing and payment totals | PASS | Seven lines 3,470,000; mandatory due 32,284,300; debt 28,764,300; collections 3,622,000 VND. Zero duplicate invoice settlement groups. | [reconciliation.tsv](evidence/database/reconciliation.tsv) |  |
| QA-16-DB-01 | Ledger income and non-donor debt | PASS | Four voluntary receipts total 102,000 VND. Non-donor due, debt and ledger sums all 0. | [reconciliation.tsv](evidence/database/reconciliation.tsv) |  |
| QA-24-TOOL-01 | Backend Maven package | PASS | Full packaging lifecycle recovered and completed successfully. | [maven-final-package-summary.log](evidence/backend/maven-final-package-summary.log) |  |
| QA-24-TOOL-02 | Original frontend production build | PASS | Production bundle compiled with existing ESLint warnings. | [v1-build.log](evidence/frontend/v1-build.log) |  |
| QA-24-TOOL-03 | V2 TypeScript check | PASS | tsc -b exit 0. | [v2-typecheck.log](evidence/frontend/v2-typecheck.log) |  |
| QA-24-TOOL-04 | V2 lint | PASS | pnpm lint exit 0. | [v2-lint.log](evidence/frontend/v2-lint.log) |  |
| QA-24-TOOL-05 | V2 production build | PASS | pnpm build exit 0. | [v2-build.log](evidence/frontend/v2-build.log) |  |
| QA-23-STAT-01 | Dependency inventory and vendor spot checks | PASS | Recorded Spring Security, embedded Tomcat and Vite matches with vendor severity and conditions. | [07-security-audit.md](07-security-audit.md) |  |
| QA-21-MAN-01 | Visual review of actual responsive screenshots | PASS | Reviewed desktop, tablet and mobile images, including invoices and mobile bulk dialogue. | [08-ui-ux-audit.md](08-ui-ux-audit.md) |  |

## Coherent business scenario and independent follow-ups

The API fixture and browser run used the same business database. The table shows completed steps, blocked parts and independent follow-ups. It does not claim a continuous 30-step browser pass.

| Step | Business action | Observed scope | Evidence case |
| --- | --- | --- | --- |
| 1 | Administrator sign-in | Chrome and API | QA-24-UI-01, QA-01-API-01 |
| 2 | Create apartments | API and Chrome bulk dialog | QA-17-API-01, QA-17-UI-01 |
| 3 | Create rooms | Actual room bulk API | QA-17-API-02 |
| 4 | Create resident profiles | Actual resident bulk API | QA-17-API-03 |
| 5 | Create households | API and occupancy verification | QA-04-API-01 |
| 6 | Assign heads and members | API plus direct active-head check | QA-04-API-01, QA-22-DB-03 |
| 7 | Create resident accounts | Eight admin-created accounts, two logins | QA-07-API-01, QA-01-API-04 |
| 8 | Register residence event | Independent temporary absence follow-up | QA-06-API-01 |
| 9 | Register motorbikes and cars | 28 API registrations | QA-17-API-06 |
| 10 | Create parking positions | Ten positions through bulk API | QA-17-API-07 |
| 11 | Register rental | One live active rental; historical end blocked | QA-09-API-01, QA-09-API-02 |
| 12 | Configure fee types and campaigns | Catalog read, fee campaign creation and open via API | QA-10-API-01, QA-11-API-01 |
| 13 | Input electricity, water and Internet | Three provider notices through API | QA-13-API-01 through 03 |
| 14 | Generate monthly charges | Seven independent expected totals matched | QA-12-API-01 |
| 15 | Create additional individual charges | Ad hoc charges in shared batch; dedicated one-by-one UI action pending | QA-17-API-04 |
| 16 | Create charges in bulk | Multi-household preview, commit and retry | QA-17-API-04 |
| 17 | Create invoices in bulk | Two drafts previewed, created and retried | QA-17-API-05 |
| 18 | Issue invoices | API draft-to-issued transition | QA-14-API-01 |
| 19 | Resident signs in | V2 desktop and mobile browser | QA-20-UI-01, QA-15-UI-02 |
| 20 | Resident sees issued invoice | Fresh navigation passed; open tab stale until refresh | QA-14-UI-01, QA-14-UI-03 |
| 21 | Open invoice lines | Seven rendered rows in Chrome | QA-14-UI-01 |
| 22 | Resident confirms QR | Actual UI simulation, separate mobile session | QA-15-UI-02 |
| 23 | Administrator verifies settlement | Admin statistics and independent ledger; dedicated admin payment-detail browser step pending | QA-19-API-02, QA-19-UI-01, QA-19-DB-01 |
| 24 | Another invoice paid by cash | API valid/full, wrong-amount and duplicate outcomes | QA-15-API-01 |
| 25 | Open voluntary campaigns | All three foundational funds through API | QA-16-API-01 |
| 26 | Resident contributes | Mobile Chrome and all three funds validated with additional API runs | QA-16-UI-02, QA-16-API-03/04/06 |
| 27 | Independent non-donor household | Zero gift records and discoverable campaigns | QA-16-API-05 |
| 28 | Verify non-donor has no mandatory debt | SQL and API agree at zero | QA-16-DB-01 |
| 29 | Notifications and requests | Resident notification page and request review/ownership. Full notification flows pending. | QA-18-API-01, QA-20-UI-03 |
| 30 | Dashboard and final reconciliation | SQL, API and Dashboard totals matched | QA-19-DB-01, QA-19-API-02, QA-19-UI-01 |

[Detailed inventory](03-test-cases.md) · [All structured rows](test-results.csv)

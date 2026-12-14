# Regression and final automated results

The original 394 PASS, 3 FAIL, 3 BLOCKED, 49 NOT RUN and 1 NOT APPLICABLE results are historical. Suite cases below come from the final source tree. The targeted Maven and V2 runs are reported separately and excluded from final suite counts. The five profile-gated cases are taken from the separate QR suite. Repeated smoke and harness attempts contribute only their final case disposition.

| Final automated suite | PASS | FAIL | NOT RUN |
| --- | --- | --- | --- |
| Maven | 200 | 0 | 0 |
| V1 automated | 8 | 0 | 0 |
| V2 automated | 80 | 0 | 0 |

| Current non-suite layer | PASS | FAIL | BLOCKED | NOT RUN |
| --- | --- | --- | --- | --- |
| API | 60 | 0 | 1 | 6 |
| Browser | 61 | 0 | 1 | 21 |
| Database | 3 | 0 | 0 | 2 |
| Static | 1 | 0 | 1 | 0 |
| Build | 4 | 0 | 0 | 0 |
| Manual | 0 | 0 | 3 | 0 |

Targeted runs included 9 backend apartment cases and 4 V2 password input cases. Maven compiler-resource shutdown errors and a Vitest browser connection timeout occurred during setup; succeeding reruns are included in evidence.

| Case | Layer | Status | Observed result | Evidence |
| --- | --- | --- | --- | --- |
| QA-01-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-01-API-02 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-01-API-03 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-02-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-02 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-03 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-03-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-04-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-03-API-02 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-07-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-01-API-04 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-02-API-02 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-06 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-07 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-09-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-10-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-11-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-08-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-13-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-13-API-02 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-13-API-03 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-12-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-04 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-05 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-14-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-02-API-03 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-15-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-16-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-18-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-19-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-23-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-11 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-12 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-13 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-14 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-15 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-16 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-17-API-17 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-06-API-01 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-11-API-02 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-16-API-02 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-16-API-06 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-16-API-03 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-16-API-04 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-16-API-05 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| QA-02-API-04 | API | PASS | Expected assertions satisfied | [workflows.jsonl](evidence/api/workflows.jsonl) |
| GAP-02-5 | API | PASS | Other household denied and owner read action succeeded | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| GAP-04-9 | API | PASS | Both conflicts denied, three memberships and one head preserved | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| RT-FEE-TYPE | API | PASS | Custom code created, duplicate denied, and active flag set to false | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| GAP-11-19 | API | PASS | Three invalid configurations denied | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| RT-UTIL-BOUNDARY | API | PASS | All three types reject negatives, persist zero and accept unissued edits | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| GAP-14-22 | API | PASS | Original invoice cancelled with line preserved; replacement issued for 50,000 VND; invalid grouping and paid cancellation denied | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| RT-BULK-CAP | API | PASS | 100 valid rows previewed, 101 rejected and no records persisted | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| RT-EMPTY-PORTAL | API | PASS | API returned four empty scoped lists for unassigned resident | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| GAP-01-1 | API | PASS | Profile HTTP 200 before and 401 after 6500 ms on dedicated expiry instance | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| RT-STAT-CURRENT | API | PASS | {"totalReceivable":32314300,"mandatoryDebt":28794300,"verifiedCollected":3622000} | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| QA-09-API-02 | API | PASS | Previously active rental ended on 2026-12-14 and retained its history | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| GAP-09-16 | API | PASS | Incompatible car denied; concurrent motorbike requests returned 201 and 409 | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| GAP-18-39 | API | PASS | Invoice already issued, retry returned HTTP 400 with unchanged notification IDs | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| QA-21-UI-02 | Browser | PASS | {"show":"Hiện mật khẩu","hide":"Ẩn mật khẩu"} | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-login-password-toggle.png](evidence/screenshots/v2-login-password-toggle.png) |
| QA-24-UI-01 | Browser | PASS | Admin authenticated through production preview | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-login-1440.png](evidence/screenshots/v2-login-1440.png) · [v2-admin-dashboard-1440.png](evidence/screenshots/v2-admin-dashboard-1440.png) |
| QA-21-UI-1920 | Browser | PASS | Viewport 1920px; document scroll width 1920px | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-dashboard-1920.png](evidence/screenshots/v2-dashboard-1920.png) |
| QA-21-UI-1440 | Browser | PASS | Viewport 1440px; document scroll width 1440px | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-dashboard-1440.png](evidence/screenshots/v2-dashboard-1440.png) |
| QA-21-UI-1024 | Browser | PASS | Viewport 1024px; document scroll width 1024px | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-dashboard-1024.png](evidence/screenshots/v2-dashboard-1024.png) |
| QA-21-UI-390 | Browser | PASS | Viewport 390px; document scroll width 390px | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-dashboard-390.png](evidence/screenshots/v2-dashboard-390.png) |
| QA-25-UI-01 | Browser | PASS | Hồ sơ cá nhân | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-25-UI-02 | Browser | PASS | Căn hộ | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-admin-apartment.png](evidence/screenshots/v2-admin-apartment.png) |
| QA-25-UI-03 | Browser | PASS | Hộ gia đình | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-25-UI-04 | Browser | PASS | Nhân khẩu và cư trú | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-25-UI-05 | Browser | PASS | Tài khoản | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-25-UI-06 | Browser | PASS | Khoản thu và hóa đơn | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-admin-bill.png](evidence/screenshots/v2-admin-bill.png) |
| QA-25-UI-07 | Browser | PASS | Đợt thu và loại phí | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-25-UI-08 | Browser | PASS | Điện, nước và Internet | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-25-UI-09 | Browser | PASS | Báo cáo tài chính | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-admin-fee-statistics.png](evidence/screenshots/v2-admin-fee-statistics.png) |
| QA-25-UI-10 | Browser | PASS | Phương tiện | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-25-UI-11 | Browser | PASS | Bãi đỗ xe | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-admin-parking.png](evidence/screenshots/v2-admin-parking.png) |
| QA-25-UI-12 | Browser | PASS | Thông báo | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-20-UI-01 | Browser | PASS | Resident redirected to /user/profile | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-resident-home.png](evidence/screenshots/v2-resident-home.png) |
| QA-20-UI-02 | Browser | PASS | Hồ sơ cá nhân | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-resident-profile-user.png](evidence/screenshots/v2-resident-profile-user.png) |
| QA-20-UI-03 | Browser | PASS | Danh sách thông báo của bạn | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-resident-billing.png](evidence/screenshots/v2-resident-billing.png) |
| QA-20-UI-04 | Browser | PASS | Gửi yêu cầu / phản ánh | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-resident-requests.png](evidence/screenshots/v2-resident-requests.png) |
| QA-14-UI-01 | Browser | PASS | 7 lines rendered with total 3.470.000 VND | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-invoice-detail.png](evidence/screenshots/v2-invoice-detail.png) |
| QA-14-UI-02 | Browser | PASS | [{"width":1920,"table":1,"cards":0,"scrollWidth":1920,"height":1080,"headings":[]},{"width":1440,"table":1,"cards":0,"scrollWidth":1440,"height":900,"headings":[]},{"width":1024,"table":1,"cards":0,"scrollWidth":1024,"height":768,"headings":[]},{"width":390,"table":0,"cards":1,"scrollWidth":390,"height":844,"headings":[]}] | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-invoices-1920.png](evidence/screenshots/v2-invoices-1920.png) · [v2-invoices-1440.png](evidence/screenshots/v2-invoices-1440.png) · [v2-invoices-1024.png](evidence/screenshots/v2-invoices-1024.png) · [v2-invoices-390.png](evidence/screenshots/v2-invoices-390.png) |
| QA-15-UI-01 | Browser | PASS | Loopback confirmation URL, amount 3470000 VND and image rendered | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-qr-modal.png](evidence/screenshots/v2-qr-modal.png) |
| QA-02-UI-01 | Browser | PASS | Another household received HTTP 403 | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-qr-other-household.png](evidence/screenshots/v2-qr-other-household.png) |
| QA-15-UI-02 | Browser | PASS | Resident authenticated in a separate 390 px context and received the simulated receipt | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-qr-phone-confirmation.png](evidence/screenshots/v2-qr-phone-confirmation.png) · [v2-qr-phone-receipt.png](evidence/screenshots/v2-qr-phone-receipt.png) |
| QA-15-UI-03 | Browser | PASS | Open desktop page displayed paid invoice after polling | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-invoice-paid.png](evidence/screenshots/v2-invoice-paid.png) |
| QA-15-UI-04 | Browser | PASS | Repeat confirmation HTTP 200; exactly one payment for invoice | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| QA-16-UI-01 | Browser | PASS | All three funds and contribution actions visible | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-mobile-funds.png](evidence/screenshots/v2-mobile-funds.png) |
| QA-16-UI-02 | Browser | PASS | Voluntary contribution receipt rendered | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-voluntary-receipt.png](evidence/screenshots/v2-voluntary-receipt.png) |
| QA-14-UI-03 | Browser | PASS | Invoice appeared automatically; explicit refresh displayed INV-160dfc28d6dcfd9283bdc3d3204f39efd79af9b3450271c3 | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-billing-after-issue-before-refresh.png](evidence/screenshots/v2-billing-after-issue-before-refresh.png) · [v2-billing-after-manual-refresh.png](evidence/screenshots/v2-billing-after-manual-refresh.png) |
| QA-21-UI-01 | Browser | PASS | Dialog closed by Escape and protected billing redirected after logout | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| RT-PWD-SHARED | Browser | PASS | Registration and profile toggled with keyboard, labels and titles updated | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [profile-password-accessible-toggle.png](evidence/screenshots/profile-password-accessible-toggle.png) |
| RT-INV-LIFECYCLE | Browser | PASS | Single request during 4.4-second hold, polling resumed, zero additional calls after route exit | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) |
| GAP-03-6 | Browser | PASS | Both invalid inputs blocked, floor 30 created, floor 1 saved, search/reset and deletion passed | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [apartment-floor-inline-validation.png](evidence/screenshots/apartment-floor-inline-validation.png) |
| RT-BULK-01 | Browser | PASS | Row 2 rejected, direct batch rolled back, two entries created with one request | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-floor-row-error.png](evidence/screenshots/bulk-floor-row-error.png) · [bulk-preview-bulk-apartments.png](evidence/screenshots/bulk-preview-bulk-apartments.png) |
| GAP-17-31 | Browser | PASS | Room preview, confirmation and persisted room verified | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-bulk-apartments-2-rooms.png](evidence/screenshots/bulk-preview-bulk-apartments-2-rooms.png) |
| GAP-17-32 | Browser | PASS | Resident profile submitted through the modal to the resident bulk endpoint | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-bulk-residents.png](evidence/screenshots/bulk-preview-bulk-residents.png) |
| GAP-17-35 | Browser | PASS | Selected a household and committed one vehicle through the bulk API | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-bulk-vehicles.png](evidence/screenshots/bulk-preview-bulk-vehicles.png) |
| GAP-17-36 | Browser | PASS | Parking position previewed and confirmed in the modal | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-bulk-parking-lots.png](evidence/screenshots/bulk-preview-bulk-parking-lots.png) |
| RT-REQUEST-BROWSER | Browser | PASS | 201, resident history updated and unrelated resident denied | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [resident-request-submission.png](evidence/screenshots/resident-request-submission.png) |
| GAP-01-4 | Browser | PASS | Password update succeeded, old password returned 401, and new password signed in through V2 | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) |
| GAP-17-33 | Browser | PASS | One commit returned two charges totaling 30,000 VND | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-lưu-tất-cả.png](evidence/screenshots/bulk-preview-lưu-tất-cả.png) |
| GAP-17-34 | Browser | PASS | Bulk confirmation succeeded for two households; resident view reflected own 15,000 VND invoice within the test window (4530 ms after admin dialog closed), other-household 403 | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-tạo-và-phát-hành.png](evidence/screenshots/bulk-preview-tạo-và-phát-hành.png) · [bulk-issued-existing-resident.png](evidence/screenshots/bulk-issued-existing-resident.png) |
| QA-25-UI-V1-01 | Browser | PASS | Original admin logged in and loaded /admin/data-tables | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-admin-home.png](evidence/screenshots/v1-admin-home.png) |
| QA-25-UI-V1-2 | Browser | PASS | GET /api/admin/apartments returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-admin-apartment.png](evidence/screenshots/v1-admin-apartment.png) |
| QA-25-UI-V1-3 | Browser | PASS | GET /api/admin/households returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |
| QA-25-UI-V1-4 | Browser | PASS | GET /api/admin/residents returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |
| QA-25-UI-V1-5 | Browser | PASS | GET /api/admin/users returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |
| QA-25-UI-V1-6 | Browser | PASS | GET /api/admin/bills returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-admin-bill.png](evidence/screenshots/v1-admin-bill.png) |
| QA-25-UI-V1-7 | Browser | PASS | GET /api/admin/vehicles returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |
| QA-25-UI-V1-8 | Browser | PASS | GET /api/admin/parking-lots returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |
| QA-25-UI-V1-9 | Browser | PASS | GET /api/admin/utilities returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |
| QA-25-UI-V1-10 | Browser | PASS | GET /api/admin/fee-campaigns returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |
| QA-25-UI-V1-11 | Browser | PASS | GET /api/admin/fee-statistics returned 200 | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-admin-fee-statistics.png](evidence/screenshots/v1-admin-fee-statistics.png) |
| QA-25-UI-V1-12 | Browser | PASS | Original received the settled QA household invoice | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v1-resident-payment.png](evidence/screenshots/v1-resident-payment.png) |
| QA-19-UI-01 | Browser | PASS | Mandatory receivable 32,314,300; debt 28,794,300; verified collection 3,622,000 VND | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v2-final-dashboard.png](evidence/screenshots/v2-final-dashboard.png) |
| QA-21-UI-03 | Browser | PASS | Dark class applied, dashboard visible, then restored light theme | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v2-final-dashboard-dark.png](evidence/screenshots/v2-final-dashboard-dark.png) |
| QA-14-UI-04 | Browser | PASS | Compact invoice identifier copied in full | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) |
| QA-20-UI-05 | Browser | PASS | Mobile home shortcut opened resident request form | [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl) · [v2-mobile-requests.png](evidence/screenshots/v2-mobile-requests.png) |
| RT-FIN-SQL | Database | PASS | {"totalReceivable":32314300,"mandatoryDebt":28794300,"verifiedCollected":3622000} | [checks.jsonl](evidence/database/checks.jsonl) · [final-totals.json](evidence/database/final-totals.json) · [acceptance.jsonl](evidence/api/acceptance.jsonl) · [v2-final-dashboard.png](evidence/screenshots/v2-final-dashboard.png) |
| RT-FIN-INTEGRITY | Database | PASS | 3,470,000 VND invoice; zero duplicates, active invoice mismatches and non-donor debt | [checks.jsonl](evidence/database/checks.jsonl) · [final-totals.json](evidence/database/final-totals.json) |
| RT-FLYWAY | Database | PASS | Native MySQL 8.4.13; four migrations applied from empty and validated | [checks.jsonl](evidence/database/checks.jsonl) · [live-startup.log](evidence/backend/live-startup.log) · [migration-diff.txt](evidence/database/migration-diff.txt) |
| RT-SEC-SCAN | Static | PASS | Original npm audit 66 findings, redesigned pnpm audit 35 findings, backend OSV matched 141 distinct advisories across 33 of 199 scanned coordinates. Deployment triage remains open. | [checks.jsonl](evidence/security/checks.jsonl) · [dependency-review.md](evidence/security/dependency-review.md) · [v1-audit-full.json](evidence/security/v1-audit-full.json) · [v2-audit-full.json](evidence/security/v2-audit-full.json) · [backend-osv-by-package.json](evidence/security/backend-osv-by-package.json) |
| BUILD-BE | Build | PASS | Command succeeded | [maven-final-summary.log](evidence/backend/maven-final-summary.log) |
| BUILD-V1 | Build | PASS | Command succeeded | [v1-build.log](evidence/frontend/v1-build.log) |
| BUILD-V2 | Build | PASS | Command succeeded | [v2-build.log](evidence/frontend/v2-build.log) |
| LINT-V2 | Build | PASS | Command succeeded | [v2-lint.log](evidence/frontend/v2-lint.log) |

[Final backend build](evidence/backend/maven-final-summary.log) · [QR suite](evidence/backend/maven-qr-summary.log) · [V2 suite](evidence/frontend/v2-suite.log) · [Original suite](evidence/frontend/v1-suite.log)

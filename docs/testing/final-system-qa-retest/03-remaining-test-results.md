# Remaining acceptance coverage

A — mandatory business or release-critical. B — additional UI or non-critical acceptance. C — external, physical or environment-dependent. A case stays open when an observed subcheck covers only part of its original expectation.

| Class | Baseline ID | Original case | Before | After | Result / limitation | Evidence |
| --- | --- | --- | --- | --- | --- | --- |
| A | QA-09-API-02 | End a rental and retain history | BLOCKED | PASS | Previously active rental ended on 2026-12-14 and retained its history | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| A | QA-15-UI-04 | Repeat QR confirmation and compare persisted payment | NOT RUN | PASS | Repeat confirmation HTTP 200; exactly one payment for invoice | [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) |
| A | GAP-01-1 | Session expires under running business configuration | NOT RUN | PASS | Profile HTTP 200 before and 401 after 6500 ms on dedicated expiry instance | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| A | GAP-01-2 | Registration and recovery through live V2 screens | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| C | GAP-01-3 | Live Gmail registration and recovery delivery | BLOCKED | BLOCKED | Approved Gmail mailbox and SMTP secret were unavailable. The unchanged internal OTP suite ran. |  |
| A | GAP-01-4 | Password change and prior password rejection | NOT RUN | PASS | Password update succeeded, old password returned 401, and new password signed in through V2 | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) |
| A | GAP-02-5 | Notification ownership by object ID | NOT RUN | PASS | Other household denied and owner read action succeeded | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| A | GAP-03-6 | Apartment edits, search, filters, reset and eligible deletion | NOT RUN | PASS | Both invalid inputs blocked, floor 30 created, floor 1 saved, search/reset and deletion passed | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [apartment-floor-inline-validation.png](evidence/screenshots/apartment-floor-inline-validation.png) |
| B | GAP-03-7 | Room edit and deletion with count reset | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-04-8 | Head transfer, member removal and household history | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-04-9 | Conflicting membership or household date operations | NOT RUN | PASS | Both conflicts denied, three memberships and one head preserved | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| B | GAP-05-10 | Resident editor validation and historical record search | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-05-11 | Duplicate identity and supported deactivation | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-06-12 | Move in/out, temporary stay and relationship history | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| B | GAP-07-13 | Account edit, role changes and disabled account access | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| B | GAP-08-14 | Vehicle edit, normalized duplicate plate and end registration | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| B | GAP-09-15 | Parking filters, availability and historical rental edit | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-09-16 | Concurrent parking and type compatibility | NOT RUN | PASS | Incompatible car denied; concurrent motorbike requests returned 201 and 409 | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| B | GAP-10-17 | Fee catalog edits, units, custom and inactive types | NOT RUN | NOT RUN | RT-FEE-TYPE checked custom catalog via API. UI unit-edit coverage is open. |  |
| A | GAP-11-18 | Campaign edit, close/cancel and invalid transitions | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| B | GAP-11-19 | Recurring campaign duplicate and unusual dates | NOT RUN | PASS | Three invalid configurations denied | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| A | GAP-12-20 | Independent ad hoc, rounding and cancellation workflow | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-13-21 | Edit utility notices, zero/negative inputs and report filters | NOT RUN | NOT RUN | RT-UTIL-BOUNDARY verified API zero, negative and edit behavior. The browser report and filters remain open. |  |
| A | GAP-14-22 | Cancellation, reissue and invalid invoice groupings | NOT RUN | PASS | Original invoice cancelled with line preserved; replacement issued for 50,000 VND; invalid grouping and paid cancellation denied | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| B | GAP-14-23 | Admin invoice print/export and issuance UI | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-15-24 | Elapsed wall-clock QR expiry and regeneration | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| C | GAP-15-25 | Physical phone QR scan over LAN | NOT RUN | BLOCKED | No authorized physical phone and isolated LAN configuration were available. |  |
| C | GAP-15-26 | Real bank, VietQR settlement and human reconciliation | NOT RUN | BLOCKED | No provider sandbox or authorized banking evidence was provided. |  |
| C | GAP-15-27 | Manual reconciliation with controlled fixture | NOT RUN | BLOCKED | No authorized independent provider reconciliation fixture was available. |  |
| A | GAP-16-28 | Custom, closed and cancelled fund behavior and cash flow | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-16-29 | Unsuccessful contribution and refund reporting | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| B | GAP-17-30 | Exactly 100 valid rows at batch boundary | NOT RUN | NOT RUN | RT-BULK-CAP verified the apartment preview accepts 100 and rejects 101. Exact 100-row commits for the other operations remain open. |  |
| A | GAP-17-31 | BULK-02 rooms modal, desktop and mobile | NOT RUN | PASS | Room preview, confirmation and persisted room verified | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-bulk-apartments-2-rooms.png](evidence/screenshots/bulk-preview-bulk-apartments-2-rooms.png) |
| A | GAP-17-32 | BULK-03 resident modal, desktop and mobile | NOT RUN | PASS | Resident profile submitted through the modal to the resident bulk endpoint | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-bulk-residents.png](evidence/screenshots/bulk-preview-bulk-residents.png) |
| A | GAP-17-33 | BULK-04 charges modal, desktop and mobile | NOT RUN | PASS | One commit returned two charges totaling 30,000 VND | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-lưu-tất-cả.png](evidence/screenshots/bulk-preview-lưu-tất-cả.png) |
| A | GAP-17-34 | BULK-05 invoices modal, desktop and mobile | NOT RUN | PASS | Bulk confirmation succeeded for two households; resident view reflected own 15,000 VND invoice within the test window (4530 ms after admin dialog closed), other-household 403 | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-tạo-và-phát-hành.png](evidence/screenshots/bulk-preview-tạo-và-phát-hành.png) · [bulk-issued-existing-resident.png](evidence/screenshots/bulk-issued-existing-resident.png) |
| A | GAP-17-35 | BULK-06 vehicles modal, desktop and mobile | NOT RUN | PASS | Selected a household and committed one vehicle through the bulk API | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-bulk-vehicles.png](evidence/screenshots/bulk-preview-bulk-vehicles.png) |
| A | GAP-17-36 | BULK-07 parking positions modal, desktop and mobile | NOT RUN | PASS | Parking position previewed and confirmed in the modal | [acceptance.jsonl](evidence/frontend/acceptance.jsonl) · [bulk-preview-bulk-parking-lots.png](evidence/screenshots/bulk-preview-bulk-parking-lots.png) |
| B | GAP-17-37 | Rapid double-click and inline error association for all seven | NOT RUN | NOT RUN | Rapid repeated confirmations were checked for apartments and charges. Remaining dialogs need that targeted replay. |  |
| A | GAP-18-38 | Manual notification compose, mark read and live request response | NOT RUN | NOT RUN | GAP-02-5 verified scoped delivery and read via API. RT-REQUEST-BROWSER verified actual resident request submission. The full admin compose and response UI sequence is open. |  |
| A | GAP-18-39 | No duplicate financial notification after retries | NOT RUN | PASS | Invoice already issued, retry returned HTTP 400 with unchanged notification IDs | [acceptance.jsonl](evidence/api/acceptance.jsonl) |
| B | GAP-19-40 | Chart and report filters with zero/empty rendering | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-19-41 | Financial reconciliation of legacy, cancelled, failed and refunded records | NOT RUN | NOT RUN | Independent SQL and API checked settlement, cancellation and active totals. Legacy, refund and failed-payment combinations remain open. |  |
| A | GAP-20-42 | Resident with no household and empty billing | NOT RUN | NOT RUN | RT-EMPTY-PORTAL verified empty scope via API. All resident-browser route variations remain open. |  |
| B | GAP-20-43 | Resident request browser submit and profile update | NOT RUN | NOT RUN | RT-REQUEST-BROWSER verified resident request submission and ownership. Profile mutation coverage is separate. |  |
| B | GAP-21-44 | Full accessibility and usability traversal | NOT RUN | NOT RUN | Four viewport sizes, keyboard toggle and escape dismissal passed. Full accessibility traversal remains open. |  |
| A | GAP-22-45 | Multiple diverse legacy snapshots and rollback under load | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| A | GAP-23-46 | Focused input safety and error leakage review | NOT RUN | NOT RUN | This complete acceptance scenario was not executed in the retest. |  |
| C | GAP-23-47 | Full backend and frontend dependency vulnerability scans | BLOCKED | BLOCKED | Both registry audits and 199 of 200 bundled backend coordinates were scanned. Full advisory triage and deployment sign-off are pending. |  |
| C | GAP-24-48 | Production environment load and soak | NOT RUN | BLOCKED | No production-shaped staging environment or authorized load target. |  |
| A | GAP-25-49 | Complete route-by-route CRUD and validation parity | NOT RUN | NOT RUN | Route and core interaction samples were run in both clients. Full CRUD and error-state comparison remains open. |  |
| A | GAP-E2E-50 | Complete 30-step business acceptance scenario | NOT RUN | NOT RUN | A coherent fixture covered invoice, cash and QR journeys via real API and browser. All 30 steps were not executed in one uninterrupted session. |  |

[Manual external instructions](07-release-readiness.md) · [Historical results](../final-system-qa/test-results.csv)

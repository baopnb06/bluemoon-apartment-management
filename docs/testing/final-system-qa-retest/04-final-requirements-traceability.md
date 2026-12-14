# Final requirements traceability

FR identifiers follow the provisional mapping recorded in the original audit. Current evidence covers the indicated outcomes; unresolved subcases are listed separately.

| Requirement | Current evidence | Acceptance scope |
| --- | --- | --- |
| FR-01 and FR-02 | Maven auth and OTP, GAP-01-1, GAP-01-4, QA-02-API-01/02/03/04 | Role guards, synthetic OTP, profile and confirmed ownership coverage. Live Gmail separately tracked. |
| FR-03 | QA-03-API-01, GAP-03-6, RT-BULK-01, Res02HttpTests | 1–30 floor rule, rollback and apartment lifecycle. Other complete room CRUD scenarios remain open. |
| FR-04 | QA-04-API-01, GAP-04-9, QA-06-API-01 | Households, memberships, conflict protection and residence sample; full effective-date and UI matrix pending. |
| FR-05, FR-06 and FR-10 | QA-12-API-01, QA-13-API-01/02/03, QA-14-UI-03, GAP-14-22 | Independent area, vehicle and utility charges, invoice issue and cancellation/reissue. |
| FR-07 and EXT-VOL | QA-15-UI-01/02/03/04, QA-16-UI-02 and finance SQL | Cash, QR polling, local voluntary payments and duplicate ledger check. Physical QR and real bank not verified. |
| FR-08 | GAP-02-5, QA-18-API-01, RT-REQUEST-BROWSER | Notification scoped read, resident request submission and API review. |
| FR-09 | QA-08-API-01, QA-09-API-01, GAP-17-35/36 | Vehicle fee eligibility and parking fixture; see history and remaining CRUD cases. |
| FR-11 | QA-19-UI-01 and finance SQL | Dashboard totals tied to independent query and API if all three observations pass. |
| EXT-BULK and EXT-UI | All seven API routes and independent Chrome entries in regression results | Observed bulk actions and responsive samples; full browser error permutation and parity coverage pending. |
| TECH-DB and TECH-BUILD | Maven summaries, Flyway startup, migration diff | Current native MySQL QA schema; no changes to V1–V4. |

[Baseline matrix](../final-system-qa/02-requirements-traceability.md) · [Current regressions](02-regression-results.md)

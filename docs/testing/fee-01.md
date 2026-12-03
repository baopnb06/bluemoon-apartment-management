# FEE-01 verification

Updated: 2026-12-03 (UTC+07:00)

## Implemented behavior

- Admin can preview and issue AREA campaigns through `GET /api/admin/fee-campaigns/{id}/preview` and `POST /api/admin/fee-campaigns/{id}/issue`.
- Preview evaluates household `start_date` / `end_date` at the first day of `billingMonth`; no proration is applied. VACANT apartments and invalid/missing apartment area are excluded with a reason. This is the task owner's selected MVP policy.
- Preview includes household, apartment, area, unit price, rounded expected amount, stable `FEE:{campaignId}:HOUSEHOLD:{householdId}` source key, and a confirmation token. Issue requires OPEN status and a matching current preview token.
- Issuance delegates every bill to the shared `BillIssuanceService`; the surrounding Spring transaction covers the batch. Existing unique keys and shared issuance checks provide retry/concurrency protection. No invoice flow or legacy BillService path was added.
- SERVICE pricing is limited to 2,500–16,500 VND/m²/month; MANAGEMENT pricing is at least 7,000 VND/m²/month. Campaign edits continue to protect issued values and snapshots.

## Verification

| Check | Result |
|---|---|
| Frontend production build | PASS, `npm.cmd run build`; existing ESLint warnings elsewhere in the app remain. |
| Backend targeted regression suite | PASS, 18 tests, 0 failures/errors/skips. JDK 17. Command: `mvnw.cmd -B -o test "-Dtest=BillIssuanceServiceTests,FeeTypeAndCampaignServiceTests,FeeCampaignIssuanceServiceTests,FeeControllerMockMvcTests"`. |
| Browser preview and first issuance | PASS, user verified campaign `SERVICE (AREA)`, billing month `2026-12`, price `13,000 VND/m²`: preview showed 47 eligible households / `41,548,000 VND`; detail then showed 47 snapshot bills, all `UNPAID`, same total. |
| Browser retry / duplicate check | PENDING user retry of the same campaign issuance. Expected: 0 newly created, 47 existing, bill count remains 47. |
| MySQL 8.4 transaction/concurrency/rollback | PARTIALLY VERIFIED: first batch of 47 bills committed successfully through the app. Concurrent requests and rollback after a mid-batch failure were not exercised against MySQL. Unit tests use mocked repositories/transaction manager and do not prove those cases. |

Issuance preview tests cover effective-date lookup, ROUND/HALF_UP amount, stable source key, vacant unit exclusion, invalid area precision and confirmation-token conflict. Shared issuance unit coverage includes snapshots, same-payload retry, changed-payload conflict, duplicate campaign/household, invalid status/formula/area, and simulated unique-key race. Campaign validation tests cover fee definitions, state/immutable issued values, and fee-price bounds.

## Known limits

- Apartment area is read from the existing `apartments.area` contract. No Apartment/Resident writer code or migration was changed.
- Household/campaign issuance is transaction-scoped and uses the shared bill issuer. Live MySQL verification is still needed for actual InnoDB uniqueness, concurrent requests, and full batch rollback.
- Vehicle/provider/contribution campaigns retain their existing module-specific preview/issuance ownership; this UI bulk action is for AREA campaigns.

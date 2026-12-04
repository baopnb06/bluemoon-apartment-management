# FEE-01 verification

Updated: 2026-12-04 (UTC+07:00)

## Implemented behavior

- Admin can preview and issue AREA campaigns through `GET /api/admin/fee-campaigns/{id}/preview` and `POST /api/admin/fee-campaigns/{id}/issue`.
- Preview evaluates household `start_date` / `end_date` at the first day of `billingMonth`; no proration is applied. VACANT apartments and invalid/missing apartment area are excluded with a reason.
- Preview includes household, apartment, area, unit price, rounded expected amount, stable `FEE:{campaignId}:HOUSEHOLD:{householdId}` source key, and a confirmation token. Issue requires OPEN status and a matching current preview token.
- Issuance delegates every bill to the shared `BillIssuanceService`; the surrounding Spring transaction covers the batch. Existing unique keys and shared issuance checks provide retry/concurrency protection. No invoice flow or legacy BillService path was added.
- SERVICE pricing is limited to 2,500Ã¢â‚¬â€œ16,500 VND/mÃ‚Â²/month; MANAGEMENT pricing is at least 7,000 VND/mÃ‚Â²/month. Campaign edits continue to protect issued values and snapshots.

## Verification

| Check | Result |
|---|---|
| Frontend production build | PASS, `npm.cmd run build`; existing ESLint warnings elsewhere in the app remain. |
| Full backend Maven package/test suite | PASS on JDK 17 and an isolated MySQL 8.4 test database: 72 tests, 0 failures, 0 errors, 0 skipped. Command: `mvnw.cmd -B package`. |
| Simultaneous same-campaign/household issuance | PASS on MySQL 8.4: two synchronized requests returned one `CREATED` and one `EXISTING`; the database contains exactly one bill with the expected snapshots. Covered by `BillIssuanceConcurrencyTests`. |
| Browser preview and first issuance | PASS, user verified campaign `SERVICE (AREA)`, billing month `2026-12`, price `13,000 VND/mÃ‚Â²`: preview showed 47 eligible households / `41,548,000 VND`; detail then showed 47 snapshot bills, all `UNPAID`, same total. |
| Browser retry / duplicate check | Not manually repeated in the browser. Service retry behavior and database uniqueness are covered by automated tests. |
| Mid-batch rollback | PASS on MySQL 8.4: first bill was inserted through the real shared service, the second issuance was forced to fail, and the campaign had 0 bills after rollback. Covered by `FeeCampaignIssuanceRollbackTests`. |

Issuance preview tests cover effective-date lookup, ROUND/HALF_UP amount, stable source key, vacant unit exclusion, invalid area precision and confirmation-token conflict. Shared issuance unit coverage includes snapshots, same-payload retry, changed-payload conflict, duplicate campaign/household, invalid status/formula/area, and unique-key race. The MySQL concurrency integration test proves two concurrent identical requests create one bill. The rollback integration test proves a later failure rolls back an earlier bill in the same campaign transaction. Campaign validation tests cover fee definitions, state/immutable issued values, and fee-price bounds.

## Shared issuance contract for VEH-03 / UTL-01

```java
IssueBillResult issueBill(IssueBillCommand command);

record IssueBillCommand(
    Long campaignId, YearMonth billingMonth, String feeTypeCode,
    Long householdId, Long apartmentId, String apartmentNumber,
    Integer quantity, BigDecimal areaM2, BigDecimal unitPriceSnapshot,
    BigDecimal amountDue, LocalDate dueDate, String description,
    String sourceKey, Long utilityChargeId
)

record IssueBillResult(
    Long billId, Long campaignId, Long householdId,
    String apartmentNumber, BigDecimal amountDue,
    String sourceKey, IssueBillOutcome outcome
)
```

`IssueBillOutcome` is `CREATED` or `EXISTING`. `VEHICLE_COUNT` is supported using quantity, unit-price snapshot, and amount due. `PROVIDER_AMOUNT` is supported using the provider-reported amount; when `utilityChargeId` is supplied, it is validated and linked to the new bill in the same transaction. Callers should use this shared service rather than create bills through a competing issuance path.

## Known limits

- Apartment area is read from the existing `apartments.area` contract. No Apartment/Resident writer code or V1Ã¢â‚¬â€œV3 migration was changed.
- Concurrent issuance and forced mid-batch rollback were verified against MySQL 8.4.
- Vehicle/provider/contribution campaigns retain their existing module-specific preview/issuance ownership; this UI bulk action is for AREA campaigns.

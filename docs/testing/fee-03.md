# FEE-03 implementation status

Updated: 2026-12-06 (UTC+07:00)

## Implemented

- Added admin invoice APIs under `/api/admin/invoices` for invoice search/detail, filtered bill listing, eligible mandatory bills, draft creation, issue, and cancellation. `HomeSecurity` already restricts this route prefix to `ROLE_ADMIN`; the controller also declares the role requirement.
- Bill period is read from the linked fee campaign's V3 `billing_month`. Invoice search supports household, apartment, status, month, and text query. Bill search supports month, household, apartment, fee type, and bill status.
- Draft creation requires a stable idempotency key, locks the household, then locks selected bill rows in ascending ID order. It rejects voluntary contributions, paid/unvalued bills, already assigned bills, duplicate IDs, and household/apartment mismatches. `total_amount` is calculated only from `amount_due` using `BigDecimal`.
- Assignment writes `billing_invoice_id` only. Application invoice logic never reads or writes the legacy `invoice_id` field; the V3 database constraint governs rows that carry a legacy value.
- Issuing validates the child set and total. Assigned bills cannot be edited or deleted through the legacy admin Bill endpoints. Cancellation preserves the invoice and `billing_invoice_id` on children so the historical grouping remains auditable. There is no FEE-03 transition to `PAID`.
- Added an Admin invoice tab inside Bill Management with filters, household selection, mandatory-bill selection, total preview, detail, issue, and cancel actions.

## Verification status

All verification below used synthetic fixture values and a disposable MySQL 8.4.13 container on `127.0.0.1:3318`, schema `bluemoon_fee03_test`, backed by container `tmpfs`. It was separate from the application database on port 3307. The test DB applied V1, V2, and V3 migrations; demo and admin bootstrap seeds were disabled. No real resident data was used.

| Check | Result |
|---|---|
| Invoice amount equals child `amount_due` sum | **PASS**. Integration test created a two-bill invoice for 350,000 and compared invoice total with MySQL `SUM(amount_due)`. |
| Mixed households rejected | **PASS**. Service returns HTTP 400 for a bill set spanning two households. |
| Voluntary contribution rejected | **PASS**. Service returns HTTP 400 for a `VOLUNTARY` bill. |
| Bill already attached to another invoice rejected | **PASS**. Service returns HTTP 409. |
| Concurrent identical bill-set requests | **PASS**. Two barrier-synchronized threads returned the same invoice ID; one invoice and two child links were persisted. |
| Rollback after invoice insert when child assignment fails | **PASS**. Forced failure during `saveAllAndFlush` left neither the invoice row nor any assigned child bill. |
| Full Backend Maven suite | **PASS** on JDK 17. `mvnw.cmd -B test`: 93 tests, 0 failures, 0 errors, 0 skipped. |
| Frontend production build | **PASS**. `npm.cmd run build`; CRA reports existing ESLint warnings in other files. |

FEE-03 cases are implemented in `Backend/src/test/java/com/example/demo/service/InvoiceServiceIntegrationTests.java`. The database was isolated from the primary application DB and its temporary container was removed after the run.

## Notes

- Invoice idempotency keys are represented by a deterministic `INV-` invoice number derived from SHA-256 because V3 has no separate invoice idempotency column. Reusing the key with a different household, apartment, or bill set returns a conflict.
- Cancelled invoices retain their bill links. This keeps their original grouping and prevents those charges from being silently invoiced again; a future explicit reissue workflow would need to define the history behavior first.

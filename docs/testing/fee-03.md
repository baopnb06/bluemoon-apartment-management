# FEE-03 implementation status

Updated: 2026-12-05 (UTC+07:00)

## Implemented

- Added admin invoice APIs under `/api/admin/invoices` for invoice search/detail, filtered bill listing, eligible mandatory bills, draft creation, issue, and cancellation. `HomeSecurity` already restricts this route prefix to `ROLE_ADMIN`; the controller also declares the role requirement.
- Bill period is read from the linked fee campaign's V3 `billing_month`. Invoice search supports household, apartment, status, month, and text query. Bill search supports month, household, apartment, fee type, and bill status.
- Draft creation requires a stable idempotency key, locks the household, then locks selected bill rows in ascending ID order. It rejects voluntary contributions, paid/unvalued bills, already assigned bills, duplicate IDs, and household/apartment mismatches. `total_amount` is calculated only from `amount_due` using `BigDecimal`.
- Assignment writes `billing_invoice_id` only. Application invoice logic never reads or writes the legacy `invoice_id` field; the V3 database constraint governs rows that carry a legacy value.
- Issuing validates the child set and total. Assigned bills cannot be edited or deleted through the legacy admin Bill endpoints. Cancellation preserves the invoice and `billing_invoice_id` on children so the historical grouping remains auditable. There is no FEE-03 transition to `PAID`.
- Added an Admin invoice tab inside Bill Management with filters, household selection, mandatory-bill selection, total preview, detail, issue, and cancel actions.

## Verification status

Implementation has not been built or exercised in this task. Maven tests, frontend build, and database concurrency/rollback checks remain **NOT RUN**; do not treat this document as acceptance evidence. The relevant schema contract is V3, and no migration was changed.

## Notes

- Invoice idempotency keys are represented by a deterministic `INV-` invoice number derived from SHA-256 because V3 has no separate invoice idempotency column. Reusing the key with a different household, apartment, or bill set returns a conflict.
- Cancelled invoices retain their bill links. This keeps their original grouping and prevents those charges from being silently invoiced again; a future explicit reissue workflow would need to define the history behavior first.

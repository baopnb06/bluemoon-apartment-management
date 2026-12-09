# FEE-04 payment ledger

## Implemented

- Admin records cash or verified bank transfer using `POST /api/admin/payments`.
- The request must name exactly one target: an issued mandatory `Invoice`, or an independent voluntary `Bill`.
- Amount must equal the invoice total (also checked against the locked mandatory bills) or the voluntary bill amount. Partial payment is rejected.
- The ledger records the payer, method/channel, idempotency key, receipt, paid/recorded timestamps, and authenticated recording user.
- Invoice payments lock the invoice first and its bills in ascending ID order, then update invoice and bills with the ledger entry in one transaction. Voluntary direct payments lock the target bill.
- Sequential retries with the same key and payload return the original payment. Reuse with a different payload and second payment using another key are rejected.
- The legacy `mark-paid` and admin `confirm-payment` routes return HTTP 410. QR channel submissions are rejected pending real provider credentials and signature/amount/reference verification.

## Tests

`PaymentLedgerServiceTests` covers voluntary ledger creation, non-admin rejection, amount mismatch, idempotent retry, and rejection of unverified QR. Existing database tests cover schema constraints and invoice/payment uniqueness.

Backend verification: `mvn -o -Dmaven.repo.local=C:/Users/Admin/.m2/repository -Dtest=PaymentLedgerServiceTests test` passed (5 tests, 0 failures/errors).

Frontend verification: `npm.cmd run build` completed successfully on the integrated FEE-03 + FEE-04 branch. Existing lint warnings remain in unrelated views; the invoice and payment views built successfully.

## BLOCKED / remaining

- **BLOCKED: real QR integration.** No provider credentials, webhook secret, or callback contract is configured. No production QR callback is accepted.
- The admin bill screen now has Bill, Invoice, and Payment tabs; the payment tab has an admin-only ledger form and recent receipt/history table with client-side filtering. No partial payment or refund behavior is exposed.
- Unused repository bulk status mutators remain in place without controller callers; legacy payment service method now throws and both public legacy routes return HTTP 410.
- At the original FEE-04 check, dedicated MySQL rollback/concurrency verification was blocked. The later FEE-05/FEE-06 integration suite now verifies invoice-to-payment ledger consistency on MySQL 8.4.13 end to end. A dedicated payment-ledger concurrency stress test remains unverified; do not interpret the bill-issuance concurrency tests as payment concurrency coverage.

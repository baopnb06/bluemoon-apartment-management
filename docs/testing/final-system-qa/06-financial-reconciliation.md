# Financial reconciliation

Snapshot from 14 December 2026. Values in VND. SQL uses stored bills, invoices and PAID ledger records. It excludes cancelled obligations, counts voluntary receipts once as revenue and excludes them from mandatory debt.

| Fee for QA-HH-1 in 12/2026 | Expected calculation | Expected | SQL | API |
|---|---|---:|---:|---:|
| Service | 80 × 10,000 | 800,000 | 800,000 | 800,000 |
| Management | 80 × 7,000 | 560,000 | 560,000 | 560,000 |
| Motorbikes | 2 × 70,000 | 140,000 | 140,000 | 140,000 |
| Car | 1 × 1,200,000 | 1,200,000 | 1,200,000 | 1,200,000 |
| Electricity | Provider notice | 450,000 | 450,000 | 450,000 |
| Water | Provider notice | 120,000 | 120,000 | 120,000 |
| Internet | Provider notice | 200,000 | 200,000 | 200,000 |
| Issued invoice | Seven-line sum | **3,470,000** | **3,470,000** | **3,470,000** |

Chrome displayed **3.470.000 đ** and seven line items. QR simulation wrote one successful invoice payment of 3,470,000 VND. Cash wrote one successful payment of 50,000 VND on another household's invoice, with wrong-amount and second-payment requests rejected. The ad hoc batch added 50,000 VND for each selected household and its identical retry preserved the records.

| Measure | Independent SQL | API | FrontEnd-V2 |
|---|---:|---:|---|
| System mandatory receivable | 32,284,300 | 32,284,300 | 32,284,300 |
| System mandatory debt | 28,764,300 | 28,764,300 | 28,764,300 |
| Verified collections | 3,622,000 | 3,622,000 | 3,622,000 |
| Mandatory collected | 3,520,000 | Receipts of 3,470,000 and 50,000 | Paid QR invoice observed |
| Voluntary collected | 102,000 | 24,000 poverty, 26,000 islands, 52,000 charity | 25,000 contribution receipt observed in Chrome |
| QA-HH-1 receivable / debt | 3,520,000 / 50,000 | 3,520,000 / 50,000 | Original amount settled. Later 50,000 invoice visible after manual refresh. |
| QA-HH-2 receivable / debt | 1,436,950 / 1,386,950 | 1,436,950 / 1,386,950 | Aggregate UI amount not asserted |
| QA-HH-NO-GIFT mandatory debt | 0 | 0 | NOT RUN |
| Duplicate PAID invoice ledger groups | 0 | Existing QR suite confirmed repeat confirmation stayed single | Paid state propagated after polling |

The three foundational funds each had one unique contributing household. The charity fund had two successful receipts of 25,000 and 27,000 VND. The non-donor discovered all three campaigns with no balance due. There is no unexplained monetary discrepancy in these records. Cancellation, legacy PAID data, refunds, pending states and other billed months remain additional acceptance coverage. 

The final SQL and Dashboard agreed on 22 apartments, 16 occupied, 5 vacant, one marked for rent, 16 active households and 46 residents with active memberships. The bootstrap account was outside this member count. [Final dashboard](evidence/screenshots/v2-final-dashboard.png)

[SQL snapshot](evidence/database/reconciliation.tsv) · [Read-only SQL](fixtures/reconcile.sql) · [API trace](evidence/api/workflows.jsonl) · [Invoice details](evidence/screenshots/v2-invoice-detail.png) · [QR receipt](evidence/screenshots/v2-qr-phone-receipt.png) · [Voluntary receipt](evidence/screenshots/v2-voluntary-receipt.png)

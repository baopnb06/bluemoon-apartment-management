# Financial reconciliation

The seven charge snapshots were recalculated independently (80 × 10,000, 80 × 7,000, 2 × 70,000, 1 × 1,200,000, 450,000, 120,000 and 200,000 VND). The resulting invoice was 3,470,000 VND. The final dataset includes the supplementary retest transactions and therefore differs from the historical dataset.

| Measure (VND) | Independent SQL | Admin API | V2 admin Dashboard |
| --- | --- | --- | --- |
| Mandatory receivable | 32.314.300 | 32.314.300 | 32.314.300 |
| Mandatory debt | 28.794.300 | 28.794.300 | 28.794.300 |
| Verified collected | 3.622.000 | 3.622.000 | 3.622.000 |
| Voluntary collected | 102.000 | Included once in verified collected | Included in verified collected |
| Paid seven-line invoice | 3.470.000 | 3.470.000 | 3.470.000 in resident invoice detail |
| Non-donor mandatory debt | 0 | 0 when independent non-donor fixture succeeded | NOT RUN |

SQL counted **0** duplicate paid invoice groups, **0** duplicate recurring charge groups and **0** active invoice amount mismatches.

[SQL](fixtures/reconcile-final.sql) · [SQL output](evidence/database/final-totals.json) · [API](evidence/api/acceptance.jsonl) · [Browser report](02-regression-results.md)

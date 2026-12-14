# BlueMoon final system QA — executive summary

**NO-GO** for branch **feature/ui-redesign**, commit **28ce37f4fc3e7b75fda9d32fb42d8be6fa26adf9**. The audit on 14 December 2026 covered authentication, role access, master data, residence, parking, utilities, fees, invoicing, payment, voluntary contributions, bulk operations, reporting, database migration and both frontends.

| Layer | PASS | FAIL | BLOCKED | NOT RUN | N/A |
| --- | --- | --- | --- | --- | --- |
| Maven | 199 | 0 | 0 | 0 | 0 |
| Frontend automated | 88 | 0 | 0 | 0 | 0 |
| API | 47 | 1 | 1 | 13 | 0 |
| Browser | 47 | 2 | 0 | 31 | 0 |
| Database | 6 | 0 | 0 | 3 | 0 |
| Build | 5 | 0 | 0 | 0 | 0 |
| Static | 1 | 0 | 1 | 0 | 1 |
| Manual | 1 | 0 | 1 | 2 | 0 |
| Total | 394 | 3 | 3 | 49 | 1 |

**397 executed · 99.2% passed · three open defects** (S1 0, S2 1, S3 2, S4 0). The S2 blocks acceptance of invoice visibility in an already-open resident session. Manual refresh recovers the new invoice. Also observed were acceptance of an apartment on floor 31 and malformed accessible login labels.

SQL and API matched on the 3,470,000 VND seven-line invoice, 32,284,300 VND receivable, 28,764,300 VND mandatory debt and 3,622,000 VND verified collections. Targeted authorization denied cross-household access. Full registry-based dependency clearance is pending. The redesigned portal has partial parity and pending browser interaction coverage despite successful builds.

[Formal Vietnamese report](13-final-qa-report.md) · [Execution results](04-test-execution-results.md) · [Defect register](05-defect-register.md) · [Release gates](10-release-readiness.md)

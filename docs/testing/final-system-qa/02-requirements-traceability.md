# Requirements traceability — planned matrix

The earlier V2 QA matrix supplies provisional FR labels. Git contains no standalone SRS or official numbered FR table. Historical results supply expectations only.

| Source | Scope | Requirement | Planned tests |
|---|---|---|---|
| Assignment V1, provisional FR-01 | Mandatory | Login, registration, identity, profile, password recovery | QA-01, QA-20 |
| Assignment V1, FR-02 | Mandatory | Accounts, ADMIN/USER, role guards and ownership | QA-02, QA-07, QA-23 |
| Assignment V1, FR-03 | Mandatory | Apartment and room records, validation and retrieval | QA-03 |
| Assignment V1, FR-04 | Mandatory | Households, resident records, head and membership history, residence events and statistics | QA-04–06, QA-19 |
| Assignment V1/V2, FR-05 | Mandatory/V2 | Fee catalog, lifecycle, area and vehicle rates | QA-10–12 |
| Assignment V1, V4 design, FR-06 | Mandatory/extension | Charges, active debt, invoice issue and cancellation history | QA-12, QA-14, QA-19 |
| Assignment V1, V4 design, FR-07 | Mandatory/extension | Collection, invoice settlement, payment history, VietQR | QA-15 |
| Assignment V1, FR-08 | Mandatory | Notifications, requests, admin review | QA-18, QA-20 |
| Assignment V2, FR-09 | V2 | Vehicle records, parking rates and eligibility | QA-08, QA-09, QA-12 |
| Assignment V2, FR-10 | V2 | Electricity, water and Internet provider charges | QA-13 |
| Assignment V1/V2, FR-11 | Mandatory/V2 | Dashboard and financial statistics | QA-19 |
| Business workflows | Extension | Voluntary campaign discovery and ledger, debt exclusion | QA-16 |
| Bulk report | Extension | Seven atomic bulk operations | QA-17 |
| QR demo report | Extension | Isolated authenticated QR payment simulation | QA-15, QA-16 |
| Redesign report / recent billing commit | Extension | Browser workflow, mobile, original UI parity and issuance refresh | QA-14, QA-20, QA-21, QA-25 |
| Database contract and migrations | Technical | Migration, data constraints, compatibility | QA-22 |
| Repository scripts | Technical | Build, test, preview, latency | QA-24 |
| Future V3 RBAC | Future | Expanded roles/permissions | NOT APPLICABLE |

## Final evidence by requirement

Each row counts targeted suite-independent observations. PASS in one case does not imply complete acceptance for that requirement.

| Module | Requirement | PASS | FAIL | BLOCKED | NOT RUN | N/A | Test IDs |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Authentication | FR-01 | 4 | 0 | 1 | 3 | 0 | QA-01-API-01, QA-01-API-02, QA-01-API-03, QA-01-API-04, GAP-01-1, GAP-01-2, GAP-01-3, GAP-01-4 |
| Authorization | FR-02 | 5 | 0 | 0 | 1 | 0 | QA-02-API-01, QA-02-API-02, QA-02-API-03, QA-02-API-04, QA-02-UI-01, GAP-02-5 |
| Bulk operations | EXT-BULK | 15 | 0 | 0 | 8 | 0 | QA-17-API-01, QA-17-API-02, QA-17-API-03, QA-17-API-06, QA-17-API-07, QA-17-API-04, QA-17-API-05, QA-17-API-11, QA-17-API-12, QA-17-API-13, QA-17-API-14, QA-17-API-15, QA-17-API-16, QA-17-API-17, QA-17-UI-01, GAP-17-30, GAP-17-31, GAP-17-32, GAP-17-33, GAP-17-34, GAP-17-35, GAP-17-36, GAP-17-37 |
| Apartments and rooms | FR-03 | 1 | 1 | 0 | 2 | 0 | QA-03-API-01, QA-03-API-02, GAP-03-6, GAP-03-7 |
| Households | FR-04 | 1 | 0 | 0 | 2 | 0 | QA-04-API-01, GAP-04-8, GAP-04-9 |
| Accounts | FR-02 | 1 | 0 | 0 | 1 | 0 | QA-07-API-01, GAP-07-13 |
| Parking | FR-09 | 1 | 0 | 1 | 2 | 0 | QA-09-API-01, QA-09-API-02, GAP-09-15, GAP-09-16 |
| Fee types | FR-05 | 1 | 0 | 0 | 1 | 0 | QA-10-API-01, GAP-10-17 |
| Campaigns | FR-05 | 2 | 0 | 0 | 2 | 0 | QA-11-API-01, QA-11-API-02, GAP-11-18, GAP-11-19 |
| Vehicles | FR-09 | 1 | 0 | 0 | 1 | 0 | QA-08-API-01, GAP-08-14 |
| Utilities | FR-10 | 3 | 0 | 0 | 1 | 0 | QA-13-API-01, QA-13-API-02, QA-13-API-03, GAP-13-21 |
| Charges | FR-06 | 1 | 0 | 0 | 1 | 0 | QA-12-API-01, GAP-12-20 |
| Invoices | FR-06 | 4 | 1 | 0 | 2 | 0 | QA-14-API-01, QA-14-UI-01, QA-14-UI-02, QA-14-UI-03, QA-14-UI-04, GAP-14-22, GAP-14-23 |
| Payments | FR-07 | 4 | 0 | 0 | 5 | 0 | QA-15-API-01, QA-15-UI-01, QA-15-UI-02, QA-15-UI-03, QA-15-UI-04, GAP-15-24, GAP-15-25, GAP-15-26, GAP-15-27 |
| Voluntary contributions | EXT-VOL | 9 | 0 | 0 | 2 | 0 | QA-16-API-01, QA-16-API-02, QA-16-API-03, QA-16-API-04, QA-16-API-05, QA-16-API-06, QA-16-UI-01, QA-16-UI-02, QA-16-DB-01, GAP-16-28, GAP-16-29 |
| Notifications and requests | FR-08 | 1 | 0 | 0 | 2 | 0 | QA-18-API-01, GAP-18-38, GAP-18-39 |
| Dashboard and reporting | FR-11 | 4 | 0 | 0 | 2 | 0 | QA-19-API-01, QA-19-API-02, QA-19-UI-01, QA-19-DB-01, GAP-19-40, GAP-19-41 |
| Security | FR-02/TECH-SEC | 2 | 0 | 1 | 1 | 0 | QA-23-API-01, QA-23-STAT-01, GAP-23-46, GAP-23-47 |
| Residence events | FR-04 | 1 | 0 | 0 | 1 | 0 | QA-06-API-01, GAP-06-12 |
| UI and responsive | EXT-UI | 7 | 1 | 0 | 1 | 0 | QA-21-UI-02, QA-21-UI-1920, QA-21-UI-1440, QA-21-UI-1024, QA-21-UI-390, QA-21-UI-01, QA-21-UI-03, QA-21-MAN-01, GAP-21-44 |
| Build and stability | TECH-BUILD | 6 | 0 | 0 | 1 | 0 | QA-24-UI-01, QA-24-TOOL-01, QA-24-TOOL-02, QA-24-TOOL-03, QA-24-TOOL-04, QA-24-TOOL-05, GAP-24-48 |
| Frontend parity | EXT-UI | 24 | 0 | 0 | 1 | 0 | QA-25-UI-01, QA-25-UI-02, QA-25-UI-03, QA-25-UI-04, QA-25-UI-05, QA-25-UI-06, QA-25-UI-07, QA-25-UI-08, QA-25-UI-09, QA-25-UI-10, QA-25-UI-11, QA-25-UI-12, QA-25-UI-V1-01, QA-25-UI-V1-2, QA-25-UI-V1-3, QA-25-UI-V1-4, QA-25-UI-V1-5, QA-25-UI-V1-6, QA-25-UI-V1-7, QA-25-UI-V1-8, QA-25-UI-V1-9, QA-25-UI-V1-10, QA-25-UI-V1-11, QA-25-UI-V1-12, GAP-25-49 |
| Resident portal | FR-01/02/06/07/08 | 5 | 0 | 0 | 2 | 0 | QA-20-UI-01, QA-20-UI-02, QA-20-UI-03, QA-20-UI-04, QA-20-UI-05, GAP-20-42, GAP-20-43 |
| Database integrity | TECH-DB | 4 | 0 | 0 | 1 | 0 | QA-22-DB-01, QA-22-DB-02, QA-22-DB-03, QA-22-DB-04, GAP-22-45 |
| Residents | FR-04 | 0 | 0 | 0 | 2 | 0 | GAP-05-10, GAP-05-11 |
| E2E | Cross-cutting | 0 | 0 | 0 | 1 | 0 | GAP-E2E-50 |
| FUTURE | Cross-cutting | 0 | 0 | 0 | 0 | 1 | GAP-FUTURE-51 |

[Case inventory](03-test-cases.md) · [Machine-readable results](test-results.csv)

# BlueMoon frontend redesign

BlueMoon runs on port **3001** and uses the existing Spring Boot API. The redesign is in `FrontEnd-V2/` on `feature/ui-redesign`. See the [setup, build and QR demo instructions](../README.md).

## Feature parity matrix

| Original feature | New implementation | API integration | Test status | Remaining limitations |
| --- | --- | --- | --- | --- |
| Login and role routing | Vietnamese split-screen login, password visibility, session expiry and role-specific navigation | Existing bearer token and `/api/auth/login` | Both roles signed in through Vite. Resident redirect and backend admin denial verified in Chrome. | Browser expiry and cross-tab sign-out remain QA cases. Unit tests cover expired tokens and invalid roles. |
| Registration, OTP, recovery and password change | Existing registration and resend sequence, recovery and reset forms, account settings | Existing auth, cookie-based registration OTP and user profile endpoints | Recovery showed the live missing-mail response. Browser test exercised the OTP form after a stubbed acceptance and used the backend to reject an invalid OTP. | Successful registration, password reset with a delivered code, Gmail delivery and password change were outside the verified QA flows. |
| Admin dashboard | Apartment and residence counts, mandatory fees and debt, verified collections, collections chart, due charges and pending requests | Apartment and residence statistics, fee statistics, bills and resident requests | Live data rendered in Chrome. Five dashboard shortcuts opened their corresponding forms or tabs. | Dashboard shows the data available in the existing APIs. |
| Apartments and rooms | Filtered, paged list, selection, details, edit, delete, room management and bulk changes | Existing apartment and room endpoints, supported classifiers and room fields | Chrome submitted apartment and room bulk operations, opened details and found created records with filters. | Every single-record edit and deletion variant was not exercised. |
| Households and memberships | Household list, head, member history, occupancy dates and existing membership actions | Household, membership, resident and apartment endpoints | Chrome created a household with a selected apartment and resident head, then opened its detail. | Transfers and historical membership date changes were not exercised exhaustively. |
| Residents, residence events and requests | Resident profiles, event filters and history, statistics and admin request review | Existing resident, event, statistics and request endpoints | Resident profile creation and resident request submission passed in Chrome. Admin request tab opened from the dashboard. | Residence event mutations and request review outcomes were not all exercised. |
| Accounts | List, search, filters, creation and editing, role and activation controls | Existing admin account, filter and activation endpoints | Admin list rendered in Chrome. The resident QA account was provisioned through the actual admin account API. | Bulk account activation and deactivation were not exercised in this run. |
| Fee types and campaigns | Current seeded fee types, period and obligation filters, campaign lifecycle, previews, issuance and participants | Existing fee catalog, campaigns and contribution endpoints | Route and real catalog rendered. Individual charge flow used the backend fee catalog. | Every campaign status transition and contribution participant workflow was not exercised. |
| Individual charges | Ad-hoc charge list, search, filters, cancellation and household selection | Existing bill and apartment charge endpoints | Bulk charge preview, creation and appearance in eligible invoices verified in Chrome. | Charge cancellation was not exercised in this run. |
| Invoices | Draft and bulk creation, issue and cancellation controls, branded details, full identifiers and recent payment rows | Existing invoice, eligible bill and recent payment APIs | Bulk invoice preview and issue, cash payment, backend-paid status and detail ledger verified in Chrome. | Live bulk test used one household group. The admin payment endpoint returns up to 250 recent paid transactions, so older payments may be absent from the detail panel. Cancellation was not exercised. |
| Payments and VietQR | Cash, statement reference lookup, manual reconciliation, resident history and existing VietQR rendering | Existing invoice, payment, billing and QR endpoints | Chrome submitted cash and checked backend invoice status. QR simulation verified separately. | Manual bank reconciliation and actual bank integration were not exercised. |
| Utilities | Electricity, water and Internet, monthly provider amounts, draft edit and single or batch issue | Existing utility and household endpoints | Route and real data rendered in Chrome. | The zero-amount issuance and edit workflows were not repeated in QA. |
| Vehicles | Filtered registrations, household and owner inputs, effective dates and ending registrations | Existing vehicle, household and membership endpoints | Bulk registration used the searchable household picker in Chrome and received backend success. | Single edit and deactivation were not exercised. |
| Parking | Position list and filters, period availability, rental lifecycle and fee preview or issue | Existing parking lot, rental, fee and bulk endpoints | Routes rendered and parking position bulk preview and submission passed in Chrome. | A parking grid was omitted because the source data describes codes and locations. Rental transitions and fee issuance were not exercised. |
| Notifications | Admin inbox and detail, compose for linked resident accounts, unread counts, resident notices and read actions | Existing notification and resident lookup APIs | Chrome sent a notification from admin, verified delivery to the intended resident and marked it read. | Admin inbox deletion was not exercised. |
| Financial reports | Verified collections, receivables, debt, period and household filters, CSV and print view | Existing fee statistics and filter lookups | Live totals rendered and CSV download was parsed for the QA household. | Physical printing remains a QA case. |
| Resident portal | Mobile-first home, household and profile, bills, invoices, receipts, contributions, notifications and requests | Existing resident profile, apartment, billing and requests APIs | Chrome resident login, all five routes, actual outstanding data and request submission. | Every profile mutation and voluntary contribution payment was not exercised. |
| QR simulation | Original demo token workflow, authenticated phone page, timeout handling and desktop polling | Existing invoice QR, demo view, status and confirmation endpoints | Chrome generated a QR, followed unauthenticated redirect, signed in on a separate 390 px context, confirmed and observed backend `PAID` through polling. | Elapsed-time expiry and QR scanning on a physical phone were not exercised. No real transfer was made. |

## Seven bulk operations

Chrome exercised preview and submission against the existing atomic bulk calls.

| Operation | Existing endpoint | Browser evidence |
| --- | --- | --- |
| Apartments | `POST /api/admin/bulk/apartments` | Duplicated a row, received validation for the duplicate, retained entered data, corrected it and saved two rows. |
| Rooms | `POST /api/admin/bulk/apartments/{id}/rooms` | Opened the apartment detail, previewed a room and saw it after submission. |
| Residents | `POST /api/admin/bulk/residents` | Created a resident profile and used that resident as the head of a household in a later test. |
| Individual charges | `POST /api/admin/bulk/apartment-charges` | Selected the QA household and validated the total in the backend response. |
| Invoices | `POST /api/admin/bulk/invoices` | Selected the eligible charge, previewed its household grouping and total, and issued an invoice. |
| Vehicles | `POST /api/admin/bulk/vehicles` | Selected a household via the searchable picker and submitted a registration. |
| Parking positions | `POST /api/admin/bulk/parking-lots` | Previewed and saved a parking position. |

The UI preserves the server's 100-row limit, backend row errors, idempotency keys where supported, and server-calculated financial totals. The supplied client tests cover preview invalidation after editing and preservation of inputs after a row error.

## Verification

- Dependencies installed with the existing frozen lockfile. `pnpm exec tsc -b`, `pnpm lint` and `pnpm build` were run. The production output is in `FrontEnd-V2/dist/`.
- Browser-based Vitest passed 80 tests across 12 files, including BlueMoon session and precision contracts and the bulk dialog. The successful rerun used `pnpm test --maxWorkers=2` after a concurrent browser startup timed out.
- Chrome smoke tests loaded every admin route, exercised quick navigation and dark mode, and checked dashboard layout at **1920, 1440, 1024 and 390 px**. The resident portal and QR confirmation were inspected at **390 px**.
- Chrome checked ten admin module layouts and the bulk dialog at **390 px**. Controlled responses exercised loading skeletons, empty charts, zero totals and retry after an error.
- Chrome opened the production preview, signed in, reloaded a collapsed sidebar and verified the invoice print layout with browser print emulation.
- Testing used a dedicated local MySQL instance and Spring Boot backend with migrations V1–V4. The QR fixtures initially contained seeded bank-payment rows, which triggered the expected safety check. The simulation passed after converting those six seeded QA fixtures to cash in the isolated database.
- Existing BlueMoon business modules were ported through a shared shadcn UI layer. Migrated business modules remain JavaScript and JSX in places alongside the typed route, session, dashboard and API integration. Table filters, pagination and column controls vary by module.

## Screenshots

| Area | Screenshots |
| --- | --- |
| Authentication | [Desktop login](screenshots/login-desktop.png) |
| Admin shell | [Dashboard](screenshots/admin-dashboard.png), [dark mode](screenshots/admin-dashboard-dark.png), [mobile navigation](screenshots/admin-mobile-menu.png) |
| Operations and finance | [Apartments](screenshots/admin-apartment.png), [bulk apartments](screenshots/admin-bulk-apartments.png), [mobile bulk dialog](screenshots/admin-bulk-mobile.png), [invoice detail](screenshots/admin-invoice-detail.png), [financial report](screenshots/admin-fee-statistics.png) |
| Resident portal | [Home](screenshots/resident-mobile.png), [payments](screenshots/resident-payment-mobile.png), [requests](screenshots/resident-requests-mobile.png), [QR confirmation](screenshots/qr-confirmation-mobile.png) |

## Attribution

[Shadcn Admin MIT license](../LICENSE) · [Original Horizon UI license](Horizon-UI-LICENSE) · [Be Vietnam Pro OFL](../public/fonts/OFL.txt)

# Original versus redesigned frontend

Classification applies to the behavior described. Routes come from FrontEnd/src/routes.js and FrontEnd-V2/src/bluemoon/router.tsx. Browser checks and API traces establish only the actions observed. CRUD, filter and mutation coverage still open is shown per feature.

| Original route or feature | Redesigned route | API and comparison | Classification |
|---|---|---|---|
| Admin and resident sign-in | /auth/sign-in | Both production builds authenticated admin and resident with the same fixture identities. Other auth lifecycle flows are tracked separately. | FULL PARITY for valid sign-in |
| Register, OTP verification, forgotten password | /auth/sign-up, verify and recovery routes | Existing auth endpoints and automated mock flows. Full old/new browser mutations and SMTP delivery open. | PARTIAL PARITY |
| Admin dashboard | /admin/data-tables | V2 live apartment, resident and finance summaries. Navigation and layout changed. | INTENTIONAL UX CHANGE |
| Admin profile | /admin/profile | Profile view rendered. Form editing and password mutation comparison open. | PARTIAL PARITY |
| Căn hộ and rooms | /admin/apartment | Shared list and detail APIs. V2 real bulk preview, invalid-row retention and commit. Complete original edit and filter equivalence open. | PARTIAL PARITY |
| Households | /admin/households | Shared list and membership APIs. Live QA households populated. UI update and end period behavior open. | PARTIAL PARITY |
| Resident profiles, events, statistics | /admin/residents | Shared resident, residence event and statistics endpoints. API event creation tested. All tab actions across clients open. | PARTIAL PARITY |
| Account administration | /admin/resident | Shared user admin APIs. Creation verified through API. Edit, activation and password actions in each client remain open. | PARTIAL PARITY |
| Bills, invoices and settlement | /admin/bill | Shared invoice and payment services. Bulk grouping, issue and cash verified through API. Full UI action comparison open. | PARTIAL PARITY |
| Campaigns and fee types | /admin/fee-campaigns | Shared catalog, campaigns and contribution statistics APIs. Area and voluntary workflows tested; complete UI lifecycle comparison open. | PARTIAL PARITY |
| Vehicles | /admin/vehicles | Shared vehicle registration APIs. Vehicle records fed fee generation. Edit and search parity open. | PARTIAL PARITY |
| Parking | /admin/parking | Shared lot, rental and parking fee APIs. Activation tested. Historical changes and concurrency UI open. | PARTIAL PARITY |
| Utilities | /admin/utilities | Shared provider notice and issuance APIs. All three issued. Browser filter and update parity open. | PARTIAL PARITY |
| Financial reporting | /admin/fee-statistics | Shared statistics API. V2 Dashboard reconciled. Print, CSV and filter parity open. | PARTIAL PARITY |
| Admin notifications | /admin/notifications | V2 entry point rendered. Recipient selection and compose or delete parity open. | PARTIAL PARITY |
| Resident home and personal profile | /user/profile and /user/profile-user | V2 route guard and real data. Profile mutation and password browser comparison open. | PARTIAL PARITY |
| Resident invoices, payment and history | /user/payment | Both frontends received the paid QA invoice. V2 details, copy, mobile and paid status observed. An already-open V2 screen failed to show a newly issued invoice until refresh. | PARTIAL PARITY with release finding |
| Resident notifications and requests | /user/billing and /user/requests | V2 notifications view and mobile requests navigation. Request creation and ownership tested through API. Read and update parity open. | PARTIAL PARITY |
| QR and voluntary checkout | /demo-payment/$token and contribution dialog | V2 mandatory and voluntary QR simulation completed. Full original browser confirmation still open. | PARTIAL PARITY |
| Seven bulk operations | Same seven admin bulk APIs | Positive and negative API paths observed. Apartment bulk verified in V2 Chrome; other dialogs and original UX parity open. | PARTIAL PARITY |

The parity gate remains open. The prior redesign report was used as a route inventory, with current outcomes taken from this run. [Comparison observations](evidence/frontend/browser-comparison.jsonl) · [Redesign report](../../../FrontEnd-V2/docs/redesign-report.md)

Chrome observed successful original-frontend GET requests for apartments, households, residents, accounts, bills, vehicles, parking lots, utilities, campaigns and financial statistics. The original resident portal received the final paid invoice for its own household. The loopback comparison blocked nonlocal frontend resource requests after initial navigation waits timed out. 

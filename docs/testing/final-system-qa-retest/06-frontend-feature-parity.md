# Frontend feature parity after remediation

| Capability | Original frontend | FrontEnd-V2 acceptance |
|---|---|---|
| Login and basic management routes | Production preview exercised through the local original-frontend harness. | Valid login, resident/administrator routes, logout and role guard exercised. |
| Apartment floor validation | Same 1–30 whole-number rule, form error and preflight row association added to the original forms. | Chrome verified create at 30, reject 31 and 29.5, edit to 1, search/reset and deletion. All clients call the same validated backend. |
| Resident invoice and payment | Original resident invoice data is checked through the production preview. | Resident can open the seven-line invoice, retain paid visibility, copy the full identifier and use QR checkout. Automatic cross-session updates are a V2 acceptance criterion. |
| Password visibility | Original screens retain their existing behavior. | Shared Vietnamese labels and keyboard behavior used by the V2 login, registration, recovery, profile and admin credential forms. |
| Bulk workflows | Both clients use the existing seven server endpoints. Browser behavior in the original UI was sampled. | See the individual acceptance results for room, resident, vehicle, parking, charges, invoices and apartments. Main flows use real server preview, commit and row counts. |
| Households, vehicles, parking, utilities, reports and residence | API and route comparisons provide partial coverage. | Core APIs and fixture flows were run. Full action-by-action CRUD, filters and edge states across both clients remain open. |

The parity classification remains **partial at system level**. V2 focus was on the affected and financially critical flows. Browser proof and API proof are recorded separately. [Regression results](02-regression-results.md) · [Remaining results](03-remaining-test-results.md)

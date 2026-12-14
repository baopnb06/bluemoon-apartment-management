# Open application defects

| ID | Severity | Priority | Module | Title |
| --- | --- | --- | --- | --- |
| BUG-INV-002 | S2 | P1 | Invoices | New issue stays stale in already-open resident billing |
| BUG-APT-001 | S3 | P2 | Apartments and rooms | Apartment can be created above the documented 30th floor |
| BUG-UI-002 | S3 | P2 | UI and responsive | Password visibility control has malformed Vietnamese accessible names |

## BUG-INV-002 — New issue stays stale in already-open resident billing

- **Status** — OPEN
- **Severity** — S2
- **Priority** — P1
- **Requirement** — FR-06 / QA-14
- **Role** — USER and issuing ADMIN
- **Module** — Invoices
- **Environment** — V2 production preview 3301, isolated QA business API 19090; resident and admin sessions
- **Reproduction** — Open QA-HH-1 billing as its resident. Create and issue a second invoice through an independent admin session. Observe the resident list for seven seconds. Click Làm mới.
- **Expected** — An already-open resident screen reflects the new issue and balance once issuance has succeeded.
- **Actual** — Issue returned HTTP 200. The 50,000 VND invoice was absent during the observation window and displayed after explicit refresh.
- **Cause** — Likely refresh lifecycle gap. The overview query refetches on mount and on explicit refresh, with no observed update signal from a separate admin session.
- **Source** — FrontEnd-V2/src/bluemoon/views/user/billing/index.jsx
- **Impact** — A resident already viewing billing can miss a newly issued obligation and its payment action.
- **Remediation** — Add a bounded cross-session refresh mechanism and assert the list, detail and balance update together.
- **Reproducibility** — 1/1 completed independent issuance attempt
- **Evidence** — [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-billing-after-issue-before-refresh.png](evidence/screenshots/v2-billing-after-issue-before-refresh.png) · [v2-billing-after-manual-refresh.png](evidence/screenshots/v2-billing-after-manual-refresh.png)

## BUG-APT-001 — Apartment can be created above the documented 30th floor

- **Status** — OPEN
- **Severity** — S3
- **Priority** — P2
- **Requirement** — FR-03 / original building scope / QA-03
- **Role** — ADMIN
- **Module** — Apartments and rooms
- **Environment** — QA business API 19090; native MySQL 8.4.13
- **Reproduction** — As QA admin POST a valid apartment with floor 31 and otherwise valid fields. Read the response. Delete the QA-only record.
- **Expected** — HTTP 400 for floor 31 in the 30-floor BlueMoon building.
- **Actual** — HTTP 201 with the new stored floor value 31. The QA-only record was removed with HTTP 204.
- **Cause** — ApartmentRequest specifies a lower bound without a maximum. The service persists the submitted floor.
- **Source** — Backend/src/main/java/com/example/demo/dto/Res02Dtos.java; Backend/src/main/java/com/example/demo/service/AdminApartmentRoomService.java
- **Impact** — Management can introduce a physically invalid apartment that may later enter occupancy and billing.
- **Remediation** — Confirm the project floor rule and enforce it consistently in DTOs, shared service and UI.
- **Reproducibility** — 1/1 targeted boundary attempt
- **Evidence** — [workflows.jsonl](evidence/api/workflows.jsonl)

## BUG-UI-002 — Password visibility control has malformed Vietnamese accessible names

- **Status** — OPEN
- **Severity** — S3
- **Priority** — P2
- **Requirement** — FR-01 / EXT-UI / QA-21
- **Role** — Anonymous, ADMIN and USER
- **Module** — UI and responsive
- **Environment** — V2 production preview, Chrome 158 at 1440×900
- **Reproduction** — Open sign-in. Inspect the password visibility button accessible text. Activate the toggle and inspect the second state.
- **Expected** — Hiện mật khẩu and Ẩn mật khẩu.
- **Actual** — The button exposes Hi?n m?t kh?u and ?n m?t kh?u.
- **Cause** — The visibilityLabels prop contains literal question marks in Login.
- **Source** — FrontEnd-V2/src/bluemoon/login.tsx; FrontEnd-V2/src/components/password-input.tsx
- **Impact** — Screen reader users may hear unintelligible control labels.
- **Remediation** — Restore correctly accented labels and assert accessible names in both states.
- **Reproducibility** — Both toggle states reproduced in one Chrome run
- **Evidence** — [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-login-password-toggle.png](evidence/screenshots/v2-login-password-toggle.png)

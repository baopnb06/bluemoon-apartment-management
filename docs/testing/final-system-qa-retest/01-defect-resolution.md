# Defect resolution

## BUG-INV-002 — Issued invoice visible in existing V2 session

S2 · **VERIFIED FIXED**

- **Before** — The invoice remained absent until a manual refresh.
- **Remediation** — Added a 4-second visible-session refresh to the existing overview query. A fetch already in progress defers the next interval. Existing overview data and component state remain available. Overview updates include counts and notices. Draft filtering and household API checks remain in force.
- **After** — Invoice appeared automatically; explicit refresh displayed INV-160dfc28d6dcfd9283bdc3d3204f39efd79af9b3450271c3
- **Replay evidence** — [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-billing-after-issue-before-refresh.png](evidence/screenshots/v2-billing-after-issue-before-refresh.png) · [v2-billing-after-manual-refresh.png](evidence/screenshots/v2-billing-after-manual-refresh.png)
- **Related checks** — RT-INV-LIFECYCLE PASS, GAP-17-34 PASS, QA-15-UI-03 PASS, QA-02-API-03 PASS

## BUG-APT-001 — Valid floor bounds in apartment create, edit and bulk

S3 · **VERIFIED FIXED**

- **Before** — The API created floor 31.
- **Remediation** — Validated whole numbers 1–30 before integer conversion. Both frontend forms use the same range for a single entry and preflight field-level bulk errors. The mixed batch is rejected before persistence.
- **After** — Expected assertions satisfied
- **Replay evidence** — [workflows.jsonl](evidence/api/workflows.jsonl)
- **Related checks** — GAP-03-6 PASS, RT-BULK-01 PASS

## BUG-UI-002 — Vietnamese password visibility names

S3 · **VERIFIED FIXED**

- **Before** — Both accessible names displayed question marks.
- **Remediation** — Localized the shared visibility button and added its translated accessible name, tooltip and input association. V2 registration, recovery and profile forms use the same control.
- **After** — {"show":"Hiện mật khẩu","hide":"Ẩn mật khẩu"}
- **Replay evidence** — [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl) · [v2-login-password-toggle.png](evidence/screenshots/v2-login-password-toggle.png)
- **Related checks** — RT-PWD-SHARED PASS, GAP-01-4 PASS

[Original defect evidence](../final-system-qa/05-defect-register.md)

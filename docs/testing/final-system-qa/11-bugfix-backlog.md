# Backlog for a separate remediation phase

| Order | ID | Priority | Suggested scope and acceptance check |
|---:|---|---|---|
| 1 | BUG-INV-002 | P1 | Define resident billing refresh after a different session issues an invoice. Refresh the related list, selected detail and issued balance together. Verify with a resident page held open, a distinct administrator session, two households, and a draft → issued transition. |
| 2 | BUG-APT-001 | P2 | Apply the documented floor bound consistently to create, edit and bulk validation. Preserve handling for existing values and check 1, 30 and 31 at API and UI boundaries. |
| 3 | BUG-UI-002 | P2 | Restore Vietnamese accessible names on the password visibility control and exercise both states with keyboard and accessibility locators. |

Run ownership and settlement regressions before retesting invoice freshness. Resolve dependency-scan reachability, assess the vendor advisories and complete the remaining browser, parity and finance cases before reconsidering delivery. [Security triage](07-security-audit.md) · [Case inventory](03-test-cases.md)

# Release readiness

**NO-GO for final delivery.** See the [current summary](00-executive-summary.md) for the measured status of each fix. Outstanding acceptance includes uninterrupted business UAT, pending interaction-level parity and dependency review. Completing a subset of a planned case did not close its remaining subchecks.

| Gate | Evidence and disposition |
|---|---|
| Three audit defects | Implementation and exact replay outcomes are listed in [defect resolution](01-defect-resolution.md). |
| Builds and migrations | Final Maven and frontend commands and fresh Flyway startup are listed in [regression results](02-regression-results.md). Git records a zero diff for V1–V4 from the audited commit. |
| Finance and ownership | Actual amounts, duplicate checks and household scope are listed in [financial reconciliation](05-financial-reconciliation.md) and [regression results](02-regression-results.md). |
| Bulk and parity | Required API cases and observed browser transactions are in [remaining results](03-remaining-test-results.md). Full cross-client interaction parity is pending. |
| External and security clearance | Both frontend advisory queries and the backend OSV batch query returned results. Full runtime reachability and treatment of high-risk advisories remain open. |

## Outstanding external checks

- **Live Gmail OTP** — Use an authorized test mailbox and inject credentials through the approved secret store into the isolated environment. Trigger signup and recovery for a synthetic identity, confirm receipt and expiry, and retain redacted delivery evidence. No authorized mailbox or SMTP app password was supplied. Automated OTP and simulated dispatch are accounted for in Maven.
- **Physical QR over LAN** — Use a dedicated test network and phone with an approved loopback-to-LAN QA configuration. Scan a synthetic invoice and voluntary checkout, authenticate and confirm that desktop status and the isolated ledger update exactly once. The local Chrome mobile viewport verified the simulation. No physical device or LAN exposure was used.
- **Bank reconciliation** — Use provider sandbox records or a previously captured, authorized and anonymized transaction trace. Verify reference matching, mismatched amounts and repeat processing against an isolated ledger. A real transfer was not initiated.
- **Load and soak** — Use an authorized staging environment with representative synthetic volume and agreed duration and latency thresholds. Record error rates, resource usage and post-run ledger integrity. The workstation QA run provides functional results only.
- **Dependency follow-up** — Review the high and critical matches against the intended staging configuration and approve a targeted upgrade or mitigation plan. The runtime configuration needed for complete reachability review was unavailable. [Current audit and triage](evidence/security/dependency-review.md)

## Targeted vendor checks

- Spring Security Crypto 6.4.3 remains packaged. BCrypt is on the actual login path. The resident creation policy limits new passwords to 8–16 characters. The scope of legacy and externally provisioned credentials requires review. Use a supported patch line that covers both linked advisories. [CVE-2025-22228](https://spring.io/security/cve-2025-22228/) · [CVE-2025-22234](https://spring.io/security/cve-2025-22234/)
- Vite 8.1.6 remains in the frontend toolchain. The vendor's critical advisory applies when the Vite development server is exposed to the network. Retest used a loopback production preview. Validate deployment topology and review a targeted upgrade. [Vite advisory](https://github.com/vitejs/vite/security/advisories/GHSA-p4f5-76q4-ffq7)
- Embedded Tomcat remains 10.1.36. The earlier HTTP/2 exposure review still applies. Confirm staging connector configuration and plan a supported patched Boot line. [Apache advisories](https://tomcat.apache.org/security-10.html)

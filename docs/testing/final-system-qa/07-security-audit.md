# Defensive security audit

## Observed behavior

- Anonymous management calls were denied. Resident management requests and the seven bulk endpoints rejected the QA resident. Separate households could not access each other's tested invoice, charge, payment, request, or QR ticket. Resident profiles matched their own identities. [API trace](evidence/api/workflows.jsonl) · [Browser trace](evidence/frontend/browser-workflows.jsonl)
- Administrator and resident login succeeded. Wrong credentials produced 401 and empty credentials 400. Browser logout returned direct billing navigation to login. Existing automated tests covered disabled accounts, credential changes, registration, OTP validation and mock delivery. Live Gmail remains blocked. [Maven cases](evidence/backend/maven-cases.json)
- QR simulation used an authenticated principal and isolated database. Automated verification covered the database guard, expiry and idempotent payment. Chrome checked unauthorized ownership and actual simulated confirmation. QR screenshots mask any machine-readable active token. [Targeted Maven run](evidence/backend/maven-qr-summary.log)
- CORS accepted the configured demo origin and denied an unrelated one. Default-mode legacy origins recorded in HomeSecurity require deployment review. BCrypt is used. The filename audit covered tracked configuration names, with Git history and credential rotation beyond this evidence. [Tracked configuration names](evidence/security/tracked-config-filenames.txt)
- Dedicated SQL injection, stored/reflected XSS, mass assignment and wider error leakage exercises remain unexecuted.

## Targeted dependency review

The npm and pnpm registry audits could not obtain advisory responses. The following checks match package versions from the actual build. Vendor severity and the preconditions below give the scope of each exposure. Full dependency clearance is blocked.

| Installed dependency | Vendor finding | Runtime relevance and remediation direction |
|---|---|---|
| Spring Security Crypto 6.4.3 | CVE-2025-22228, High | BCrypt runs at login. Normal resident password creation enforces 8–16 characters. Legacy and deployment-specific credentials were not assessed. The first patch is 6.4.4 and the related advisory fixes 6.4.4 behavior in 6.4.5. Select a supported patched Spring Boot line. [Primary advisory](https://spring.io/security/cve-2025-22228/) · [Related advisory](https://spring.io/security/cve-2025-22234/) |
| Embedded Tomcat 10.1.36 | CVE-2025-31650, Important | The embedded server is used. The advisory concerns HTTP/2 processing. The repository configuration reviewed had no explicit HTTP/2 setting. Verify deployment connectors and use a supported Tomcat version including the 10.1.40 fix. [Apache advisories](https://tomcat.apache.org/security-10.html) |
| Vite 8.1.6 | GHSA-p4f5-76q4-ffq7, Critical | Applies to an explicitly network-exposed Vite development server. The production build consists of static files, and the QA preview used loopback. First fix for the tested line is 8.1.7. [Maintainer advisory](https://github.com/vitejs/vite/security/advisories/GHSA-p4f5-76q4-ffq7) |

The defect counts cover reproducible application defects. Dependency exposures are tracked for release triage based on package and configuration evidence. [Java inventory](evidence/security/packaged-java-dependencies.txt) · [npm error](evidence/security/v1-npm-audit.stderr) · [pnpm error](evidence/security/v2-pnpm-audit.json)

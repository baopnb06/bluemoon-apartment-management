# Dependency scan and reachability triage

| Artifact | Current scan result | Unit |
|---|---|---|
| Original frontend | 66 findings, including 1 critical, 16 high, 45 moderate and 4 low | npm audit package entries |
| Redesigned frontend | 35 findings, including 3 critical, 19 high, 12 moderate and 1 low | pnpm audit advisory entries |
| Backend packaged runtime | 199 of 200 nested JARs mapped to Maven coordinates. OSV returned 141 distinct advisory IDs across 33 matched coordinates. | OSV version matches |

Initial sandbox registry requests failed. The later authorized registry requests and OSV batch query succeeded. The results use different counting units and should be read independently. Version matches establish affected package presence. End-to-end reachability still needs the real deployment configuration. The offline dependency-tree plugin could not resolve its dependencies. The backend inventory used the executable JAR and local Maven coordinates. The unmapped JAR was Spring Boot's jarmode tooling.

- **Original frontend tooling** — The critical websocket-driver finding was seen through the CRA development server toolchain. Deploy the generated static bundle using a production web server and review the supported replacement or targeted patched toolchain. The original preview used a local static-file QA server. [npm output](v1-audit-full.json)
- **V2 test and development tooling** — The three critical pnpm entries were for @vitest/browser 4.1.4 on dev paths. The newest of the reported fix thresholds is 4.1.10. Vite 8.1.6 also matches a separate vendor advisory conditional on an exposed development server. Both QA preview and browser test infrastructure bound to loopback. [pnpm output](v2-audit-full.json) · [Vite advisory](https://github.com/vitejs/vite/security/advisories/GHSA-p4f5-76q4-ffq7)
- **V2 bundled code** — Zod 4.3.6 is used for client-side validation, including login string fields. The reviewed V2 sources did not declare a Zod array schema. The high advisory concerns resource consumption in collection validation, with 4.6.6 listed as patched. Review upgraded compatibility in a dedicated dependency change. [Zod advisory](https://github.com/advisories/GHSA-mrhx-c7xc-m3w5)
- **Backend login** — Spring Security Crypto 6.4.3 matches the BCrypt advisory. Login uses BCrypt. New resident passwords pass an 8–16 character policy. Legacy and externally provisioned credential lengths remain unverified. Select a supported Boot patch line that addresses both related advisories. [CVE-2025-22228](https://spring.io/security/cve-2025-22228/) · [CVE-2025-22234](https://spring.io/security/cve-2025-22234/)
- **Backend HTTP stack** — Embedded Tomcat 10.1.36 and Spring MVC 6.2.3 have multiple matches. The tested deployment has JWT-based sign-in. The repository does not configure X.509 client login. Check the real HTTP/2 connector configuration, and review server-rendered templates and the supported framework patch line. [Tomcat advisories](https://tomcat.apache.org/security-10.html) · [Spring MVC advisory](https://github.com/advisories/GHSA-3chg-m5w7-qfv5) · [X.509 advisory](https://github.com/advisories/GHSA-293q-567p-wmwq)

The dependency review remains an open release gate. No application exploit or release-blocking business defect was demonstrated by these scans. [Backend version matches](backend-osv-by-package.json)

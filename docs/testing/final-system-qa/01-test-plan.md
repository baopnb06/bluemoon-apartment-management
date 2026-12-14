# Final system acceptance test plan

## Baseline and method

Branch **feature/ui-redesign** at **28ce37f4fc3e7b75fda9d32fb42d8be6fa26adf9**, following tag v2.0.0. The backend artifact is 0.0.1-SNAPSHOT. The starting working tree was clean. The traceability matrix was created before running the suites. Sources included the original assignment PDF text, earlier traceability and UAT, database contract, ERD and physical inventory, bulk and QR reports, redesign report and billing changes at HEAD. The PDF was reviewed through a local text extraction. No definitive numbered FR table or standalone SRS was found in Git.

The test strategy combined static source review, existing JUnit and both frontend suites, real API and browser workflow execution, read-only MySQL verification, visual review, and targeted dependency checks. Historical evidence supplied requirements and retest targets. Only current evidence counted towards execution statistics.

## Environment on 14 December 2026, ICT

| Component | Environment |
|---|---|
| OS and time | Windows, Asia/Bangkok UTC+07:00 |
| Backend toolchain | GraalVM JDK 17.0.12, Maven 3.9.13, Spring Boot 3.4.3 |
| Frontend toolchain | Node 22.17.0, pnpm 10.34.10, Chrome 158.0.8127.108 |
| Backend runtime | Loopback 19090, qr-demo profile with VietQR disabled. Separate default and QR test suite contexts. |
| Frontend runtime | Vite production preview at 3301, CRA production preview and QA API proxy at 3300 |
| MySQL | Engine 8.4.13. Port 33946 with bluemoon_system_qa_tests and bluemoon_system_qa_upgrade, 33947 with bluemoon_qr_demo for the business scenario, 33948 with a separate bluemoon_qr_demo for JUnit QR fixtures. |
| Data lifecycle | Fresh Flyway V1–V4, Hibernate validate, generated test credentials and synthetic identities. |

Docker was unavailable. Native MySQL used three fresh workspace data directories and loopback listeners. The original frontend preview proxy normalized the Origin to the configured QA origin. SMTP pointed at an unused loopback port. The test-only mode could simulate transfers without connecting to a bank. [Toolchain](evidence/backend/toolchain.txt) · [Startup](evidence/backend/live-startup.log)

## Fixture and execution

The base API scenario created 20 apartments across floors 1, 2, 5, 6–21 and 30, 45 residents, 15 households and 45 memberships, eight resident accounts, 28 vehicles, ten parking positions and a rental. The follow-up added one non-contributing household, two apartments from the browser bulk run and lifecycle-specific test records. December was billed. October and November had draft campaigns. The QR suite used an independent database.

Set BLUEMOON_QA_CONFIG to a UTF-8 JSON file containing the generated QA account fields used by the fixture scripts and target the isolated ports. The API runner seeds an empty migrated business schema. The browser runners use its fixture state and local Chrome. The SQL script queries that schema read-only. [Fixtures](fixtures/) · [API trace](evidence/api/workflows.jsonl)

## Acceptance criteria

Required coverage includes original mandatory workflows, role and ownership enforcement, valid fee calculations, no duplicate settlement, correct invoice visibility and voluntary behavior, seven tested bulk operations, acceptable frontend parity, successful builds and migration, no unresolved S1 or blocking S2, and explicit acceptance of residual risks.

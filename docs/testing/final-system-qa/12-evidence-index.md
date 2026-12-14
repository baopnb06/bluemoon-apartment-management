# Evidence index

JSONL files preserve the case ID, assertion, observation, and where available HTTP status, response duration and sanitized payload. Screenshots are actual Chrome captures of the isolated fixtures. QR images containing a live token were masked when captured. Maven summaries omit raw Spring environment dumps.

## api

- [workflows.jsonl](evidence/api/workflows.jsonl)

## backend

- [backend-artifact.log](evidence/backend/backend-artifact.log)
- [initial-build-tooling-errors.log](evidence/backend/initial-build-tooling-errors.log)
- [live-startup.log](evidence/backend/live-startup.log)
- [maven-cases.json](evidence/backend/maven-cases.json)
- [maven-final-package-summary.log](evidence/backend/maven-final-package-summary.log)
- [maven-qr-summary.log](evidence/backend/maven-qr-summary.log)
- [maven-test-summary.log](evidence/backend/maven-test-summary.log)
- [toolchain.txt](evidence/backend/toolchain.txt)

## database

- [flyway-upgrade.log](evidence/database/flyway-upgrade.log)
- [mysql-initialize.log](evidence/database/mysql-initialize.log)
- [mysql-version.txt](evidence/database/mysql-version.txt)
- [reconciliation.tsv](evidence/database/reconciliation.tsv)

## frontend

- [browser-comparison.jsonl](evidence/frontend/browser-comparison.jsonl)
- [browser-workflows.jsonl](evidence/frontend/browser-workflows.jsonl)
- [v1-build.log](evidence/frontend/v1-build.log)
- [v1-jest.json](evidence/frontend/v1-jest.json)
- [v1-jest.log](evidence/frontend/v1-jest.log)
- [v2-build.log](evidence/frontend/v2-build.log)
- [v2-lint.log](evidence/frontend/v2-lint.log)
- [v2-preview.log](evidence/frontend/v2-preview.log)
- [v2-typecheck.log](evidence/frontend/v2-typecheck.log)
- [v2-vitest.json](evidence/frontend/v2-vitest.json)
- [v2-vitest.log](evidence/frontend/v2-vitest.log)

## performance

- [browser-traffic.jsonl](evidence/performance/browser-traffic.jsonl)
- [local-measurements.md](evidence/performance/local-measurements.md)

## screenshots

- [v1-admin-apartment.png](evidence/screenshots/v1-admin-apartment.png)
- [v1-admin-bill.png](evidence/screenshots/v1-admin-bill.png)
- [v1-admin-fee-statistics.png](evidence/screenshots/v1-admin-fee-statistics.png)
- [v1-admin-home.png](evidence/screenshots/v1-admin-home.png)
- [v1-resident-payment.png](evidence/screenshots/v1-resident-payment.png)
- [v2-admin-apartment.png](evidence/screenshots/v2-admin-apartment.png)
- [v2-admin-bill.png](evidence/screenshots/v2-admin-bill.png)
- [v2-admin-dashboard-1440.png](evidence/screenshots/v2-admin-dashboard-1440.png)
- [v2-admin-fee-statistics.png](evidence/screenshots/v2-admin-fee-statistics.png)
- [v2-admin-parking.png](evidence/screenshots/v2-admin-parking.png)
- [v2-billing-after-issue-before-refresh.png](evidence/screenshots/v2-billing-after-issue-before-refresh.png)
- [v2-billing-after-manual-refresh.png](evidence/screenshots/v2-billing-after-manual-refresh.png)
- [v2-bulk-duplicate.png](evidence/screenshots/v2-bulk-duplicate.png)
- [v2-bulk-mobile-preview.png](evidence/screenshots/v2-bulk-mobile-preview.png)
- [v2-dashboard-1024.png](evidence/screenshots/v2-dashboard-1024.png)
- [v2-dashboard-1440.png](evidence/screenshots/v2-dashboard-1440.png)
- [v2-dashboard-1920.png](evidence/screenshots/v2-dashboard-1920.png)
- [v2-dashboard-390.png](evidence/screenshots/v2-dashboard-390.png)
- [v2-final-dashboard-dark.png](evidence/screenshots/v2-final-dashboard-dark.png)
- [v2-final-dashboard.png](evidence/screenshots/v2-final-dashboard.png)
- [v2-invoice-detail.png](evidence/screenshots/v2-invoice-detail.png)
- [v2-invoice-paid.png](evidence/screenshots/v2-invoice-paid.png)
- [v2-invoices-1024.png](evidence/screenshots/v2-invoices-1024.png)
- [v2-invoices-1440.png](evidence/screenshots/v2-invoices-1440.png)
- [v2-invoices-1920.png](evidence/screenshots/v2-invoices-1920.png)
- [v2-invoices-390.png](evidence/screenshots/v2-invoices-390.png)
- [v2-login-1440.png](evidence/screenshots/v2-login-1440.png)
- [v2-login-password-toggle.png](evidence/screenshots/v2-login-password-toggle.png)
- [v2-mobile-funds.png](evidence/screenshots/v2-mobile-funds.png)
- [v2-mobile-requests.png](evidence/screenshots/v2-mobile-requests.png)
- [v2-qr-modal.png](evidence/screenshots/v2-qr-modal.png)
- [v2-qr-other-household.png](evidence/screenshots/v2-qr-other-household.png)
- [v2-qr-phone-confirmation.png](evidence/screenshots/v2-qr-phone-confirmation.png)
- [v2-qr-phone-receipt.png](evidence/screenshots/v2-qr-phone-receipt.png)
- [v2-resident-billing.png](evidence/screenshots/v2-resident-billing.png)
- [v2-resident-home.png](evidence/screenshots/v2-resident-home.png)
- [v2-resident-profile-user.png](evidence/screenshots/v2-resident-profile-user.png)
- [v2-resident-requests.png](evidence/screenshots/v2-resident-requests.png)
- [v2-voluntary-receipt.png](evidence/screenshots/v2-voluntary-receipt.png)

## security

- [migration-diff-v2-tag.txt](evidence/security/migration-diff-v2-tag.txt)
- [migration-sha256.txt](evidence/security/migration-sha256.txt)
- [packaged-java-dependencies.txt](evidence/security/packaged-java-dependencies.txt)
- [tracked-config-filenames.txt](evidence/security/tracked-config-filenames.txt)
- [v1-npm-audit.exit](evidence/security/v1-npm-audit.exit)
- [v1-npm-audit.json](evidence/security/v1-npm-audit.json)
- [v1-npm-audit.stderr](evidence/security/v1-npm-audit.stderr)
- [v2-pnpm-audit.exit](evidence/security/v2-pnpm-audit.exit)
- [v2-pnpm-audit.json](evidence/security/v2-pnpm-audit.json)
- [v2-pnpm-audit.stderr](evidence/security/v2-pnpm-audit.stderr)

## Reproduction files

- [api-audit.mjs](fixtures/api-audit.mjs)
- [browser-audit.mjs](fixtures/browser-audit.mjs)
- [compare-browser.mjs](fixtures/compare-browser.mjs)
- [original-preview.mjs](fixtures/original-preview.mjs)
- [reconcile.sql](fixtures/reconcile.sql)
- [UpgradeAudit.java](fixtures/UpgradeAudit.java)
- [remaining-cases.tsv](fixtures/remaining-cases.tsv)
- [generate-reports.mjs](fixtures/generate-reports.mjs)

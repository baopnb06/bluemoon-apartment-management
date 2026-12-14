# UI and usability audit

Chrome exercised the V2 production preview at 1920×1080, 1440×900, 1024×768 and 390×844. At each size the dashboard and tested resident billing view fit the viewport without page-level horizontal overflow. Desktop billing showed one table. Mobile billing showed one card view. At 390 px the request form was reachable from the resident home shortcut. [Desktop billing](evidence/screenshots/v2-invoices-1440.png) · [Mobile billing](evidence/screenshots/v2-invoices-390.png) · [Tablet dashboard](evidence/screenshots/v2-dashboard-1024.png)

The new UI opened a seven-row resident invoice, copied the full identifier, closed the detail dialog with Escape, and showed paid status after QR polling. The theme toggle applied dark mode. The apartment bulk modal retained invalid input after a failed preview and accepted two corrected rows from the mobile viewport through the real bulk API. [Invoice details](evidence/screenshots/v2-invoice-detail.png) · [Dark dashboard](evidence/screenshots/v2-final-dashboard-dark.png) · [Mobile bulk](evidence/screenshots/v2-bulk-mobile-preview.png)

An issued invoice remained absent for seven seconds from a resident view that was already open. Explicit refresh displayed it. The accessible labels of the login password toggle contained malformed Vietnamese characters. [Before refresh](evidence/screenshots/v2-billing-after-issue-before-refresh.png) · [After refresh](evidence/screenshots/v2-billing-after-manual-refresh.png) · [Browser assertions](evidence/frontend/browser-workflows.jsonl)

The audit did not establish contrast ratios, focus traversal across all overlays, parity of every interaction, or mobile behavior for the other six bulk dialogs. See the case inventory for explicit remaining coverage.

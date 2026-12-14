SELECT JSON_OBJECT(
  'schema', DATABASE(),
  'mysql', VERSION(),
  'mandatoryReceivable', COALESCE((SELECT SUM(amount_due) FROM bills WHERE obligation = 'MANDATORY' AND status <> 'CANCELLED'), 0),
  'mandatoryDebt', COALESCE((SELECT SUM(amount_due) FROM bills WHERE obligation = 'MANDATORY' AND status = 'UNPAID'), 0),
  'verifiedCollected', COALESCE((SELECT SUM(amount) FROM payments WHERE status = 'PAID'), 0),
  'voluntaryCollected', COALESCE((SELECT SUM(p.amount) FROM payments p JOIN bills b ON b.id = p.bill_id
    WHERE p.status = 'PAID' AND b.obligation = 'VOLUNTARY'), 0),
  'duplicateInvoicePayments', (SELECT COUNT(*) FROM (
    SELECT invoice_id FROM payments WHERE status = 'PAID' AND invoice_id IS NOT NULL GROUP BY invoice_id HAVING COUNT(*) > 1
  ) duplicate_invoices),
  'duplicateRecurringCharges', (SELECT COUNT(*) FROM (
    SELECT campaign_id, household_id FROM bills WHERE ad_hoc = 0 AND campaign_id IS NOT NULL
      GROUP BY campaign_id, household_id HAVING COUNT(*) > 1
  ) duplicate_charges),
  'activeInvoiceAmountMismatches', (SELECT COUNT(*) FROM (
    SELECT i.id FROM invoices i LEFT JOIN bills b ON b.billing_invoice_id = i.id
      WHERE i.status <> 'CANCELLED' GROUP BY i.id, i.total_amount HAVING i.total_amount <> COALESCE(SUM(b.amount_due), 0)
  ) mismatches),
  'nonDonorMandatoryDebt', COALESCE((SELECT SUM(b.amount_due) FROM bills b
    JOIN households h ON b.household_id = h.id
    WHERE h.household_code = 'QA-HH-NO-GIFT' AND b.obligation = 'MANDATORY' AND b.status = 'UNPAID'), 0),
  'nonDonorHouseholds', (SELECT COUNT(*) FROM households WHERE household_code = 'QA-HH-NO-GIFT'),
  'invalidApartmentFloors', (SELECT COUNT(*) FROM apartments WHERE floor NOT BETWEEN 1 AND 30),
  'foundationalInvoice', (SELECT MAX(i.total_amount) FROM invoices i JOIN households h ON i.household_id = h.id
    WHERE h.household_code = 'QA-HH-1' AND i.status = 'PAID')
);

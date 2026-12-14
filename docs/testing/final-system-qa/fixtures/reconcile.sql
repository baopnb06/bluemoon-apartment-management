SELECT 'QA environment' AS section, DATABASE() AS schema_name, VERSION() AS mysql_version, @@port AS port;
SELECT installed_rank, version, description, checksum, success
FROM flyway_schema_history ORDER BY installed_rank;

SELECT table_name, constraint_type, COUNT(*) AS total
FROM information_schema.table_constraints
WHERE table_schema = DATABASE()
GROUP BY table_name, constraint_type ORDER BY table_name, constraint_type;

SELECT 'apartments' AS metric, COUNT(*) AS value FROM apartments
UNION ALL SELECT 'occupied', COUNT(*) FROM apartments WHERE status = 'OCCUPIED'
UNION ALL SELECT 'vacant', COUNT(*) FROM apartments WHERE status = 'VACANT'
UNION ALL SELECT 'households', COUNT(*) FROM households
UNION ALL SELECT 'active households', COUNT(*) FROM households WHERE start_date <= CURRENT_DATE AND (end_date IS NULL OR end_date > CURRENT_DATE)
UNION ALL SELECT 'resident records', COUNT(*) FROM residents
UNION ALL SELECT 'active member residents', COUNT(DISTINCT resident_id) FROM memberships
    WHERE start_date <= CURRENT_DATE AND (end_date IS NULL OR end_date > CURRENT_DATE)
UNION ALL SELECT 'vehicles', COUNT(*) FROM vehicles
UNION ALL SELECT 'parking positions', COUNT(*) FROM parking_lots
UNION ALL SELECT 'parking rentals', COUNT(*) FROM parking_rentals
UNION ALL SELECT 'paid invoices', COUNT(*) FROM invoices WHERE status = 'PAID'
UNION ALL SELECT 'failed or pending ledger entries', COUNT(*) FROM payments WHERE status <> 'PAID'
UNION ALL SELECT 'paid ledger entries', COUNT(*) FROM payments WHERE status = 'PAID'
UNION ALL SELECT 'cancelled invoice lines', COUNT(*) FROM cancelled_invoice_lines;

SELECT code, obligation, calculation_basis FROM fee_types ORDER BY code;

SELECT h.household_code,
  COUNT(CASE WHEN m.is_head = 1 AND m.start_date <= CURRENT_DATE AND (m.end_date > CURRENT_DATE OR m.end_date IS NULL) THEN 1 END) AS active_heads
FROM households h LEFT JOIN memberships m ON h.id = m.household_id
WHERE h.start_date <= CURRENT_DATE AND (h.end_date > CURRENT_DATE OR h.end_date IS NULL)
GROUP BY h.id, h.household_code HAVING active_heads <> 1;

SELECT h.household_code, c.fee_type_code, c.billing_month, b.quantity, b.area_m2,
  b.unit_price_snapshot, b.amount_due, b.status
FROM bills b JOIN households h ON h.id = b.household_id
JOIN fee_campaigns c ON c.id = b.campaign_id
WHERE h.household_code IN ('QA-HH-1','QA-HH-2','QA-HH-3')
ORDER BY h.household_code, c.fee_type_code, b.id;

SELECT i.invoice_number, i.status, h.household_code, i.total_amount,
  COUNT(b.id) AS invoice_lines, COALESCE(SUM(b.amount_due), 0) AS active_line_total
FROM invoices i JOIN households h ON h.id = i.household_id
LEFT JOIN bills b ON b.billing_invoice_id = i.id
GROUP BY i.id, i.invoice_number, i.status, h.household_code, i.total_amount ORDER BY i.id;

SELECT COALESCE(hi.household_code, hb.household_code) AS household, p.status,
  p.payment_channel, p.ledger_version, c.fee_type_code AS direct_fee_type,
  p.amount, p.invoice_id, p.bill_id
FROM payments p LEFT JOIN invoices i ON i.id = p.invoice_id
LEFT JOIN bills b ON b.id = p.bill_id
LEFT JOIN fee_campaigns c ON c.id = b.campaign_id
LEFT JOIN households hi ON hi.id = i.household_id
LEFT JOIN households hb ON hb.id = b.household_id
ORDER BY p.id;

WITH obligations AS (
  SELECT b.household_id, SUM(CASE WHEN b.status <> 'CANCELLED' THEN b.amount_due ELSE 0 END) AS mandatory_due,
    SUM(CASE WHEN b.status = 'UNPAID' THEN b.amount_due ELSE 0 END) AS unpaid_due
  FROM bills b WHERE b.obligation = 'MANDATORY' GROUP BY b.household_id
), ledger AS (
  SELECT COALESCE(i.household_id, b.household_id) AS household_id,
    SUM(CASE WHEN p.status = 'PAID' AND (i.id IS NOT NULL OR b.obligation = 'MANDATORY') THEN p.amount ELSE 0 END) AS mandatory_collected,
    SUM(CASE WHEN p.status = 'PAID' AND b.obligation = 'VOLUNTARY' THEN p.amount ELSE 0 END) AS voluntary_collected
  FROM payments p LEFT JOIN invoices i ON p.invoice_id = i.id
  LEFT JOIN bills b ON p.bill_id = b.id
  GROUP BY COALESCE(i.household_id, b.household_id)
)
SELECT h.household_code, COALESCE(o.mandatory_due,0) AS mandatory_due,
  COALESCE(o.unpaid_due,0) AS mandatory_outstanding,
  COALESCE(l.mandatory_collected,0) AS mandatory_collected,
  COALESCE(l.voluntary_collected,0) AS voluntary_collected
FROM households h LEFT JOIN obligations o ON o.household_id = h.id
LEFT JOIN ledger l ON l.household_id = h.id ORDER BY h.id;

SELECT SUM(CASE WHEN b.status <> 'CANCELLED' THEN b.amount_due ELSE 0 END) AS mandatory_due,
       SUM(CASE WHEN b.status = 'UNPAID' THEN b.amount_due ELSE 0 END) AS mandatory_outstanding
FROM bills b WHERE b.obligation = 'MANDATORY';
SELECT SUM(p.amount) AS verified_collected,
  SUM(CASE WHEN b.obligation = 'VOLUNTARY' THEN p.amount ELSE 0 END) AS voluntary_collected
FROM payments p LEFT JOIN bills b ON b.id = p.bill_id WHERE p.status = 'PAID';

SELECT invoice_id, COUNT(*) AS paid_rows FROM payments
WHERE status = 'PAID' AND invoice_id IS NOT NULL GROUP BY invoice_id HAVING COUNT(*) > 1;

SELECT COUNT(*) AS paid_bills_without_direct_or_invoice_ledger FROM bills b
WHERE b.status = 'PAID'
  AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.status = 'PAID'
    AND (p.bill_id = b.id OR p.invoice_id = b.billing_invoice_id));

SET @audit_household = (SELECT id FROM households WHERE household_code = 'DB02-DEMO-HH');
SET @audit_apartment = (SELECT apartment_id FROM households WHERE id = @audit_household);
SET @audit_head = (SELECT id FROM residents WHERE email = 'db02-head@example.test');
SET @audit_member = (SELECT id FROM residents WHERE email = 'db02-member@example.test');

INSERT INTO residents (full_name, birth_year, role, status)
VALUES ('BlueMoon Demo Child', 2017, 'RESIDENT', 'THUONGTRU');
SET @audit_child = LAST_INSERT_ID();

INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date)
VALUES (@audit_household, @audit_child, 'CHILD', 0, 1, '2025-01-01');

INSERT INTO parking_lots (lot_code, vehicle_type, status, location) VALUES
    ('AUDIT-DEMO-M01', 'MOTORBIKE', 'AVAILABLE', 'Demo B1'),
    ('AUDIT-DEMO-C01', 'CAR', 'AVAILABLE', 'Demo B2');

INSERT INTO parking_rentals (parking_lot_id, vehicle_id, household_id, vehicle_type, starts_on, ends_on, status)
SELECT l.id, v.id, v.household_id, v.vehicle_type, dates.starts_on, dates.ends_on, dates.rental_status
FROM parking_lots l
JOIN vehicles v ON l.vehicle_type = v.vehicle_type
JOIN (
    SELECT CAST('2025-02-01' AS DATE) AS starts_on, CAST('2025-03-01' AS DATE) AS ends_on, 'ENDED' AS rental_status
    UNION ALL SELECT CAST('2025-03-01' AS DATE), NULL, 'ACTIVE'
) dates
WHERE v.household_id = @audit_household AND v.license_plate = '00DB00001'
    AND v.registered_until IS NULL AND l.lot_code = 'AUDIT-DEMO-M01';

INSERT INTO fee_types (code, name, description, obligation, calculation_basis, created_at) VALUES
    ('AUDIT_DEMO_RELIEF', 'Demo relief fund', 'Optional relief contribution', 'VOLUNTARY', 'OPEN_CONTRIBUTION', '2025-02-01 08:00:00'),
    ('AUDIT_DEMO_COMMUNITY', 'Demo community fund', 'Optional community contribution', 'VOLUNTARY', 'OPEN_CONTRIBUTION', '2025-02-01 08:00:00');

INSERT INTO fee_campaigns (fee_type_code, campaign_code, name, billing_month, starts_on, ends_on,
                           due_date, obligation, calculation_basis, unit_price, status, target_amount, created_at)
SELECT code, CONCAT('AUDIT-DEMO-', code), name,
       IF(obligation = 'MANDATORY', '2025-04-01', '2025-03-01'),
       IF(obligation = 'MANDATORY', '2025-04-01', '2025-03-01'),
       IF(obligation = 'MANDATORY', '2025-04-30', '2025-03-31'),
       IF(obligation = 'MANDATORY', '2025-04-30', NULL),
       obligation, calculation_basis,
       CASE code WHEN 'SERVICE' THEN 5000 WHEN 'MANAGEMENT' THEN 7000 END,
       'CLOSED', IF(obligation = 'VOLUNTARY', 1000000, NULL), '2025-02-01 08:00:00'
FROM fee_types WHERE code IN ('SERVICE', 'MANAGEMENT', 'AUDIT_DEMO_RELIEF', 'AUDIT_DEMO_COMMUNITY');

INSERT INTO invoices (invoice_number, household_id, apartment_id, payer_resident_id, resident_name_snapshot, total_amount,
                      description, created_at, due_date, payment_reference_code, status)
SELECT 'AUDIT-DEMO-INV-01', @audit_household, @audit_apartment, id, full_name, 960000,
       'Two mandatory April bills', '2025-04-01 10:00:00', '2025-04-30', 'AUDIT-DEMO-INV-REF-01', 'PAID'
FROM residents WHERE id = @audit_head;
SET @audit_invoice = LAST_INSERT_ID();

INSERT INTO bills (apartment_number, bill_type, amount, due_date, description, status, created_at, household_id,
                   campaign_id, obligation, calculation_basis, area_m2, unit_price_snapshot, amount_due, source_key,
                   billing_invoice_id)
SELECT 'DB02-DEMO-APT',
       CASE c.fee_type_code WHEN 'SERVICE' THEN 'SERVICE_COST' WHEN 'MANAGEMENT' THEN 'FIXED_COST' ELSE 'CONTRIBUTION' END,
       COALESCE(80 * c.unit_price, 0), c.due_date, c.name, 'PAID',
       IF(c.obligation = 'MANDATORY', '2025-04-01 10:00:00', '2025-03-01 10:00:00'), @audit_household,
       c.id, c.obligation, c.calculation_basis, IF(c.obligation = 'MANDATORY', 80.00, NULL),
       c.unit_price, 80 * c.unit_price, CONCAT('demo:audit:', c.fee_type_code),
       IF(c.obligation = 'MANDATORY', @audit_invoice, NULL)
FROM fee_campaigns c
WHERE c.campaign_code IN ('AUDIT-DEMO-SERVICE', 'AUDIT-DEMO-MANAGEMENT', 'AUDIT-DEMO-AUDIT_DEMO_RELIEF');

SET @audit_contribution = (SELECT id FROM bills WHERE source_key = 'demo:audit:AUDIT_DEMO_RELIEF');

INSERT INTO payments (bill_id, invoice_id, payer_resident_id, receipt_number, method, payment_channel, provider_code,
                      provider_transaction_id, idempotency_key, amount, paid_at, recorded_at, status, note) VALUES
    (NULL, @audit_invoice, @audit_head, 'AUDIT-DEMO-INV-RCPT', 'BANK_TRANSFER', 'QR', 'FIXTURE',
     'AUDIT-DEMO-INV-TXN', 'demo:audit:pay:invoice', 960000, '2025-04-15 08:00:00', '2025-04-15 08:00:00', 'PAID', 'Synthetic QR receipt'),
    (@audit_contribution, NULL, @audit_head, 'AUDIT-DEMO-RELIEF-01', 'BANK_TRANSFER', 'QR', 'FIXTURE',
     'AUDIT-DEMO-RELIEF-TXN-01', 'demo:audit:pay:relief:1', 35000, '2025-03-18 08:00:00', '2025-03-18 08:00:00', 'PAID', 'Head contribution'),
    (@audit_contribution, NULL, @audit_member, 'AUDIT-DEMO-RELIEF-02', 'BANK_TRANSFER', 'TRANSFER', NULL,
     NULL, 'demo:audit:pay:relief:2', 15000, '2025-03-19 08:00:00', '2025-03-19 08:00:00', 'PAID', 'Member contribution');

INSERT INTO notifications (resident_id, campaign_id, title, message, is_read, created_at, delivery_status)
SELECT @audit_head, id, 'Demo community fund', 'Optional community fund announcement', 0, '2025-03-01 10:00:00', 'PENDING'
FROM fee_campaigns WHERE campaign_code = 'AUDIT-DEMO-AUDIT_DEMO_COMMUNITY';

INSERT INTO resident_requests (request_key, resident_id, household_id, apartment_id, request_type, subject, content,
                               proposed_change, status, created_at) VALUES
    ('demo:audit:request:1', @audit_head, @audit_household, @audit_apartment, 'UPDATE_INFO', 'Review contact details',
     'Request to review demo contact information', JSON_OBJECT('phone', '0000000002'), 'PENDING', '2025-04-02 08:00:00'),
    ('demo:audit:request:2', @audit_head, @audit_household, @audit_apartment, 'COMPLAINT', 'Demo parking complaint',
     'Request to check the signage in the demo garage', NULL, 'PENDING', '2025-04-03 08:00:00');

SET @audit_household = NULL, @audit_apartment = NULL, @audit_head = NULL, @audit_member = NULL,
    @audit_child = NULL, @audit_invoice = NULL, @audit_contribution = NULL;

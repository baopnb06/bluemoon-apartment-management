SET @demo_apartment = (SELECT id FROM apartments WHERE apartment_number = 'DB02-DEMO-APT');

INSERT INTO apartment_rooms (apartment_id, room_code, kind, area_m2) VALUES
    (@demo_apartment, 'LIVING', 'Living room', 32.50),
    (@demo_apartment, 'BED-1', 'Bedroom', 20.00),
    (@demo_apartment, 'BED-2', 'Bedroom', 16.00);

INSERT INTO households (apartment_id, household_code, start_date) VALUES
    (@demo_apartment, 'DB02-DEMO-HH', '2025-01-01');
SET @demo_household = LAST_INSERT_ID();

INSERT INTO residents (full_name, email, role, status, birth_date) VALUES
    ('BlueMoon Demo Head', 'db02-head@example.test', 'RESIDENT', 'THUONGTRU', '1987-08-12'),
    ('BlueMoon Demo Member', 'db02-member@example.test', 'RESIDENT', 'THUONGTRU', '1990-04-21');
SET @demo_head = (SELECT id FROM residents WHERE email = 'db02-head@example.test');
SET @demo_member = (SELECT id FROM residents WHERE email = 'db02-member@example.test');

INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date, end_date)
VALUES
    (@demo_household, @demo_head, 'SELF', 1, 1, '2025-01-01', NULL),
    (@demo_household, @demo_member, 'SPOUSE', 0, 1, '2025-01-01', '2025-04-01');
SET @demo_head_membership = (SELECT id FROM memberships WHERE household_id = @demo_household AND resident_id = @demo_head);
SET @demo_member_membership = (SELECT id FROM memberships WHERE household_id = @demo_household AND resident_id = @demo_member);

INSERT INTO residence_events (membership_id, event_type, effective_from, effective_to, note, recorded_at) VALUES
    (@demo_head_membership, 'MOVE_IN', '2025-01-01', NULL, 'Initial demo occupancy', '2025-01-01 08:00:00'),
    (@demo_member_membership, 'MOVE_IN', '2025-01-01', NULL, 'Initial demo occupancy', '2025-01-01 08:00:00'),
    (@demo_member_membership, 'TEMPORARY_STAY', '2025-01-15', '2025-01-25', 'Demo temporary stay', '2025-01-15 08:00:00'),
    (@demo_member_membership, 'TEMPORARY_ABSENCE', '2025-02-10', '2025-02-14', 'Demo temporary absence', '2025-02-10 08:00:00'),
    (@demo_member_membership, 'MOVE_OUT', '2025-04-01', NULL, 'End of demo occupancy', '2025-04-01 08:00:00');

INSERT INTO vehicles (household_id, registered_by_membership_id, license_plate, vehicle_type,
                      registered_from, registered_until) VALUES
    (@demo_household, @demo_head_membership, '00DB00001', 'MOTORBIKE', '2025-01-01', '2025-02-01'),
    (@demo_household, @demo_head_membership, '00DB00001', 'MOTORBIKE', '2025-02-01', NULL),
    (@demo_household, @demo_head_membership, '00DB00002', 'MOTORBIKE', '2025-02-15', NULL),
    (@demo_household, @demo_head_membership, '00DB00003', 'CAR', '2025-02-15', NULL);

INSERT INTO fee_campaigns (fee_type_code, campaign_code, name, billing_month, starts_on, ends_on, due_date,
                           obligation, calculation_basis, unit_price, status)
SELECT f.code, CONCAT('DB02-DEMO-', f.code), f.name, '2025-03-01', '2025-03-01', '2025-03-31',
       CASE WHEN f.obligation = 'MANDATORY' THEN '2025-03-31' ELSE NULL END,
       f.obligation, f.calculation_basis,
       CASE f.code WHEN 'SERVICE' THEN 5000 WHEN 'MANAGEMENT' THEN 7000
                   WHEN 'MOTORBIKE_PARKING' THEN 70000 WHEN 'CAR_PARKING' THEN 1200000 END,
       'CLOSED'
FROM fee_types f
WHERE f.code IN ('SERVICE', 'MANAGEMENT', 'CONTRIBUTION', 'MOTORBIKE_PARKING', 'CAR_PARKING', 'ELECTRICITY', 'WATER', 'INTERNET');

INSERT INTO bills (apartment_number, bill_type, amount, due_date, description, status, created_at,
                   household_id, campaign_id, obligation, calculation_basis, quantity, area_m2,
                   unit_price_snapshot, amount_due, source_key)
SELECT 'DB02-DEMO-APT', fixture.legacy_type, COALESCE(fixture.amount_due, 0), c.due_date, c.name,
       fixture.bill_status, '2025-03-01 10:00:00', @demo_household, c.id, c.obligation, c.calculation_basis,
       fixture.quantity, fixture.area_m2, c.unit_price, fixture.amount_due,
       CONCAT('demo:DB02-DEMO-HH:2025-03:', c.fee_type_code)
FROM fee_campaigns c
JOIN (
    SELECT 'SERVICE' AS fee_code, 'SERVICE_COST' AS legacy_type, 400000 AS amount_due, 'UNPAID' AS bill_status,
           NULL AS quantity, 80.00 AS area_m2
    UNION ALL SELECT 'MANAGEMENT', 'FIXED_COST', 560000, 'PAID', NULL, 80.00
    UNION ALL SELECT 'CONTRIBUTION', 'CONTRIBUTION', NULL, 'PAID', NULL, NULL
    UNION ALL SELECT 'MOTORBIKE_PARKING', 'OTHER', 140000, 'UNPAID', 2, NULL
    UNION ALL SELECT 'CAR_PARKING', 'OTHER', 1200000, 'UNPAID', 1, NULL
    UNION ALL SELECT 'ELECTRICITY', 'ELECTRICITY', 320000, 'UNPAID', NULL, NULL
    UNION ALL SELECT 'WATER', 'WATER', 180000, 'PAID', NULL, NULL
    UNION ALL SELECT 'INTERNET', 'OTHER', 350000, 'UNPAID', NULL, NULL
) fixture ON c.fee_type_code = fixture.fee_code COLLATE utf8mb4_0900_bin
          AND c.campaign_code = CONCAT('DB02-DEMO-', c.fee_type_code);

INSERT INTO utility_charges (household_id, fee_type_code, billing_month, provider_name, provider_notice_ref,
                             reported_amount, received_at, bill_id)
SELECT b.household_id, c.fee_type_code, c.billing_month, 'Demo provider',
       CONCAT('DB02-NOTICE-', c.fee_type_code), b.amount_due, '2025-03-01 08:00:00', b.id
FROM bills b JOIN fee_campaigns c ON c.id = b.campaign_id
WHERE b.household_id = @demo_household AND c.calculation_basis = 'PROVIDER_AMOUNT';

-- Preserve the V2 demo history as a read-only compatibility example in the V3 ledger.
INSERT INTO payments (bill_id, receipt_number, method, external_reference, amount, paid_at, recorded_at, status,
                      ledger_version)
SELECT b.id, CONCAT('DB02-RCPT-', c.fee_type_code), 'BANK_TRANSFER', CONCAT('DB02-TX-', c.fee_type_code),
       CASE WHEN b.obligation = 'VOLUNTARY' THEN 125000 ELSE b.amount_due END,
       '2025-03-15 08:00:00', '2025-03-15 08:00:00', 'PAID', 2
FROM bills b JOIN fee_campaigns c ON c.id = b.campaign_id
WHERE b.household_id = @demo_household AND b.status = 'PAID';

INSERT INTO notifications (resident_id, message, is_read, created_at, bill_id)
SELECT @demo_head, 'Demo March service fee', 0, '2025-03-01 10:00:00', id
FROM bills WHERE source_key = 'demo:DB02-DEMO-HH:2025-03:SERVICE';

SET @demo_apartment = NULL, @demo_household = NULL, @demo_head = NULL, @demo_member = NULL,
    @demo_head_membership = NULL, @demo_member_membership = NULL;

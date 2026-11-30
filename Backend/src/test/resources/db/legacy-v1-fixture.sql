INSERT INTO apartments (id, apartment_number, area, floor, room_number, status, type) VALUES
    (101, 'LEGACY-01', 81.23456, 2, '3', 'OCCUPIED', 'STANDARD');

INSERT INTO residents (id, full_name, email, phone, age, gender, role, status) VALUES
    (201, 'Legacy Fixture', 'legacy-fixture@example.test', '0000000000', 34, 'OTHER', 'RESIDENT', 'THUONGTRU');

INSERT INTO users (id, name, password, role, activation, resident_id, date_created) VALUES
    (301, 'legacy-duplicate', NULL, 'USER', 0, 201, '18/01/2024'),
    (302, 'legacy-duplicate', NULL, 'USER', 0, 99999, '20/01/2024'),
    (303, 'legacy-admin-without-resident', NULL, 'ADMIN', 0, NULL, NULL);

INSERT INTO bills (id, apartment_number, amount, bill_type, status, due_date, created_at,
                   invoice_id, payment_reference_code) VALUES
    (401, 'LEGACY-01', 123456.7890123, 'FIXED_COST', 'PAID', '2024-02-10', '2024-02-01 11:00:00',
     771, 'LEGACY-PAID-1'),
    (402, 'LEGACY-ORPHAN', -17.125, 'OTHER', 'UNPAID', NULL, NULL, NULL, NULL);

INSERT INTO apartment_bills (apartment_id, bill_id) VALUES (101, 401), (101, 99999), (101, NULL);
INSERT INTO apartment_residents (apartment_id, resident_id) VALUES (101, 201), (101, 99999);
INSERT INTO resident_apartment_numbers (resident_id, apartment_number) VALUES (201, 'LEGACY-01'), (201, 'LEGACY-ORPHAN');

INSERT INTO apartment_fee_units VALUES (1, 250000, 15000, 1500000, 3500, 5000, 100000, 15000, 12000);

INSERT INTO notifications (id, resident_id, message, is_read, created_at) VALUES
    (501, 201, 'Legacy read notification', 1, '2024-02-02 08:00:00');
INSERT INTO manual_notifications (id, message, created_at) VALUES
    (601, 'Legacy manual notification', '2024-02-02 08:00:00');
INSERT INTO manual_notification_residents VALUES (601, 201);

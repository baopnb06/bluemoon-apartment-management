-- Dedicated QA seed for an active rental that began before the retest date.
INSERT INTO parking_rentals (parking_lot_id, vehicle_id, household_id, vehicle_type, starts_on, status)
SELECT lot.id, v.id, v.household_id, v.vehicle_type, CURRENT_DATE - INTERVAL 1 DAY, 'ACTIVE'
FROM parking_lots lot
JOIN vehicles v ON v.vehicle_type = lot.vehicle_type
WHERE lot.lot_code = 'QA-P1' AND v.registered_from < CURRENT_DATE
  AND (v.registered_until IS NULL OR v.registered_until > CURRENT_DATE)
  AND NOT EXISTS (SELECT 1 FROM parking_rentals r WHERE r.vehicle_id = v.id AND (r.ends_on IS NULL OR r.ends_on > CURRENT_DATE))
  AND NOT EXISTS (SELECT 1 FROM parking_rentals r WHERE r.parking_lot_id = lot.id AND (r.ends_on IS NULL OR r.ends_on > CURRENT_DATE))
ORDER BY v.id LIMIT 1;
SELECT LAST_INSERT_ID();

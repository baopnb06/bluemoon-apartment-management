-- Extend financial state without rewriting published amounts or identifiers.
ALTER TABLE bills
    MODIFY COLUMN status ENUM('PAID','UNPAID','CANCELLED') NOT NULL,
    ADD COLUMN cancelled_at DATETIME(6) NULL,
    ADD COLUMN cancelled_by_user_id BIGINT NULL,
    ADD COLUMN cancellation_reason VARCHAR(500) NULL,
    ADD COLUMN ad_hoc BIT(1) NOT NULL DEFAULT b'0',
    ADD COLUMN recurring_household_id BIGINT GENERATED ALWAYS AS (
        CASE WHEN ad_hoc = b'0' THEN household_id ELSE NULL END
    ) STORED,
    ADD UNIQUE KEY uq_bills_recurring_campaign_household (campaign_id, recurring_household_id),
    ADD CONSTRAINT fk_bills_cancelled_by FOREIGN KEY (cancelled_by_user_id) REFERENCES users(id),
    ADD CONSTRAINT ck_bills_cancellation CHECK (
        (status = 'CANCELLED' AND cancelled_at IS NOT NULL AND cancelled_by_user_id IS NOT NULL
            AND cancellation_reason IS NOT NULL AND CHAR_LENGTH(TRIM(cancellation_reason)) > 0
            AND billing_invoice_id IS NULL AND invoice_id IS NULL AND campaign_id IS NOT NULL)
        OR (status <> 'CANCELLED' AND cancelled_at IS NULL AND cancelled_by_user_id IS NULL
            AND cancellation_reason IS NULL)
    ),
    ADD CONSTRAINT ck_bills_ad_hoc CHECK (
        ad_hoc = b'0' OR (campaign_id IS NOT NULL AND household_id IS NOT NULL
            AND obligation = 'MANDATORY' AND calculation_basis = 'PROVIDER_AMOUNT'
            AND source_key IS NOT NULL AND LEFT(source_key, 6) = 'UC004:')
    );

UPDATE bills b JOIN fee_campaigns c ON c.id = b.campaign_id
SET b.ad_hoc = b'1', b.updated_at = b.updated_at
WHERE c.fee_type_code IN ('UC004_FIXED_COST', 'UC004_SERVICE_COST')
  AND c.obligation = 'MANDATORY' AND c.calculation_basis = 'PROVIDER_AMOUNT'
  AND REGEXP_LIKE(b.source_key, '^UC004:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$', 'c');

ALTER TABLE bills DROP INDEX uq_bills_campaign_household;

CREATE TABLE cancelled_invoice_lines (
    invoice_id BIGINT NOT NULL,
    bill_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    apartment_number VARCHAR(255) NOT NULL,
    bill_type VARCHAR(32) NOT NULL,
    description VARCHAR(255) NULL,
    due_date DATE NULL,
    bill_status VARCHAR(16) NOT NULL,
    amount_due DECIMAL(15,0) NULL,
    campaign_id BIGINT NULL,
    fee_type_code VARCHAR(32) NULL,
    fee_type_name VARCHAR(120) NULL,
    billing_month DATE NULL,
    obligation VARCHAR(16) NULL,
    calculation_basis VARCHAR(24) NULL,
    quantity INT NULL,
    area_m2 DECIMAL(10,2) NULL,
    unit_price_snapshot DECIMAL(15,0) NULL,
    created_at DATETIME(6) NULL,
    PRIMARY KEY (invoice_id, bill_id),
    CONSTRAINT fk_cancelled_lines_invoice FOREIGN KEY (invoice_id, household_id) REFERENCES invoices(id, household_id),
    CONSTRAINT fk_cancelled_lines_bill FOREIGN KEY (bill_id, household_id) REFERENCES bills(id, household_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO cancelled_invoice_lines
    (invoice_id, bill_id, household_id, apartment_number, bill_type, description, due_date, bill_status, amount_due,
     campaign_id, fee_type_code, fee_type_name, billing_month, obligation, calculation_basis, quantity, area_m2,
     unit_price_snapshot, created_at)
SELECT b.billing_invoice_id, b.id, b.household_id, b.apartment_number, b.bill_type, b.description, b.due_date,
       b.status, b.amount_due, b.campaign_id, c.fee_type_code, t.name, c.billing_month, b.obligation,
       b.calculation_basis, b.quantity, b.area_m2, b.unit_price_snapshot, b.created_at
FROM bills b JOIN invoices i ON i.id = b.billing_invoice_id
LEFT JOIN fee_campaigns c ON c.id = b.campaign_id LEFT JOIN fee_types t ON t.code = c.fee_type_code
WHERE i.status = 'CANCELLED';

-- Leave unusual paid or payment-linked historical records attached for reconciliation.
UPDATE bills b JOIN cancelled_invoice_lines l ON l.bill_id = b.id AND l.invoice_id = b.billing_invoice_id
SET b.billing_invoice_id = NULL, b.updated_at = b.updated_at
WHERE b.status = 'UNPAID'
  AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.invoice_id = l.invoice_id)
  AND NOT EXISTS (SELECT 1 FROM payments p WHERE p.bill_id = b.id);

-- CONTRIBUTION remains a generic fee type for existing campaigns.
INSERT INTO fee_types (code, name, obligation, calculation_basis) VALUES
    ('POVERTY_FUND', 'Quỹ vì người nghèo', 'VOLUNTARY', 'OPEN_CONTRIBUTION'),
    ('ISLAND_FUND', 'Quỹ biển đảo', 'VOLUNTARY', 'OPEN_CONTRIBUTION'),
    ('CHARITY_FUND', 'Quỹ từ thiện', 'VOLUNTARY', 'OPEN_CONTRIBUTION'),
    ('UC004_FIXED_COST', 'Phí cố định riêng', 'MANDATORY', 'PROVIDER_AMOUNT'),
    ('UC004_SERVICE_COST', 'Phí dịch vụ riêng', 'MANDATORY', 'PROVIDER_AMOUNT')
ON DUPLICATE KEY UPDATE code = fee_types.code;

-- Translate only original display labels, preserving administrator customizations.
UPDATE fee_types SET name = CASE code
    WHEN 'SERVICE' THEN 'Phí dịch vụ chung cư'
    WHEN 'MANAGEMENT' THEN 'Phí quản lý chung cư'
    WHEN 'CONTRIBUTION' THEN 'Đóng góp tự nguyện'
    WHEN 'MOTORBIKE_PARKING' THEN 'Phí gửi xe máy'
    WHEN 'CAR_PARKING' THEN 'Phí gửi ô tô'
    WHEN 'ELECTRICITY' THEN 'Tiền điện'
    WHEN 'WATER' THEN 'Tiền nước'
    WHEN 'INTERNET' THEN 'Tiền Internet'
END
WHERE (code, name) IN (
    ('SERVICE', 'Service fee'), ('MANAGEMENT', 'Management fee'), ('CONTRIBUTION', 'Voluntary contribution'),
    ('MOTORBIKE_PARKING', 'Motorbike parking'), ('CAR_PARKING', 'Car parking'),
    ('ELECTRICITY', 'Electricity'), ('WATER', 'Water'), ('INTERNET', 'Internet')
);

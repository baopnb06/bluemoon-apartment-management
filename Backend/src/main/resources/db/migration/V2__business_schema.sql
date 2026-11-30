-- Keep legacy values and relationships. Business references on existing rows remain NULL
-- until the owning module has verified the source data.
ALTER TABLE residents ADD COLUMN birth_date DATE NULL;
ALTER TABLE users ADD INDEX ix_users_name (name);

CREATE TABLE apartment_rooms (
    id BIGINT NOT NULL AUTO_INCREMENT,
    apartment_id BIGINT NOT NULL,
    room_code VARCHAR(32) NOT NULL,
    kind VARCHAR(40) NOT NULL,
    area_m2 DECIMAL(10,2) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_apartment_rooms_code (apartment_id, room_code),
    CONSTRAINT fk_apartment_rooms_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id),
    CONSTRAINT ck_apartment_rooms_details CHECK (
        CHAR_LENGTH(TRIM(room_code)) > 0 AND CHAR_LENGTH(TRIM(kind)) > 0 AND (area_m2 IS NULL OR area_m2 > 0)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE households (
    id BIGINT NOT NULL AUTO_INCREMENT,
    apartment_id BIGINT NOT NULL,
    household_code VARCHAR(32) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    open_apartment_id BIGINT GENERATED ALWAYS AS (IF(end_date IS NULL, apartment_id, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_households_code (household_code),
    UNIQUE KEY uq_households_open_apartment (open_apartment_id),
    KEY ix_households_apartment_dates (apartment_id, start_date, end_date),
    CONSTRAINT fk_households_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id),
    CONSTRAINT ck_households_details CHECK (
        CHAR_LENGTH(TRIM(household_code)) > 0 AND (end_date IS NULL OR end_date > start_date)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE memberships (
    id BIGINT NOT NULL AUTO_INCREMENT,
    household_id BIGINT NOT NULL,
    resident_id BIGINT NOT NULL,
    relationship_to_head VARCHAR(40) NOT NULL,
    is_head BIT(1) NOT NULL,
    is_primary BIT(1) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NULL,
    open_primary_resident_id BIGINT GENERATED ALWAYS AS (
        IF(end_date IS NULL AND is_primary = 1, resident_id, NULL)
    ) STORED,
    open_head_household_id BIGINT GENERATED ALWAYS AS (
        IF(end_date IS NULL AND is_head = 1, household_id, NULL)
    ) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_memberships_household_resident_start (household_id, resident_id, start_date),
    UNIQUE KEY uq_memberships_id_household (id, household_id),
    UNIQUE KEY uq_memberships_open_primary (open_primary_resident_id),
    UNIQUE KEY uq_memberships_open_head (open_head_household_id),
    KEY ix_memberships_resident_dates (resident_id, start_date, end_date),
    KEY ix_memberships_household_dates (household_id, start_date, end_date),
    CONSTRAINT fk_memberships_household FOREIGN KEY (household_id) REFERENCES households (id),
    CONSTRAINT fk_memberships_resident FOREIGN KEY (resident_id) REFERENCES residents (id),
    CONSTRAINT ck_memberships_details CHECK (
        CHAR_LENGTH(TRIM(relationship_to_head)) > 0 AND (end_date IS NULL OR end_date > start_date)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE residence_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    membership_id BIGINT NOT NULL,
    recorded_by_user_id BIGINT NULL,
    event_type VARCHAR(24) COLLATE utf8mb4_0900_bin NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE NULL,
    note VARCHAR(500) NULL,
    recorded_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY ix_residence_events_membership_date (membership_id, effective_from),
    CONSTRAINT fk_residence_events_membership FOREIGN KEY (membership_id) REFERENCES memberships (id),
    CONSTRAINT fk_residence_events_user FOREIGN KEY (recorded_by_user_id) REFERENCES users (id),
    CONSTRAINT ck_residence_events_type_dates CHECK (
        (event_type IN ('MOVE_IN', 'MOVE_OUT', 'RELATIONSHIP_CHANGE') AND effective_to IS NULL)
        OR (event_type IN ('TEMPORARY_STAY', 'TEMPORARY_ABSENCE')
            AND effective_to IS NOT NULL AND effective_to > effective_from)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE fee_types (
    code VARCHAR(32) COLLATE utf8mb4_0900_bin NOT NULL,
    name VARCHAR(120) NOT NULL,
    obligation VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    calculation_basis VARCHAR(24) COLLATE utf8mb4_0900_bin NOT NULL,
    PRIMARY KEY (code),
    UNIQUE KEY uq_fee_types_definition (code, obligation, calculation_basis),
    CONSTRAINT ck_fee_types_definition CHECK (
        (obligation = 'MANDATORY' AND calculation_basis IN ('AREA', 'VEHICLE_COUNT', 'PROVIDER_AMOUNT'))
        OR (obligation = 'VOLUNTARY' AND calculation_basis = 'OPEN_CONTRIBUTION')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Shared reference catalog. Prices are configured in campaigns, never inferred from V1.
INSERT INTO fee_types (code, name, obligation, calculation_basis) VALUES
    ('SERVICE', 'Service fee', 'MANDATORY', 'AREA'),
    ('MANAGEMENT', 'Management fee', 'MANDATORY', 'AREA'),
    ('CONTRIBUTION', 'Voluntary contribution', 'VOLUNTARY', 'OPEN_CONTRIBUTION'),
    ('MOTORBIKE_PARKING', 'Motorbike parking', 'MANDATORY', 'VEHICLE_COUNT'),
    ('CAR_PARKING', 'Car parking', 'MANDATORY', 'VEHICLE_COUNT'),
    ('ELECTRICITY', 'Electricity', 'MANDATORY', 'PROVIDER_AMOUNT'),
    ('WATER', 'Water', 'MANDATORY', 'PROVIDER_AMOUNT'),
    ('INTERNET', 'Internet', 'MANDATORY', 'PROVIDER_AMOUNT');

CREATE TABLE fee_campaigns (
    id BIGINT NOT NULL AUTO_INCREMENT,
    fee_type_code VARCHAR(32) COLLATE utf8mb4_0900_bin NOT NULL,
    campaign_code VARCHAR(48) NOT NULL,
    name VARCHAR(160) NOT NULL,
    billing_month DATE NOT NULL,
    starts_on DATE NOT NULL,
    ends_on DATE NOT NULL,
    due_date DATE NULL,
    obligation VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    calculation_basis VARCHAR(24) COLLATE utf8mb4_0900_bin NOT NULL,
    unit_price DECIMAL(15,0) NULL,
    status VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    monthly_key DATE GENERATED ALWAYS AS (IF(obligation = 'MANDATORY', billing_month, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_fee_campaigns_code (campaign_code),
    UNIQUE KEY uq_fee_campaigns_monthly (fee_type_code, monthly_key),
    UNIQUE KEY uq_fee_campaigns_definition (id, obligation, calculation_basis),
    KEY ix_fee_campaigns_month_type (billing_month, fee_type_code),
    CONSTRAINT fk_fee_campaigns_type FOREIGN KEY (fee_type_code, obligation, calculation_basis)
        REFERENCES fee_types (code, obligation, calculation_basis),
    CONSTRAINT ck_fee_campaigns_details CHECK (
        CHAR_LENGTH(TRIM(campaign_code)) > 0 AND DAYOFMONTH(billing_month) = 1
        AND ends_on >= starts_on AND (due_date IS NULL OR due_date >= starts_on)
        AND (obligation <> 'MANDATORY' OR due_date IS NOT NULL)
        AND status IN ('DRAFT', 'OPEN', 'CLOSED', 'CANCELLED')
        AND (
            (calculation_basis IN ('AREA', 'VEHICLE_COUNT') AND unit_price IS NOT NULL AND unit_price >= 0)
            OR (calculation_basis IN ('PROVIDER_AMOUNT', 'OPEN_CONTRIBUTION') AND unit_price IS NULL)
        )
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE bills
    ADD COLUMN household_id BIGINT NULL,
    ADD COLUMN campaign_id BIGINT NULL,
    ADD COLUMN obligation VARCHAR(16) COLLATE utf8mb4_0900_bin NULL,
    ADD COLUMN calculation_basis VARCHAR(24) COLLATE utf8mb4_0900_bin NULL,
    ADD COLUMN quantity INT NULL,
    ADD COLUMN area_m2 DECIMAL(10,2) NULL,
    ADD COLUMN unit_price_snapshot DECIMAL(15,0) NULL,
    ADD COLUMN amount_due DECIMAL(15,0) NULL,
    ADD COLUMN source_key VARCHAR(128) COLLATE utf8mb4_0900_bin NULL,
    ADD UNIQUE KEY uq_bills_campaign_household (campaign_id, household_id),
    ADD UNIQUE KEY uq_bills_source (source_key),
    ADD UNIQUE KEY uq_bills_id_household (id, household_id),
    ADD KEY ix_bills_household_campaign (household_id, campaign_id),
    ADD CONSTRAINT fk_bills_household FOREIGN KEY (household_id) REFERENCES households (id),
    ADD CONSTRAINT fk_bills_campaign FOREIGN KEY (campaign_id, obligation, calculation_basis)
        REFERENCES fee_campaigns (id, obligation, calculation_basis),
    ADD CONSTRAINT ck_bills_business_details CHECK (
        (household_id IS NULL AND campaign_id IS NULL AND obligation IS NULL AND calculation_basis IS NULL
            AND quantity IS NULL AND area_m2 IS NULL AND unit_price_snapshot IS NULL
            AND amount_due IS NULL AND source_key IS NULL)
        OR
        (household_id IS NOT NULL AND campaign_id IS NOT NULL AND obligation IS NOT NULL
            AND calculation_basis IS NOT NULL AND source_key IS NOT NULL AND CHAR_LENGTH(TRIM(source_key)) > 0
            AND created_at IS NOT NULL AND amount = COALESCE(amount_due, 0)
            AND (
                (obligation = 'MANDATORY' AND due_date IS NOT NULL AND amount_due IS NOT NULL AND amount_due >= 0)
                OR (obligation = 'VOLUNTARY' AND amount_due IS NULL)
            )
            AND (
                (calculation_basis = 'AREA' AND area_m2 IS NOT NULL AND area_m2 > 0 AND quantity IS NULL
                    AND unit_price_snapshot IS NOT NULL AND unit_price_snapshot >= 0
                    AND amount_due = ROUND(area_m2 * unit_price_snapshot, 0))
                OR (calculation_basis = 'VEHICLE_COUNT' AND area_m2 IS NULL AND quantity IS NOT NULL AND quantity > 0
                    AND unit_price_snapshot IS NOT NULL AND unit_price_snapshot >= 0
                    AND amount_due = quantity * unit_price_snapshot)
                OR (calculation_basis IN ('PROVIDER_AMOUNT', 'OPEN_CONTRIBUTION')
                    AND area_m2 IS NULL AND quantity IS NULL AND unit_price_snapshot IS NULL)
            )
        )
    );

CREATE TABLE payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    bill_id BIGINT NOT NULL,
    recorded_by_user_id BIGINT NULL,
    receipt_number VARCHAR(64) NOT NULL,
    method VARCHAR(24) COLLATE utf8mb4_0900_bin NOT NULL,
    external_reference VARCHAR(128) COLLATE utf8mb4_0900_bin NULL,
    amount DECIMAL(15,0) NOT NULL,
    paid_at DATETIME(6) NULL,
    recorded_at DATETIME(6) NOT NULL,
    status VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_payments_receipt (receipt_number),
    UNIQUE KEY uq_payments_external (method, external_reference),
    KEY ix_payments_bill_status_date (bill_id, status, paid_at),
    CONSTRAINT fk_payments_bill FOREIGN KEY (bill_id) REFERENCES bills (id),
    CONSTRAINT fk_payments_user FOREIGN KEY (recorded_by_user_id) REFERENCES users (id),
    CONSTRAINT ck_payments_details CHECK (
        amount > 0 AND CHAR_LENGTH(TRIM(receipt_number)) > 0
        AND (external_reference IS NULL OR CHAR_LENGTH(TRIM(external_reference)) > 0)
        AND method IN ('CASH', 'BANK_TRANSFER', 'OTHER')
        AND ((status IN ('PAID', 'REFUNDED') AND paid_at IS NOT NULL)
            OR (status IN ('UNPAID', 'FAILED') AND paid_at IS NULL))
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE notifications
    ADD COLUMN bill_id BIGINT NULL,
    ADD COLUMN read_at DATETIME(6) NULL,
    ADD KEY ix_notifications_resident_created (resident_id, created_at),
    ADD CONSTRAINT fk_notifications_bill FOREIGN KEY (bill_id) REFERENCES bills (id),
    ADD CONSTRAINT ck_notifications_read_at CHECK (read_at IS NULL OR (is_read = 1 AND read_at >= created_at));

CREATE TABLE vehicles (
    id BIGINT NOT NULL AUTO_INCREMENT,
    household_id BIGINT NOT NULL,
    registered_by_membership_id BIGINT NULL,
    license_plate VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    vehicle_type VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    registered_from DATE NOT NULL,
    registered_until DATE NULL,
    open_license_plate VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin GENERATED ALWAYS AS (
        IF(registered_until IS NULL, license_plate, NULL)
    ) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_vehicles_plate_from (license_plate, registered_from),
    UNIQUE KEY uq_vehicles_open_plate (open_license_plate),
    KEY ix_vehicles_household_dates (household_id, registered_from, registered_until),
    CONSTRAINT fk_vehicles_household FOREIGN KEY (household_id) REFERENCES households (id),
    CONSTRAINT fk_vehicles_registrant FOREIGN KEY (registered_by_membership_id, household_id)
        REFERENCES memberships (id, household_id),
    CONSTRAINT ck_vehicles_details CHECK (
        CHAR_LENGTH(license_plate) >= 5 AND NOT REGEXP_LIKE(license_plate, '[^A-Z0-9]', 'c')
        AND vehicle_type IN ('MOTORBIKE', 'CAR')
        AND (registered_until IS NULL OR registered_until > registered_from)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE utility_charges (
    id BIGINT NOT NULL AUTO_INCREMENT,
    household_id BIGINT NOT NULL,
    fee_type_code VARCHAR(32) COLLATE utf8mb4_0900_bin NOT NULL,
    billing_month DATE NOT NULL,
    provider_name VARCHAR(120) NULL,
    provider_notice_ref VARCHAR(120) NULL,
    reported_amount DECIMAL(15,0) NOT NULL,
    received_at DATETIME(6) NOT NULL,
    bill_id BIGINT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_utility_charges_month (household_id, fee_type_code, billing_month),
    UNIQUE KEY uq_utility_charges_bill (bill_id),
    CONSTRAINT fk_utility_charges_household FOREIGN KEY (household_id) REFERENCES households (id),
    CONSTRAINT fk_utility_charges_type FOREIGN KEY (fee_type_code) REFERENCES fee_types (code),
    CONSTRAINT fk_utility_charges_bill FOREIGN KEY (bill_id, household_id) REFERENCES bills (id, household_id),
    CONSTRAINT ck_utility_charges_details CHECK (
        fee_type_code IN ('ELECTRICITY', 'WATER', 'INTERNET') AND DAYOFMONTH(billing_month) = 1 AND reported_amount >= 0
        AND (provider_name IS NULL OR CHAR_LENGTH(TRIM(provider_name)) > 0)
        AND (provider_notice_ref IS NULL OR CHAR_LENGTH(TRIM(provider_notice_ref)) > 0)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

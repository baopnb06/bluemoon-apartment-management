-- Preserve legacy identifiers/amounts. Opt new writes into schema-level rules without
-- reclassifying historical users, payment rows or unverified invoice IDs.
ALTER TABLE users
    ADD COLUMN created_at DATETIME(6) NULL,
    ADD COLUMN identity_enforced BIT(1) NOT NULL DEFAULT b'0',
    ADD COLUMN registered_name VARCHAR(255) GENERATED ALWAYS AS (IF(identity_enforced = 1, name, NULL)) STORED,
    ADD COLUMN verified_resident_id BIGINT GENERATED ALWAYS AS (IF(identity_enforced = 1, resident_id, NULL)) STORED,
    ADD UNIQUE KEY uq_users_registered_name (registered_name),
    ADD UNIQUE KEY uq_users_verified_resident (verified_resident_id),
    ADD CONSTRAINT fk_users_verified_resident FOREIGN KEY (verified_resident_id) REFERENCES residents (id),
    ADD CONSTRAINT ck_users_enforced_identity CHECK (
        identity_enforced = 0 OR (
            name IS NOT NULL AND CHAR_LENGTH(TRIM(name)) > 0 AND name = TRIM(name)
            AND password IS NOT NULL AND CHAR_LENGTH(TRIM(password)) > 0
            AND role IS NOT NULL AND CHAR_LENGTH(TRIM(role)) > 0
        )
    );
ALTER TABLE users
    ALTER COLUMN identity_enforced SET DEFAULT b'1',
    MODIFY COLUMN created_at DATETIME(6) NULL DEFAULT CURRENT_TIMESTAMP(6),
    ALTER COLUMN role SET DEFAULT 'USER',
    ALTER COLUMN activation SET DEFAULT b'1';

ALTER TABLE residents
    MODIFY COLUMN email VARCHAR(255) NULL,
    ADD COLUMN birth_year SMALLINT NULL,
    ADD CONSTRAINT ck_residents_birth_year CHECK (
        birth_year IS NULL OR (birth_year BETWEEN 1800 AND 9999
            AND (birth_date IS NULL OR birth_year = YEAR(birth_date)))
    );

ALTER TABLE households
    ADD COLUMN contact_phone VARCHAR(32) NULL,
    ADD UNIQUE KEY uq_households_id_apartment (id, apartment_id);

ALTER TABLE residence_events
    ADD COLUMN reason TEXT NULL,
    ADD COLUMN destination VARCHAR(255) NULL,
    DROP CHECK ck_residence_events_type_dates,
    ADD CONSTRAINT ck_residence_events_type_dates_v3 CHECK (
        (event_type IN ('MOVE_IN', 'MOVE_OUT', 'RELATIONSHIP_CHANGE', 'BIRTH', 'DEATH') AND effective_to IS NULL)
        OR (event_type IN ('TEMPORARY_STAY', 'TEMPORARY_ABSENCE')
            AND effective_to IS NOT NULL AND effective_to > effective_from)
        OR (event_type = 'OTHER' AND (effective_to IS NULL OR effective_to > effective_from))
    );

ALTER TABLE fee_types
    ADD COLUMN description VARCHAR(500) NULL,
    ADD COLUMN is_active BIT(1) NOT NULL DEFAULT b'1',
    ADD COLUMN created_by_user_id BIGINT NULL,
    ADD COLUMN created_at DATETIME(6) NULL,
    ADD CONSTRAINT fk_fee_types_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id);
ALTER TABLE fee_types MODIFY COLUMN created_at DATETIME(6) NULL DEFAULT CURRENT_TIMESTAMP(6);

ALTER TABLE fee_campaigns
    ADD COLUMN description VARCHAR(500) NULL,
    ADD COLUMN target_amount DECIMAL(15,0) NULL,
    ADD COLUMN created_by_user_id BIGINT NULL,
    ADD COLUMN created_at DATETIME(6) NULL,
    ADD COLUMN notified_at DATETIME(6) NULL,
    ADD CONSTRAINT fk_fee_campaigns_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id),
    ADD CONSTRAINT ck_fee_campaigns_target CHECK (
        target_amount IS NULL OR (obligation = 'VOLUNTARY' AND target_amount > 0)
    ),
    ADD CONSTRAINT ck_fee_campaigns_notice_time CHECK (
        notified_at IS NULL OR (created_at IS NOT NULL AND notified_at >= created_at)
    );
ALTER TABLE fee_campaigns MODIFY COLUMN created_at DATETIME(6) NULL DEFAULT CURRENT_TIMESTAMP(6);

CREATE TABLE invoices (
    id BIGINT NOT NULL AUTO_INCREMENT,
    invoice_number VARCHAR(64) NOT NULL,
    household_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    payer_resident_id BIGINT NULL,
    resident_name_snapshot VARCHAR(255) NULL,
    total_amount DECIMAL(15,0) NOT NULL,
    description VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    due_date DATE NULL,
    last_check_time DATETIME(6) NULL,
    payment_reference_code VARCHAR(128) COLLATE utf8mb4_0900_bin NULL,
    qr_code_url VARCHAR(512) NULL,
    status VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_invoices_number (invoice_number),
    UNIQUE KEY uq_invoices_payment_reference (payment_reference_code),
    UNIQUE KEY uq_invoices_id_household (id, household_id),
    KEY ix_invoices_apartment_date (apartment_id, created_at),
    CONSTRAINT fk_invoices_household_apartment FOREIGN KEY (household_id, apartment_id)
        REFERENCES households (id, apartment_id),
    CONSTRAINT fk_invoices_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id),
    CONSTRAINT fk_invoices_payer FOREIGN KEY (payer_resident_id) REFERENCES residents (id),
    CONSTRAINT ck_invoices_details CHECK (
        CHAR_LENGTH(TRIM(invoice_number)) > 0 AND total_amount >= 0
        AND status IN ('DRAFT', 'ISSUED', 'PAID', 'CANCELLED')
        AND (status IN ('DRAFT', 'CANCELLED') OR total_amount > 0)
        AND (payment_reference_code IS NULL OR CHAR_LENGTH(TRIM(payment_reference_code)) > 0)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE bills
    ADD COLUMN billing_invoice_id BIGINT NULL,
    ADD COLUMN updated_at DATETIME(6) NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP(6),
    ADD COLUMN direct_payment_allowed TINYINT GENERATED ALWAYS AS (IF(billing_invoice_id IS NULL, 1, 0)) STORED,
    ADD UNIQUE KEY uq_bills_id_direct (id, direct_payment_allowed),
    ADD UNIQUE KEY uq_bills_id_obligation (id, obligation),
    ADD CONSTRAINT fk_bills_invoice_household FOREIGN KEY (billing_invoice_id, household_id)
        REFERENCES invoices (id, household_id),
    ADD CONSTRAINT ck_bills_invoice_scope CHECK (
        billing_invoice_id IS NULL OR (
            invoice_id IS NULL AND household_id IS NOT NULL AND obligation IS NOT NULL AND obligation = 'MANDATORY'
        )
    );

ALTER TABLE payments
    MODIFY COLUMN bill_id BIGINT NULL,
    ADD COLUMN invoice_id BIGINT NULL,
    ADD COLUMN payer_resident_id BIGINT NULL,
    ADD COLUMN payment_channel VARCHAR(16) COLLATE utf8mb4_0900_bin NULL,
    ADD COLUMN provider_code VARCHAR(32) COLLATE utf8mb4_0900_bin NULL,
    ADD COLUMN provider_transaction_id VARCHAR(128) COLLATE utf8mb4_0900_bin NULL,
    ADD COLUMN idempotency_key VARCHAR(128) COLLATE utf8mb4_0900_bin NULL,
    ADD COLUMN note VARCHAR(500) NULL,
    ADD COLUMN ledger_version SMALLINT NOT NULL DEFAULT 2,
    ADD COLUMN direct_target TINYINT GENERATED ALWAYS AS (IF(bill_id IS NULL, NULL, 1)) STORED,
    ADD COLUMN direct_obligation VARCHAR(16) COLLATE utf8mb4_0900_bin GENERATED ALWAYS AS (
        IF(bill_id IS NOT NULL AND ledger_version = 3, 'VOLUNTARY', NULL)
    ) STORED,
    ADD COLUMN successful_invoice_id BIGINT GENERATED ALWAYS AS (IF(status = 'PAID', invoice_id, NULL)) STORED,
    ADD UNIQUE KEY uq_payments_provider_transaction (provider_code, provider_transaction_id),
    ADD UNIQUE KEY uq_payments_idempotency (idempotency_key),
    ADD UNIQUE KEY uq_payments_successful_invoice (successful_invoice_id),
    ADD KEY ix_payments_invoice_status (invoice_id, status, paid_at),
    ADD KEY ix_payments_payer_status (payer_resident_id, status, paid_at),
    ADD CONSTRAINT fk_payments_invoice FOREIGN KEY (invoice_id) REFERENCES invoices (id),
    ADD CONSTRAINT fk_payments_payer FOREIGN KEY (payer_resident_id) REFERENCES residents (id),
    ADD CONSTRAINT fk_payments_bill_unbundled FOREIGN KEY (bill_id, direct_target)
        REFERENCES bills (id, direct_payment_allowed),
    ADD CONSTRAINT fk_payments_voluntary_bill FOREIGN KEY (bill_id, direct_obligation)
        REFERENCES bills (id, obligation),
    ADD CONSTRAINT ck_payments_one_target CHECK ((bill_id IS NULL) <> (invoice_id IS NULL)),
    ADD CONSTRAINT ck_payments_ledger_version CHECK (
        (ledger_version = 2 AND invoice_id IS NULL)
        OR (ledger_version = 3 AND payer_resident_id IS NOT NULL
            AND idempotency_key IS NOT NULL AND CHAR_LENGTH(TRIM(idempotency_key)) > 0
            AND payment_channel IS NOT NULL
            AND (
                (payment_channel = 'CASH' AND method = 'CASH')
                OR (payment_channel IN ('QR', 'TRANSFER') AND method = 'BANK_TRANSFER')
                OR (payment_channel = 'OTHER' AND method = 'OTHER')
            )
            AND (payment_channel <> 'QR' OR (
                provider_code IS NOT NULL AND CHAR_LENGTH(TRIM(provider_code)) > 0
                AND (status IN ('UNPAID', 'FAILED') OR provider_transaction_id IS NOT NULL)
            ))
        )
    ),
    ADD CONSTRAINT ck_payments_provider_reference CHECK (
        provider_transaction_id IS NULL OR (provider_code IS NOT NULL
            AND CHAR_LENGTH(TRIM(provider_code)) > 0 AND CHAR_LENGTH(TRIM(provider_transaction_id)) > 0)
    );
ALTER TABLE payments ALTER COLUMN ledger_version SET DEFAULT 3;

ALTER TABLE notifications
    MODIFY COLUMN message TEXT NOT NULL,
    ADD COLUMN campaign_id BIGINT NULL,
    ADD COLUMN title VARCHAR(255) NULL,
    ADD COLUMN delivery_status VARCHAR(16) COLLATE utf8mb4_0900_bin NULL,
    ADD COLUMN sent_at DATETIME(6) NULL,
    ADD CONSTRAINT fk_notifications_campaign FOREIGN KEY (campaign_id) REFERENCES fee_campaigns (id),
    ADD CONSTRAINT ck_notifications_delivery CHECK (
        (delivery_status IS NULL AND sent_at IS NULL)
        OR (delivery_status IS NOT NULL AND (
            (delivery_status IN ('PENDING', 'FAILED') AND sent_at IS NULL)
            OR (delivery_status = 'SENT' AND sent_at IS NOT NULL AND sent_at >= created_at)
        ))
    );

ALTER TABLE vehicles ADD UNIQUE KEY uq_vehicles_id_household_type (id, household_id, vehicle_type);

CREATE TABLE parking_lots (
    id BIGINT NOT NULL AUTO_INCREMENT,
    lot_code VARCHAR(50) NOT NULL,
    vehicle_type VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    status VARCHAR(24) COLLATE utf8mb4_0900_bin NOT NULL,
    location VARCHAR(100) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_parking_lots_code (lot_code),
    UNIQUE KEY uq_parking_lots_id_type (id, vehicle_type),
    CONSTRAINT ck_parking_lots_details CHECK (
        CHAR_LENGTH(TRIM(lot_code)) > 0 AND vehicle_type IN ('MOTORBIKE', 'CAR')
        AND status IN ('AVAILABLE', 'OUT_OF_SERVICE')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE parking_rentals (
    id BIGINT NOT NULL AUTO_INCREMENT,
    parking_lot_id BIGINT NOT NULL,
    vehicle_id BIGINT NOT NULL,
    household_id BIGINT NOT NULL,
    vehicle_type VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    starts_on DATE NOT NULL,
    ends_on DATE NULL,
    status VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    open_lot_id BIGINT GENERATED ALWAYS AS (
        IF(ends_on IS NULL AND status IN ('RESERVED', 'ACTIVE'), parking_lot_id, NULL)
    ) STORED,
    open_vehicle_id BIGINT GENERATED ALWAYS AS (
        IF(ends_on IS NULL AND status IN ('RESERVED', 'ACTIVE'), vehicle_id, NULL)
    ) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uq_parking_rentals_open_lot (open_lot_id),
    UNIQUE KEY uq_parking_rentals_open_vehicle (open_vehicle_id),
    KEY ix_parking_rentals_lot_dates (parking_lot_id, starts_on, ends_on),
    KEY ix_parking_rentals_vehicle_dates (vehicle_id, starts_on, ends_on),
    KEY ix_parking_rentals_household_dates (household_id, starts_on, ends_on),
    CONSTRAINT fk_parking_rentals_lot_type FOREIGN KEY (parking_lot_id, vehicle_type)
        REFERENCES parking_lots (id, vehicle_type),
    CONSTRAINT fk_parking_rentals_vehicle_context FOREIGN KEY (vehicle_id, household_id, vehicle_type)
        REFERENCES vehicles (id, household_id, vehicle_type),
    CONSTRAINT fk_parking_rentals_household FOREIGN KEY (household_id) REFERENCES households (id),
    CONSTRAINT ck_parking_rentals_details CHECK (
        status IN ('RESERVED', 'ACTIVE', 'ENDED', 'CANCELLED')
        AND (ends_on IS NULL OR ends_on > starts_on) AND (status <> 'ENDED' OR ends_on IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE resident_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    request_key VARCHAR(128) COLLATE utf8mb4_0900_bin NOT NULL,
    resident_id BIGINT NOT NULL,
    household_id BIGINT NULL,
    apartment_id BIGINT NULL,
    request_type VARCHAR(24) COLLATE utf8mb4_0900_bin NOT NULL,
    subject VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    proposed_change JSON NULL,
    status VARCHAR(16) COLLATE utf8mb4_0900_bin NOT NULL,
    created_at DATETIME(6) NOT NULL,
    reviewed_by_user_id BIGINT NULL,
    reviewed_at DATETIME(6) NULL,
    response TEXT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_resident_requests_key (request_key),
    KEY ix_resident_requests_resident_created (resident_id, created_at),
    KEY ix_resident_requests_status_created (status, created_at),
    CONSTRAINT fk_resident_requests_resident FOREIGN KEY (resident_id) REFERENCES residents (id),
    CONSTRAINT fk_resident_requests_household FOREIGN KEY (household_id) REFERENCES households (id),
    CONSTRAINT fk_resident_requests_apartment FOREIGN KEY (apartment_id) REFERENCES apartments (id),
    CONSTRAINT fk_resident_requests_household_apartment FOREIGN KEY (household_id, apartment_id)
        REFERENCES households (id, apartment_id),
    CONSTRAINT fk_resident_requests_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id),
    CONSTRAINT ck_resident_requests_details CHECK (
        CHAR_LENGTH(TRIM(request_key)) > 0 AND CHAR_LENGTH(TRIM(subject)) > 0 AND CHAR_LENGTH(TRIM(content)) > 0
        AND request_type IN ('UPDATE_INFO', 'COMPLAINT', 'SUGGESTION')
        AND (proposed_change IS NULL OR (request_type = 'UPDATE_INFO' AND JSON_TYPE(proposed_change) = 'OBJECT'))
        AND (
            (status = 'PENDING' AND reviewed_at IS NULL AND reviewed_by_user_id IS NULL AND response IS NULL)
            OR (reviewed_at IS NOT NULL AND reviewed_at >= created_at AND reviewed_by_user_id IS NOT NULL
                AND (status = 'REJECTED' OR (status = 'APPROVED' AND request_type = 'UPDATE_INFO')
                    OR (status = 'RESOLVED' AND request_type IN ('COMPLAINT', 'SUGGESTION'))))
        )
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

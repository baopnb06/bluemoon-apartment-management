package com.example.demo;

import com.example.demo.entity.Invoice;
import com.example.demo.entity.ParkingLot;
import com.example.demo.entity.ParkingRental;
import com.example.demo.entity.Payment;
import com.example.demo.entity.ResidentRequest;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.enums.ParkingLotStatus;
import com.example.demo.enums.ParkingRentalStatus;
import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentStatus;
import com.example.demo.enums.ResidentRequestStatus;
import com.example.demo.enums.ResidentRequestType;
import com.example.demo.enums.VehicleType;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.InvoiceRepository;
import com.example.demo.repository.ParkingLotRepository;
import com.example.demo.repository.ParkingRentalRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.repository.ResidentRequestRepository;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class SchemaFreezeTests {
    private static final LocalDate MONTH = LocalDate.of(2081, 6, 1);
    private static final LocalDateTime STAMP = MONTH.atTime(8, 0);
    private static final String CASH_PAYMENT = """
            INSERT INTO payments (bill_id, invoice_id, payer_resident_id, receipt_number, method, payment_channel,
                idempotency_key, amount, paid_at, recorded_at, status)
            VALUES (?, ?, ?, ?, 'CASH', 'CASH', ?, 50, ?, ?, ?)
            """;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private InvoiceRepository invoices;
    @Autowired private BillRepository bills;
    @Autowired private PaymentRepository payments;
    @Autowired private ParkingLotRepository parkingLots;
    @Autowired private ParkingRentalRepository rentals;
    @Autowired private ResidentRequestRepository requests;

    private long apartment;
    private long otherApartment;
    private long household;
    private long otherHousehold;
    private long payer;
    private long secondPayer;

    @BeforeEach
    void setUp() {
        apartment = insert("INSERT INTO apartments (apartment_number, room_number, area) VALUES ('AUDITIT01','2',80)");
        otherApartment = insert("INSERT INTO apartments (apartment_number, room_number) VALUES ('AUDITIT02','1')");
        household = insert("INSERT INTO households (apartment_id, household_code, start_date) VALUES (?,'AUDIT-IT-HH',?)",
                apartment, MONTH);
        otherHousehold = insert("INSERT INTO households (apartment_id, household_code, start_date) VALUES (?,'AUDIT-IT-OTHER',?)",
                otherApartment, MONTH);
        payer = insert("INSERT INTO residents (full_name, birth_year) VALUES ('Audit Test Member',2000)");
        secondPayer = insert("INSERT INTO residents (full_name, birth_year) VALUES ('Audit Test Child',2017)");
    }

    @Test
    void registeredIdentityAndYearOnlyProfileRespectConstraints() {
        var hash = passwordEncoder.encode(UUID.randomUUID().toString());
        String account = "INSERT INTO users (name,password,resident_id) VALUES (?,?,?)";
        long user = insert(account, "audit-it-member", hash, payer);
        assertThat(jdbc.queryForObject("SELECT verified_resident_id FROM users WHERE id = ?", Long.class, user))
                .isEqualTo(payer);
        assertThat(jdbc.queryForObject("SELECT created_at IS NOT NULL AND role='USER' AND activation=1 FROM users WHERE id=?",
                Boolean.class, user)).isTrue();
        rejects(1062, account, "AUDIT-IT-MEMBER", hash, secondPayer);
        rejects(1062, account, "audit-it-second", hash, payer);
        rejects(1452, account, "audit-it-orphan", hash, -100L);
        jdbc.update("INSERT INTO users (name,password,role) VALUES ('audit-it-admin',?,'ADMIN')", hash);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE id IN (?,?) AND email IS NULL AND birth_date IS NULL",
                Long.class, payer, secondPayer)).isEqualTo(2);
        rejects(3819, "UPDATE residents SET birth_date='2001-02-03' WHERE id=?", payer);
        jdbc.update("UPDATE residents SET birth_date='2000-02-03' WHERE id=?", payer);
    }

    @Test
    void invoiceGroupsBillsAndAllowsOnlyOneSuccessfulSettlement() {
        var invoice = new Invoice();
        invoice.setInvoiceNumber("AUDIT-IT-INV");
        invoice.setHouseholdId(household);
        invoice.setApartmentId(apartment);
        invoice.setPayerResidentId(payer);
        invoice.setCreatedAt(STAMP);
        invoice.setTotalAmount(new BigDecimal("100"));
        invoice.setStatus(InvoiceStatus.ISSUED);
        invoices.saveAndFlush(invoice);
        assertThat(invoices.findByInvoiceNumber("AUDIT-IT-INV")).contains(invoice);
        rejects(1452, "UPDATE invoices SET apartment_id = ? WHERE id = ?", otherApartment, invoice.getId());

        long electricity = issueBill(household, "AUDITIT01", campaign("ELECTRICITY"), "audit:it:electricity", 50L);
        long water = issueBill(household, "AUDITIT01", campaign("WATER"), "audit:it:water", 50L);
        long other = issueBill(otherHousehold, "AUDITIT02", campaign("INTERNET"), "audit:it:internet", 50L);
        String group = "UPDATE bills SET billing_invoice_id = ? WHERE id = ?";
        jdbc.update(group, invoice.getId(), electricity);
        jdbc.update(group, invoice.getId(), water);
        rejects(1452, group, invoice.getId(), other);
        assertThat(bills.findByBillingInvoiceIdOrderById(invoice.getId())).hasSize(2);
        assertThat(jdbc.queryForObject("SELECT SUM(amount_due) FROM bills WHERE billing_invoice_id=?", BigDecimal.class,
                invoice.getId())).isEqualByComparingTo(invoice.getTotalAmount());

        rejects(3819, CASH_PAYMENT, null, null, payer, "AUDIT-IT-NOTARGET", "audit:it:no-target", STAMP, STAMP, "PAID");
        rejects(3819, CASH_PAYMENT, null, invoice.getId(), null, "AUDIT-IT-NOPAYER", "audit:it:no-payer", STAMP, STAMP, "PAID");
        rejects(3819, CASH_PAYMENT, null, invoice.getId(), payer, "AUDIT-IT-NODATE", "audit:it:no-date", null, STAMP, "PAID");
        rejects(1452, CASH_PAYMENT, other, null, payer, "AUDIT-IT-DIRECT", "audit:it:direct", STAMP, STAMP, "PAID");
        rejects(1452, CASH_PAYMENT, electricity, null, payer, "AUDIT-IT-GROUPED", "audit:it:grouped", STAMP, STAMP, "PAID");

        var payment = new Payment();
        payment.setInvoiceId(invoice.getId());
        payment.setPayerResidentId(payer);
        payment.setReceiptNumber("AUDIT-IT-QR");
        payment.setAmount(new BigDecimal("100"));
        payment.setMethod(PaymentMethod.BANK_TRANSFER);
        payment.setPaymentChannel(PaymentChannel.QR);
        payment.setProviderCode("TEST");
        payment.setProviderTransactionId("audit-it-provider-ref");
        payment.setIdempotencyKey("audit:it:qr");
        payment.setPaidAt(STAMP);
        payment.setRecordedAt(STAMP);
        payment.setStatus(PaymentStatus.PAID);
        payments.saveAndFlush(payment);
        assertThat(payments.findByIdempotencyKey("audit:it:qr")).contains(payment);
        assertThat(payments.findByInvoiceIdOrderById(invoice.getId())).containsExactly(payment);

        rejects(1062, CASH_PAYMENT, null, invoice.getId(), secondPayer, "AUDIT-IT-REPEAT", "audit:it:repeat", STAMP, STAMP, "PAID");
        rejects(1062, CASH_PAYMENT, null, invoice.getId(), payer, "AUDIT-IT-RETRY", payment.getIdempotencyKey(), null, STAMP, "FAILED");
        rejects(1062, """
                INSERT INTO payments (invoice_id, payer_resident_id, receipt_number, method, payment_channel,
                    idempotency_key, provider_code, provider_transaction_id, amount, recorded_at, status)
                VALUES (?, ?, 'AUDIT-IT-CALLBACK', 'BANK_TRANSFER', 'QR', 'audit:it:callback', 'TEST', ?, 100, ?, 'UNPAID')
                """, invoice.getId(), payer, payment.getProviderTransactionId(), STAMP);
        rejects(3819, """
                INSERT INTO payments (invoice_id, payer_resident_id, receipt_number, method, payment_channel,
                    idempotency_key, provider_code, amount, paid_at, recorded_at, status)
                VALUES (?, ?, 'AUDIT-IT-NOPROVIDERREF', 'BANK_TRANSFER', 'QR', 'audit:it:missing-ref', 'TEST', 100, ?, ?, 'PAID')
                """, invoice.getId(), payer, STAMP, STAMP);
    }

    @Test
    void multipleNamedFundsAndPayersUseTheSameLedger() {
        jdbc.update("""
                INSERT INTO fee_types (code, name, obligation, calculation_basis)
                VALUES ('AUDIT_IT_RELIEF','Relief test','VOLUNTARY','OPEN_CONTRIBUTION'),
                       ('AUDIT_IT_SCHOOL','School test','VOLUNTARY','OPEN_CONTRIBUTION')
                """);
        long relief = campaign("AUDIT_IT_RELIEF");
        long school = campaign("AUDIT_IT_SCHOOL");
        jdbc.update("UPDATE fee_campaigns SET target_amount=500000 WHERE id IN (?,?)", relief, school);
        long reliefBill = issueBill(household, "AUDITIT01", relief, "audit:it:relief", null);
        long schoolBill = issueBill(household, "AUDITIT01", school, "audit:it:school", null);
        jdbc.update(CASH_PAYMENT, reliefBill, null, payer, "AUDIT-IT-R1", "audit:it:r1", STAMP, STAMP, "PAID");
        jdbc.update(CASH_PAYMENT, reliefBill, null, secondPayer, "AUDIT-IT-R2", "audit:it:r2", STAMP, STAMP, "PAID");
        jdbc.update(CASH_PAYMENT, schoolBill, null, payer, "AUDIT-IT-R3", "audit:it:r3", STAMP, STAMP, "PAID");
        assertThat(payments.findByPayerResidentIdOrderByPaidAtDesc(payer)).hasSize(2);
        assertThat(payments.findByBillIdOrderById(reliefBill)).hasSize(2);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM bills WHERE id IN (?,?) AND obligation='VOLUNTARY' AND amount_due IS NULL
                """, Long.class, reliefBill, schoolBill)).isEqualTo(2);
    }

    @Test
    void parkingAndResidentRequestKeepContextAndState() {
        long car = insert("""
                INSERT INTO vehicles (household_id, license_plate, vehicle_type, registered_from)
                VALUES (?, '00AUDIT01', 'CAR', ?)
                """, household, MONTH);
        long otherCar = insert("""
                INSERT INTO vehicles (household_id, license_plate, vehicle_type, registered_from)
                VALUES (?, '00AUDIT02', 'CAR', ?)
                """, household, MONTH);
        long motorcycleLot = insert("INSERT INTO parking_lots (lot_code,vehicle_type,status) VALUES ('AUDIT-IT-M','MOTORBIKE','AVAILABLE')");
        long otherCarLot = insert("INSERT INTO parking_lots (lot_code,vehicle_type,status) VALUES ('AUDIT-IT-C2','CAR','AVAILABLE')");
        var lot = new ParkingLot();
        lot.setLotCode("AUDIT-IT-C1");
        lot.setStatus(ParkingLotStatus.AVAILABLE);
        lot.setVehicleType(VehicleType.CAR);
        parkingLots.saveAndFlush(lot);

        var rental = new ParkingRental();
        rental.setParkingLotId(lot.getId());
        rental.setVehicleId(car);
        rental.setHouseholdId(household);
        rental.setStatus(ParkingRentalStatus.ACTIVE);
        rental.setVehicleType(VehicleType.CAR);
        rental.setStartsOn(MONTH);
        rentals.saveAndFlush(rental);
        String rentalInsert = """
                INSERT INTO parking_rentals (parking_lot_id,vehicle_id,household_id,vehicle_type,starts_on,status)
                VALUES (?,?,?,'CAR',?,'RESERVED')
                """;
        rejects(1062, rentalInsert, lot.getId(), otherCar, household, MONTH.plusDays(1));
        rejects(1062, rentalInsert, otherCarLot, car, household, MONTH.plusDays(1));
        rejects(1452, rentalInsert, motorcycleLot, otherCar, household, MONTH.plusDays(1));
        rejects(1452, rentalInsert, otherCarLot, otherCar, otherHousehold, MONTH.plusDays(1));
        rental.setStatus(ParkingRentalStatus.ENDED);
        rental.setEndsOn(MONTH.plusDays(1));
        rentals.saveAndFlush(rental);
        jdbc.update(rentalInsert, lot.getId(), car, household, MONTH.plusDays(1));
        assertThat(rentals.findByParkingLotIdOrderByStartsOnDesc(lot.getId())).hasSize(2);

        var request = new ResidentRequest();
        request.setRequestKey("audit:it:request");
        request.setResidentId(payer);
        request.setHouseholdId(household);
        request.setApartmentId(apartment);
        request.setRequestType(ResidentRequestType.UPDATE_INFO);
        request.setSubject("Contact update");
        request.setContent("Review this contact change");
        request.setProposedChange(JsonNodeFactory.instance.objectNode().put("phone", "0000000000"));
        request.setStatus(ResidentRequestStatus.PENDING);
        request.setCreatedAt(STAMP);
        requests.saveAndFlush(request);
        entityManager.clear();
        assertThat(requests.findByIdAndResidentId(request.getId(), payer).orElseThrow().getProposedChange()
                .get("phone").asText()).isEqualTo("0000000000");
        assertThat(requests.findByIdAndResidentId(request.getId(), secondPayer)).isEmpty();
        rejects(1452, "UPDATE resident_requests SET apartment_id=? WHERE id=?", otherApartment, request.getId());
        rejects(3819, "UPDATE resident_requests SET status='APPROVED' WHERE id=?", request.getId());
        rejects(3819, "UPDATE resident_requests SET proposed_change=JSON_ARRAY(1) WHERE id=?", request.getId());
    }

    private long campaign(String feeCode) {
        return insert("""
                INSERT INTO fee_campaigns (fee_type_code, campaign_code, name, billing_month, starts_on, ends_on,
                    due_date, obligation, calculation_basis, status)
                SELECT code, CONCAT('AUDIT-IT-',code), name, ?, ?, ?, IF(obligation='MANDATORY', ?, NULL),
                    obligation, calculation_basis, 'OPEN' FROM fee_types WHERE code=?
                """, MONTH, MONTH, MONTH.plusDays(10), MONTH.plusDays(10), feeCode);
    }

    private long issueBill(long house, String apartmentNumber, long campaignId, String sourceKey, Long amountDue) {
        return insert("""
                INSERT INTO bills (apartment_number, bill_type, amount, status, created_at, household_id, campaign_id,
                    obligation, calculation_basis, due_date, source_key, amount_due)
                SELECT ?, 'OTHER', COALESCE(?,0), 'UNPAID', ?, ?, id, obligation, calculation_basis, due_date, ?, ?
                FROM fee_campaigns WHERE id=?
                """, apartmentNumber, amountDue, STAMP, house, sourceKey, amountDue, campaignId);
    }

    private long insert(String sql, Object... args) {
        assertThat(jdbc.update(sql, args)).isEqualTo(1);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private void rejects(int errorCode, String sql, Object... args) {
        assertThatThrownBy(() -> jdbc.update(sql, args)).hasRootCauseInstanceOf(SQLException.class)
                .satisfies(error -> {
                    Throwable cause = error;
                    while (cause.getCause() != null) {
                        cause = cause.getCause();
                    }
                    assertThat(((SQLException) cause).getErrorCode()).isEqualTo(errorCode);
                });
    }
}

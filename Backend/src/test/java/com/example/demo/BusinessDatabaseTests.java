package com.example.demo;

import com.example.demo.entity.ApartmentRoom;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.FeeType;
import com.example.demo.entity.Household;
import com.example.demo.entity.Membership;
import com.example.demo.entity.Payment;
import com.example.demo.entity.ResidenceEvent;
import com.example.demo.entity.UtilityCharge;
import com.example.demo.entity.Vehicle;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentStatus;
import com.example.demo.enums.ResidenceEventType;
import com.example.demo.enums.VehicleType;
import com.example.demo.repository.ApartmentRoomRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.repository.ResidenceEventRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UtilityChargeRepository;
import com.example.demo.repository.VehicleRepository;
import com.example.demo.service.BillService;
import com.example.demo.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class BusinessDatabaseTests {
    private static final LocalDate MONTH = LocalDate.of(2080, 5, 1);
    private static final LocalDateTime RECORDED = MONTH.atTime(8, 0);
    private static final String APARTMENT = "DB02-IT-APT";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private ApartmentRoomRepository rooms;
    @Autowired private HouseholdRepository households;
    @Autowired private MembershipRepository memberships;
    @Autowired private ResidenceEventRepository events;
    @Autowired private ResidentRepository residents;
    @Autowired private FeeTypeRepository feeTypes;
    @Autowired private FeeCampaignRepository campaigns;
    @Autowired private BillRepository bills;
    @Autowired private PaymentRepository payments;
    @Autowired private VehicleRepository vehicles;
    @Autowired private UtilityChargeRepository utilities;
    @Autowired private BillService legacyBilling;
    @Autowired private NotificationService notifications;

    private long apartmentId;
    private long residentId;
    private Household household;

    @BeforeEach
    void createApartmentAndHousehold() {
        jdbc.update("INSERT INTO apartments (apartment_number, room_number, area) VALUES (?, '2', 80)", APARTMENT);
        apartmentId = jdbc.queryForObject("SELECT id FROM apartments WHERE apartment_number = ?", Long.class, APARTMENT);
        jdbc.update("INSERT INTO residents (email, full_name) VALUES ('db02-it@example.test','Test Resident')");
        residentId = jdbc.queryForObject("SELECT id FROM residents WHERE email = 'db02-it@example.test'", Long.class);
        household = new Household();
        household.setApartmentId(apartmentId);
        household.setHouseholdCode("DB02-IT-HH");
        household.setStartDate(MONTH);
        households.saveAndFlush(household);
    }

    @Test
    void residenceAndVehicleKeepHistoryAndRejectDuplicateOpenRecords() {
        var room = new ApartmentRoom();
        room.setApartmentId(apartmentId);
        room.setRoomCode("BED");
        room.setKind("Bedroom");
        room.setAreaM2(new BigDecimal("22.50"));
        rooms.saveAndFlush(room);
        assertThat(rooms.findByApartmentIdOrderByRoomCode(apartmentId)).extracting(ApartmentRoom::getRoomCode)
                .containsExactly("BED");
        rejects(1062, "INSERT INTO apartment_rooms (apartment_id, room_code, kind) VALUES (?, 'BED', 'Bedroom')",
                apartmentId);
        rejects(1062, "INSERT INTO apartments (apartment_number, room_number) VALUES (?, '1')", APARTMENT);
        rejects(1062, "INSERT INTO households (apartment_id, household_code, start_date) VALUES (?, 'IT-SECOND', ?)",
                apartmentId, MONTH.plusDays(1));
        jdbc.update("INSERT INTO households (apartment_id, household_code, start_date, end_date) VALUES (?, 'IT-FORMER', ?, ?)",
                apartmentId, MONTH.minusMonths(3), MONTH);
        long formerHousehold = households.findByHouseholdCode("IT-FORMER").orElseThrow().getId();
        rejects(1452, "INSERT INTO households (apartment_id, household_code, start_date) VALUES (-1, 'IT-ORPHAN', ?)", MONTH);

        var head = new Membership();
        head.setHouseholdId(household.getId());
        head.setResidentId(residentId);
        head.setRelationshipToHead("SELF");
        head.setHead(true);
        head.setPrimaryResidence(true);
        head.setStartDate(MONTH);
        memberships.saveAndFlush(head);
        assertThat(memberships.findByResidentIdOrderByStartDateDesc(residentId)).hasSize(1);
        rejects(1062, """
                INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date)
                VALUES (?, ?, 'SPOUSE', 0, 1, ?)
                """, formerHousehold, residentId, MONTH.plusDays(1));
        rejects(1062, """
                INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date)
                VALUES (?, ?, 'SELF', 1, 0, ?)
                """, household.getId(), residentId, MONTH.plusDays(1));

        var event = new ResidenceEvent();
        event.setMembershipId(head.getId());
        event.setEventType(ResidenceEventType.TEMPORARY_ABSENCE);
        event.setEffectiveFrom(MONTH.plusDays(2));
        event.setEffectiveTo(MONTH.plusDays(3));
        event.setRecordedAt(RECORDED);
        events.saveAndFlush(event);
        assertThat(events.findByMembershipIdOrderByEffectiveFromDesc(head.getId())).hasSize(1);
        rejects(3819, """
                INSERT INTO residence_events (membership_id, event_type, effective_from, recorded_at)
                VALUES (?, 'TEMPORARY_STAY', ?, ?)
                """, head.getId(), MONTH, RECORDED);

        var vehicle = new Vehicle();
        vehicle.setHouseholdId(household.getId());
        vehicle.setRegisteredByMembershipId(head.getId());
        vehicle.setLicensePlate("01IT00001");
        vehicle.setVehicleType(VehicleType.CAR);
        vehicle.setRegisteredFrom(MONTH);
        vehicles.saveAndFlush(vehicle);
        assertThat(vehicles.findByHouseholdIdOrderByRegisteredFromDesc(household.getId())).hasSize(1);
        String insertVehicle = """
                INSERT INTO vehicles (household_id, registered_by_membership_id, license_plate, vehicle_type, registered_from)
                VALUES (?, ?, ?, 'CAR', ?)
                """;
        rejects(1062, insertVehicle, household.getId(), head.getId(), "01IT00001", MONTH.plusDays(1));
        rejects(3819, insertVehicle, household.getId(), head.getId(), "01it-00001", MONTH.plusDays(1));
        rejects(1452, insertVehicle, formerHousehold, head.getId(), "01IT00002", MONTH.plusDays(1));
        vehicle.setRegisteredUntil(MONTH.plusDays(2));
        vehicles.saveAndFlush(vehicle);
        jdbc.update(insertVehicle, household.getId(), head.getId(), "01IT00001", MONTH.plusDays(2));
    }

    @Test
    void billingSnapshotsAndPaymentsRespectDatabaseConstraints() {
        assertThat(feeTypes.findAll()).extracting(FeeType::getCode)
                .contains("SERVICE", "MANAGEMENT", "CONTRIBUTION", "MOTORBIKE_PARKING", "CAR_PARKING", "ELECTRICITY", "WATER", "INTERNET");

        var serviceCampaign = createCampaign("SERVICE");
        assertThat(campaigns.findByBillingMonthAndFeeTypeCode(MONTH, "SERVICE")).containsExactly(serviceCampaign);
        String copyCampaign = """
                INSERT INTO fee_campaigns (fee_type_code, campaign_code, name, billing_month, starts_on, ends_on,
                    due_date, obligation, calculation_basis, unit_price, status)
                SELECT fee_type_code, ?, name, billing_month, starts_on, ends_on,
                    due_date, obligation, calculation_basis, unit_price, status FROM fee_campaigns WHERE id = ?
                """;
        rejects(1062, copyCampaign, "DB02-IT-DUP-MONTH", serviceCampaign.getId());
        var bill = createBill(serviceCampaign, new BigDecimal("500063"));
        assertThat(bills.findByCampaignIdAndHouseholdId(serviceCampaign.getId(), household.getId())).contains(bill);
        rejects(1062, """
                INSERT INTO bills (household_id, campaign_id, apartment_number, bill_type, amount, due_date, status,
                    created_at, obligation, calculation_basis, area_m2, unit_price_snapshot, amount_due, source_key)
                SELECT household_id, campaign_id, apartment_number, bill_type, amount, due_date, status,
                    created_at, obligation, calculation_basis, area_m2, unit_price_snapshot, amount_due, 'it:duplicate'
                FROM bills WHERE id = ?
                """, bill.getId());
        rejects(3819, "UPDATE bills SET amount_due = -1, amount = -1 WHERE id = ?", bill.getId());
        rejects(3819, "UPDATE bills SET amount_due = 500064, amount = 500064 WHERE id = ?", bill.getId());

        var voluntary = createCampaign("CONTRIBUTION");
        jdbc.update(copyCampaign, "DB02-IT-VOLUNTARY-SECOND", voluntary.getId());
        var contribution = createBill(voluntary, null);
        rejects(3819, "UPDATE bills SET amount_due = 1, amount = 1 WHERE id = ?", contribution.getId());

        var payment = new Payment();
        payment.setBillId(contribution.getId());
        payment.setPayerResidentId(residentId);
        payment.setPaymentChannel(PaymentChannel.TRANSFER);
        payment.setIdempotencyKey("db02:it:payment:1");
        payment.setAmount(new BigDecimal("17000"));
        payment.setPaidAt(RECORDED);
        payment.setRecordedAt(RECORDED);
        payment.setMethod(PaymentMethod.BANK_TRANSFER);
        payment.setStatus(PaymentStatus.PAID);
        payment.setReceiptNumber("DB02-IT-RECEIPT");
        payment.setExternalReference("db02:it:transfer");
        payments.saveAndFlush(payment);
        assertThat(payments.findByBillIdOrderById(contribution.getId())).containsExactly(payment);
        String insertPayment = """
                INSERT INTO payments (bill_id, payer_resident_id, payment_channel, idempotency_key, receipt_number,
                    method, external_reference, amount, paid_at, recorded_at, status)
                VALUES (?, ?, 'TRANSFER', 'db02:it:payment:duplicate', ?, 'BANK_TRANSFER', ?, ?, ?, ?, 'PAID')
                """;
        rejects(1062, insertPayment, contribution.getId(), residentId, "DB02-IT-RECEIPT", "db02:it:other", 1, RECORDED, RECORDED);
        rejects(1062, insertPayment, contribution.getId(), residentId, "DB02-IT-SECOND", "db02:it:transfer", 1, RECORDED, RECORDED);
        rejects(3819, insertPayment, contribution.getId(), residentId, "DB02-IT-SECOND", null, 0, RECORDED, RECORDED);
        rejects(3819, insertPayment, contribution.getId(), residentId, "DB02-IT-SECOND", null, 1, null, RECORDED);

        var utilityBill = createBill(createCampaign("WATER"), new BigDecimal("180000"));
        rejects(1062, "UPDATE bills SET source_key = ? WHERE id = ?", bill.getSourceKey(), utilityBill.getId());
        var utility = new UtilityCharge();
        utility.setHouseholdId(household.getId());
        utility.setFeeTypeCode("WATER");
        utility.setBillingMonth(MONTH);
        utility.setReportedAmount(new BigDecimal("180000"));
        utility.setReceivedAt(RECORDED);
        utility.setBillId(utilityBill.getId());
        utilities.saveAndFlush(utility);
        assertThat(utilities.findByHouseholdIdAndFeeTypeCodeAndBillingMonth(household.getId(), "WATER", MONTH))
                .contains(utility);
        rejects(1062, """
                INSERT INTO utility_charges (household_id, fee_type_code, billing_month, reported_amount, received_at)
                VALUES (?, 'WATER', ?, 5, ?)
                """, household.getId(), MONTH, RECORDED);
        jdbc.update("INSERT INTO households (apartment_id, household_code, start_date, end_date) VALUES (?, 'IT-FORMER', ?, ?)",
                apartmentId, MONTH.minusMonths(3), MONTH);
        long formerHousehold = households.findByHouseholdCode("IT-FORMER").orElseThrow().getId();
        rejects(1452, "UPDATE utility_charges SET household_id = ? WHERE id = ?", formerHousehold, utility.getId());
    }

    @Test
    void legacyBillingAndNotificationActionsRemainCompatible() {
        var business = createBill(createCampaign("WATER"), new BigDecimal("180000"));
        String legacyApartment = APARTMENT + "-" + UUID.randomUUID();
        jdbc.update("INSERT INTO bills (apartment_number, bill_type, amount, status) VALUES (?, 'WATER', 450.125, 'UNPAID')",
                legacyApartment);
        long legacyId = jdbc.queryForObject("SELECT id FROM bills WHERE apartment_number = ? AND description IS NULL",
                Long.class, legacyApartment);
        var legacy = legacyBilling.getBillById(legacyId);

        assertThat(legacyBilling.getAllBills()).contains(legacy).doesNotContain(business);
        assertThat(legacyBilling.filterBills(Map.of("apartmentNumber", legacyApartment, "filterLogic", "AND")))
                .containsExactly(legacy);
        assertThat(legacyBilling.filterBills(Map.of("apartmentNumber", legacyApartment, "filterLogic", "OR")))
                .containsExactly(legacy);
        assertThat(legacyBilling.findByIdIn(Set.of(legacy.getId(), business.getId()))).containsExactly(legacy);
        assertThat(legacyBilling.getBillById(business.getId())).isNull();
        assertThatThrownBy(() -> legacyBilling.confirmPayment(business.getId(), "fixture", true))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> legacyBilling.deleteBillById(business.getId()))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("405 METHOD_NOT_ALLOWED");
        assertThat(bills.existsById(business.getId())).isTrue();
        assertThat(legacyBilling.getBillById(legacy.getId()).getAmount()).isEqualTo(450.125);

        jdbc.update("""
                INSERT INTO notifications (resident_id, bill_id, message, is_read, created_at)
                VALUES (?, ?, 'Bill fixture', 0, '2025-01-01 08:00:00')
                """, residentId, business.getId());
        long notificationId = jdbc.queryForObject(
                "SELECT id FROM notifications WHERE resident_id = ? AND bill_id = ?", Long.class, residentId, business.getId());
        notifications.markAsReadById(notificationId);
        bills.flush();
        assertThat(jdbc.queryForObject("SELECT read_at FROM notifications WHERE id = ?", LocalDateTime.class, notificationId))
                .isNotNull();
        jdbc.update("""
                INSERT INTO notifications (resident_id, message, is_read, created_at)
                VALUES (?, 'Legacy fixture', 0, '2025-01-01 08:00:00')
                """, residentId);
        notifications.markAllAsRead(residents.getReferenceById(residentId));
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE resident_id = ? AND is_read = 1 AND read_at IS NOT NULL",
                Long.class, residentId)).isEqualTo(2L);
    }

    private FeeCampaign createCampaign(String code) {
        var fee = feeTypes.findById(code).orElseThrow();
        var campaign = new FeeCampaign();
        campaign.setFeeTypeCode(code);
        campaign.setCampaignCode("DB02-IT-" + code);
        campaign.setName(code);
        campaign.setBillingMonth(MONTH);
        campaign.setStartsOn(MONTH);
        campaign.setEndsOn(MONTH.plusDays(15));
        campaign.setObligation(fee.getObligation());
        campaign.setCalculationBasis(fee.getCalculationBasis());
        campaign.setStatus(FeeCampaignStatus.OPEN);
        if (fee.getObligation() == FeeObligation.MANDATORY) {
            campaign.setDueDate(MONTH.plusDays(15));
        }
        if (fee.getCalculationBasis() == CalculationBasis.AREA) {
            campaign.setUnitPrice(new BigDecimal("6250"));
        }
        return campaigns.saveAndFlush(campaign);
    }

    private Bill createBill(FeeCampaign campaign, BigDecimal amount) {
        var bill = new Bill();
        bill.setApartmentNumber(APARTMENT);
        bill.setBillType(BillType.OTHER);
        bill.setHouseholdId(household.getId());
        bill.setCampaignId(campaign.getId());
        bill.setObligation(campaign.getObligation());
        bill.setCalculationBasis(campaign.getCalculationBasis());
        bill.setAmountDue(amount);
        bill.setAmount(amount == null ? 0.0 : amount.doubleValue());
        bill.setDueDate(campaign.getDueDate());
        bill.setStatus(BillStatus.UNPAID);
        bill.setSourceKey("it:" + campaign.getFeeTypeCode());
        if (campaign.getCalculationBasis() == CalculationBasis.AREA) {
            bill.setAreaM2(new BigDecimal("80.01"));
            bill.setUnitPriceSnapshot(campaign.getUnitPrice());
        }
        return bills.saveAndFlush(bill);
    }

    private void rejects(int errorCode, String sql, Object... arguments) {
        assertThatThrownBy(() -> jdbc.update(sql, arguments)).satisfies(error -> {
            Throwable cause = error;
            while (cause.getCause() != null) {
                cause = cause.getCause();
            }
            assertThat(cause).isInstanceOfSatisfying(SQLException.class,
                    sqlError -> assertThat(sqlError.getErrorCode()).isEqualTo(errorCode));
        });
    }
}

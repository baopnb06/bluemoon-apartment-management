package com.example.demo;

import com.example.demo.enums.VehicleType;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.VehicleRepository;
import com.example.demo.service.JwtService;
import com.example.demo.service.ParkingFeeService;
import com.example.demo.service.VehicleService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.StreamSupport;

import static com.example.demo.TestTokens.tokenFor;
import static com.example.demo.enums.VehicleType.CAR;
import static com.example.demo.enums.VehicleType.MOTORBIKE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ParkingFeeHttpTests {
    private static final String FEES = "/api/admin/parking-fees";
    private static final YearMonth MONTH = YearMonth.of(2019, 6);
    private static final LocalDate CUTOFF = MONTH.atDay(1);
    private static final LocalDate BEFORE = CUTOFF.minusMonths(1);
    private static final LocalDate AFTER = CUTOFF.plusMonths(1);

    @Autowired private TestRestTemplate http;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper json;
    @Autowired private VehicleRepository vehicles;
    @Autowired private VehicleService registrations;
    @Autowired private ParkingFeeService parkingFees;
    @Autowired private BillRepository bills;

    private final String prefix = "PF" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> households = new ArrayList<>();
    private final List<Long> lots = new ArrayList<>();
    private final List<Long> residents = new ArrayList<>();

    @AfterEach
    void cleanup() {
        residents.forEach(id -> jdbc.update("DELETE FROM notifications WHERE resident_id=?", id));
        households.forEach(id -> jdbc.update("DELETE FROM memberships WHERE household_id=?", id));
        for (long id : households) {
            jdbc.update("DELETE FROM payments WHERE invoice_id IN (SELECT id FROM invoices WHERE household_id=?)", id);
            jdbc.update("DELETE FROM bills WHERE household_id=?", id);
            jdbc.update("DELETE FROM invoices WHERE household_id=?", id);
            jdbc.update("DELETE FROM parking_rentals WHERE household_id=?", id);
            jdbc.update("DELETE FROM vehicles WHERE household_id=?", id);
            jdbc.update("DELETE FROM households WHERE id=?", id);
        }
        lots.forEach(id -> jdbc.update("DELETE FROM parking_lots WHERE id=?", id));
        apartments.forEach(id -> jdbc.update("DELETE FROM apartments WHERE id=?", id));
        jdbc.update("DELETE FROM fee_campaigns WHERE campaign_code LIKE ?", prefix + "%");
        jdbc.update("DELETE FROM users WHERE name IN (?,?)", prefix + "-ADMIN", prefix + "-USER");
        residents.forEach(id -> jdbc.update("DELETE FROM residents WHERE id=?", id));
    }

    @Test
    void reproducesDecemberInvoiceEligibilityBeforeAndAfterIssuance() throws Exception {
        YearMonth december = YearMonth.of(2026, 12);
        YearMonth january = december.plusMonths(1);
        LocalDate first = december.atDay(1);
        long early = household("EARLY", first.minusMonths(1), null);
        long late = household("LATE", first.minusMonths(1), null);
        vehicle(early, "EARLY", MOTORBIKE, first, null);
        vehicle(late, "LATE", MOTORBIKE, first.plusDays(14), null);
        long campaign = campaign("MOTORBIKE_PARKING", "OPEN", "70000", first);
        String admin = token("ADMIN");

        String available = "/api/admin/invoices/available-bills?billingMonth=" + december + "&householdId=";
        assertThat(read(call(GET, available + early, admin))).as("PK18: đợt mở chưa phát hành").isEmpty();
        var preview = read(call(GET, FEES + "/preview?month=" + december, admin));
        assertThat(preview.path("cutoffDate").asText()).isEqualTo("2026-12-01");
        assertRow(preview, early, 1, 0, "70000", "0", "70000");
        assertThat(preview.path("households").findValuesAsText("householdId")).as("PK04")
                .doesNotContain(Long.toString(late));
        var issued = read(request(POST, FEES + "/issue?month=" + december,
                Map.of("confirmationToken", preview.path("confirmationToken").asText()), admin));
        assertThat(issued.path("created").asInt()).isEqualTo(1);
        long billId = bills.findByCampaignIdAndHouseholdId(campaign, early).orElseThrow().getId();
        assertThat(read(call(GET, available + early, admin)).findValuesAsText("id"))
                .as("PK17: khoản đã phát hành").containsExactly(Long.toString(billId));
        assertThat(read(call(GET, available + late, admin))).isEmpty();
        assertRow(read(call(GET, FEES + "/preview?month=" + january, admin)), late, 1, 0, "70000", "0", "70000");
    }

    @Test
    void decemberAndJanuaryRegistrationCutoffMatrix() throws Exception {
        YearMonth december = YearMonth.of(2026, 12);
        YearMonth january = december.plusMonths(1);
        LocalDate first = december.atDay(1);
        String admin = token("ADMIN");
        String campaignEndpoint = "/api/admin/fee-campaigns";
        var bikes = campaignRequest("MOTORBIKE_PARKING", december, december.atEndOfMonth());
        var cars = campaignRequest("CAR_PARKING", december, december.atEndOfMonth());
        var badPrice = new LinkedHashMap<>(bikes);
        badPrice.put("unitPrice", 1);
        assertThat(request(POST, campaignEndpoint, badPrice, admin).getStatusCode()).as("PK14 đơn lẻ").isEqualTo(BAD_REQUEST);
        assertThat(request(POST, campaignEndpoint + "/batch", Map.of("items", List.of(cars, badPrice)), admin)
                .getStatusCode().value()).as("PK14 hàng loạt").isEqualTo(422);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM fee_campaigns WHERE campaign_code LIKE ?",
                Long.class, prefix + "%")).isZero();
        var campaigns = read(request(POST, campaignEndpoint + "/batch", Map.of("items", List.of(bikes, cars)), admin));
        assertThat(campaigns.findValuesAsText("unitPrice")).containsExactly("70000", "1200000");
        assertThat(campaigns.findValuesAsText("status")).containsExactly("OPEN", "OPEN");
        long decemberBike = campaigns.get(0).path("id").asLong();
        jdbc.update("UPDATE fee_campaigns SET created_at=? WHERE id=?", december.atEndOfMonth().atTime(18, 0), decemberBike);
        long januaryBike = read(request(POST, campaignEndpoint,
                campaignRequest("MOTORBIKE_PARKING", january, january.atDay(1)), admin)).path("id").asLong();

        Map<String, Long> homes = new LinkedHashMap<>();
        for (int code : new int[]{1, 2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 16}) {
            String key = "PK" + code;
            homes.put(key, household(key, first.minusMonths(1), null));
        }
        vehicle(homes.get("PK1"), "1", MOTORBIKE, first.minusDays(1), null);
        vehicle(homes.get("PK2"), "2", MOTORBIKE, first, null);
        vehicle(homes.get("PK3"), "3", MOTORBIKE, first.plusDays(1), null);
        vehicle(homes.get("PK4"), "4", MOTORBIKE, first.plusDays(14), null);
        vehicle(homes.get("PK5"), "5", MOTORBIKE, december.atEndOfMonth(), null);
        vehicle(homes.get("PK7"), "71", MOTORBIKE, first, null);
        vehicle(homes.get("PK7"), "72", MOTORBIKE, first.minusDays(1), null);
        vehicle(homes.get("PK8"), "8", CAR, first, null);
        vehicle(homes.get("PK9"), "91", MOTORBIKE, first, null);
        vehicle(homes.get("PK9"), "92", MOTORBIKE, first, null);
        vehicle(homes.get("PK9"), "93", CAR, first, null);
        vehicle(homes.get("PK10"), "101", MOTORBIKE, first, null);
        vehicle(homes.get("PK10"), "102", MOTORBIKE, first.plusDays(10), null);
        vehicle(homes.get("PK11"), "11", MOTORBIKE, first.minusWeeks(2), first.minusDays(1));
        vehicle(homes.get("PK12"), "12", MOTORBIKE, first, null);

        var decemberPreview = read(call(GET, FEES + "/preview?month=" + december, admin));
        assertThat(decemberPreview.path("cutoffDate").asText()).as("PK13: tạo cuối tháng")
                .isEqualTo("2026-12-01");
        for (String key : List.of("PK1", "PK2", "PK10", "PK12")) {
            assertRow(decemberPreview, homes.get(key), 1, 0, "70000", "0", "70000");
        }
        assertRow(decemberPreview, homes.get("PK7"), 2, 0, "140000", "0", "140000");
        assertRow(decemberPreview, homes.get("PK8"), 0, 1, "0", "1200000", "1200000");
        assertRow(decemberPreview, homes.get("PK9"), 2, 1, "140000", "1200000", "1340000");
        var excluded = List.of("PK3", "PK4", "PK5", "PK11", "PK16");
        for (String key : excluded) {
            assertThat(decemberPreview.path("households").findValuesAsText("householdId"))
                    .as(key).doesNotContain(homes.get(key).toString());
        }

        var issueBody = Map.of("confirmationToken", decemberPreview.path("confirmationToken").asText(), "unitPrice", "1");
        var firstIssue = read(request(POST, FEES + "/issue?month=" + december, issueBody, admin));
        assertThat(firstIssue.path("created").asInt()).isEqualTo(8);
        for (String key : excluded) {
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE household_id=?",
                    Long.class, homes.get(key))).as(key).isZero();
        }
        assertThat(jdbc.queryForObject("SELECT SUM(amount_due) FROM bills WHERE household_id=?",
                Long.class, homes.get("PK9"))).as("PK09").isEqualTo(1_340_000L);
        var retry = read(request(POST, FEES + "/issue?month=" + december, issueBody, admin));
        assertThat(retry.path("created").asInt()).as("PK15").isZero();
        assertThat(retry.path("existing").asInt()).isEqualTo(8);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE household_id=? OR (campaign_id=? AND amount_due=0)",
                Long.class, homes.get("PK16"), decemberBike)).as("PK16").isZero();
        assertSnapshot(homes.get("PK12"), decemberBike, "70000");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM parking_rentals WHERE household_id=?",
                Long.class, homes.get("PK12"))).as("PK12").isZero();

        var januaryPreview = read(call(GET, FEES + "/preview?month=" + january, admin));
        assertRow(januaryPreview, homes.get("PK4"), 1, 0, "70000", "0", "70000");
        read(request(POST, FEES + "/issue?month=" + january,
                Map.of("confirmationToken", januaryPreview.path("confirmationToken").asText()), admin));
        assertSnapshot(homes.get("PK4"), januaryBike, "70000");
    }

    @Test
    void keepsHistoricalPriceAndSettlesInvoiceAtTheIssuedAmount() throws Exception {
        YearMonth month = YearMonth.of(2026, 12);
        LocalDate cutoff = month.atDay(1);
        long home = household("HISTORY", cutoff.minusMonths(1), null);
        long payer = resident(home, "HISTORY");
        vehicle(home, "HISTORY", MOTORBIKE, cutoff, null);
        long campaign = campaign("MOTORBIKE_PARKING", "OPEN", "81000", cutoff);
        String billSource = "VEH:" + campaign + ":HOUSEHOLD:" + home;
        long oldBill = insert("""
                INSERT INTO bills (apartment_number,bill_type,amount,due_date,description,status,created_at,
                    household_id,campaign_id,obligation,calculation_basis,quantity,unit_price_snapshot,amount_due,source_key)
                VALUES (?,'FIXED_COST',81000,?,'Phí gửi xe máy','UNPAID',CURRENT_TIMESTAMP,
                    ?,?,'MANDATORY','VEHICLE_COUNT',1,81000,81000,?)
                """, prefix + "HISTORY", cutoff.plusMonths(1), home, campaign, billSource);
        String admin = token("ADMIN");
        var preview = read(call(GET, FEES + "/preview?month=" + month, admin));
        assertRow(preview, home, 1, 0, "70000", "0", "70000");
        assertThat(preview.path("households").get(0).path("motorbikeBill").path("amountDue").asLong()).as("PK19").isEqualTo(81000);
        var retry = read(request(POST, FEES + "/issue?month=" + month,
                Map.of("confirmationToken", preview.path("confirmationToken").asText()), admin));
        assertThat(retry.path("existing").asInt()).isEqualTo(1);
        assertSnapshot(home, campaign, "81000");

        String reportUrl = "/api/admin/fee-statistics?householdId=" + home;
        assertThat(read(call(GET, reportUrl, admin)).path("mandatoryDebt").asLong()).isEqualTo(81000);
        String invoices = "/api/admin/invoices";
        var invoice = read(request(POST, invoices, Map.of("householdId", home, "apartmentId", apartments.get(0),
                "billIds", List.of(oldBill), "idempotencyKey", prefix + "-invoice"), admin));
        assertThat(invoice.path("totalAmount").asLong()).isEqualTo(81000);
        String invoicePath = invoices + "/" + invoice.path("id").asText();
        read(request(POST, invoicePath + "/issue", null, admin));
        read(request(POST, "/api/admin/payments", Map.of("invoiceId", invoice.path("id").asText(),
                "payerResidentId", payer, "amount", 81000, "method", "CASH", "channel", "CASH",
                "idempotencyKey", prefix + "-payment"), admin));
        assertThat(read(call(GET, invoicePath, admin)).path("status").asText()).as("PK20").isEqualTo("PAID");
        assertThat(bills.findById(oldBill).orElseThrow().getStatus().name()).isEqualTo("PAID");
        var report = read(call(GET, reportUrl, admin));
        assertThat(report.path("mandatoryDebt").asLong()).isZero();
        assertThat(report.path("verifiedCollected").asLong()).isEqualTo(81000);
        assertThat(report.path("totalReceivable").asLong()).isEqualTo(81000);
        assertSnapshot(home, campaign, "81000");
    }

    private Map<String, Object> campaignRequest(String code, YearMonth month, LocalDate start) {
        return Map.of("feeTypeCode", code, "campaignCode", prefix + code + month, "billingMonth", month.toString(),
                "startsOn", start.toString(), "endsOn", month.atEndOfMonth().toString(), "dueDate", month.atEndOfMonth().toString());
    }

    @Test
    void previewsEmptyMonthAndOmitsHouseholdWithoutVehicles() throws Exception {
        household("EMPTY", BEFORE, null);
        JsonNode result = preview();
        assertThat(result.path("month").asText()).isEqualTo("2019-06");
        assertThat(result.path("cutoffDate").asText()).isEqualTo("2019-06-01");
        assertThat(result.path("businessZone").asText()).isEqualTo("Asia/Ho_Chi_Minh");
        assertThat(result.path("households")).isEmpty();
        assertThat(result.path("summary").path("vehicleCount").asLong()).isZero();
        assertThat(result.path("summary").path("householdCount").asLong()).isZero();
        assertThat(result.path("summary").path("totalAmount").asText()).isEqualTo("0");
    }

    @Test
    void groupsMotorbikesCarsAndMixedHouseholdsAndDoesNotCreateBills() throws Exception {
        long bikeHome = household("BIKES", CUTOFF, null);
        long carHome = household("CARS", BEFORE, null);
        long mixedHome = household("MIX", BEFORE, null);
        household("EMPTY", BEFORE, null);
        park(bikeHome, "1", MOTORBIKE, CUTOFF, null);
        park(carHome, "2", CAR, BEFORE, null);
        park(mixedHome, "3", MOTORBIKE, BEFORE, AFTER);
        park(mixedHome, "4", MOTORBIKE, BEFORE, null);
        park(mixedHome, "5", CAR, BEFORE, null);
        long billsBefore = billCount();
        String admin = token("ADMIN");
        JsonNode result = preview(admin);
        assertThat(preview(admin)).isEqualTo(result);
        assertThat(issue(result, admin).path("rejected").asInt()).isEqualTo(4);
        assertThat(billCount()).isEqualTo(billsBefore);
        assertThat(result.path("issuance").path("enabled").asBoolean(true)).isFalse();
        assertThat(result.path("issuance").path("reason").asText()).contains("tạo hoặc mở đợt thu");
        assertRate(result.path("motorbikeRate"), "MOTORBIKE_PARKING", "70000");
        assertRate(result.path("carRate"), "CAR_PARKING", "1200000");
        assertRow(result, bikeHome, 1, 0, "70000", "0", "70000");
        assertRow(result, carHome, 0, 1, "0", "1200000", "1200000");
        assertRow(result, mixedHome, 2, 1, "140000", "1200000", "1340000");
        JsonNode sum = result.path("summary");
        assertThat(sum.path("householdCount").asLong()).isEqualTo(3);
        assertThat(sum.path("vehicleCount").asLong()).isEqualTo(5);
        assertThat(sum.path("motorbikeCount").asLong()).isEqualTo(3);
        assertThat(sum.path("carCount").asLong()).isEqualTo(2);
        assertThat(sum.path("totalAmount").asText()).isEqualTo("2610000");
    }

    @Test
    void usesHalfOpenIntervalsAndCountsRegistrationOnceRegardlessOfRentalStatus() throws Exception {
        long home = household("MAIN", BEFORE, null);
        long endedHouse = household("ENDED", BEFORE, CUTOFF);
        long futureHouse = household("FUTURE", CUTOFF.plusDays(1), null);
        var historic = vehicle(home, "1", MOTORBIKE, BEFORE, AFTER);
        rent(historic, "ENDED", BEFORE, AFTER);
        rent(historic, "ENDED", CUTOFF, AFTER);
        rent(vehicle(home, "2", CAR, BEFORE, CUTOFF), "ENDED", BEFORE, AFTER);
        rent(vehicle(home, "3", CAR, CUTOFF.plusDays(1), null), "ACTIVE", BEFORE, AFTER);
        rent(vehicle(home, "4", CAR, BEFORE, null), "ENDED", BEFORE, CUTOFF);
        rent(vehicle(home, "5", CAR, BEFORE, null), "ACTIVE", CUTOFF.plusDays(1), AFTER);
        rent(vehicle(home, "6", CAR, BEFORE, null), "CANCELLED", BEFORE, AFTER);
        rent(vehicle(home, "7", CAR, BEFORE, null), "RESERVED", BEFORE, AFTER);
        vehicle(home, "8", CAR, BEFORE, null);
        park(endedHouse, "9", CAR, BEFORE, null);
        park(futureHouse, "10", CAR, BEFORE, null);
        JsonNode result = preview();
        assertRow(result, home, 1, 5, "70000", "6000000", "6070000");
        assertThat(result.path("households")).hasSize(1);
    }

    @Test
    void transferAtCutoffCountsOnlyNewHouseholdAndDeduplicatesOverlappingLegacyPlate() throws Exception {
        long prior = household("PRIOR", BEFORE, null);
        long next = household("NEXT", BEFORE, null);
        vehicle(prior, "MOVE", MOTORBIKE, BEFORE, CUTOFF);
        vehicle(next, "MOVE", MOTORBIKE, CUTOFF, null);
        vehicle(prior, "OLD", CAR, BEFORE, AFTER);
        vehicle(next, "OLD", CAR, CUTOFF, null);
        JsonNode result = preview();
        assertThat(result.path("households")).hasSize(1);
        assertRow(result, next, 1, 1, "70000", "1200000", "1270000");
    }

    @Test
    void blocksRegistrationTransferAcrossAnIssuedCutoffAndPreservesSnapshot() {
        YearMonth month = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMonths(1);
        long home = household("SNAPSHOT", month.minusMonths(1).atDay(1), null);
        var vehicle = vehicle(home, "END", MOTORBIKE, month.minusMonths(1).atDay(1), null);
        long campaign = campaign("MOTORBIKE_PARKING", "OPEN", "70000", month.atDay(1));
        var preview = parkingFees.preview(month);
        assertThat(parkingFees.issue(month, preview.confirmationToken()).created()).isEqualTo(1);

        assertThatThrownBy(() -> registrations.endRegistration(vehicle.id(), month.atDay(1)))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .satisfies(error -> assertThat(((org.springframework.web.server.ResponseStatusException) error)
                        .getStatusCode()).isEqualTo(CONFLICT));
        assertThat(vehicles.findById(vehicle.id()).orElseThrow().getRegisteredUntil()).isNull();
        assertThat(registrations.endRegistration(vehicle.id(), month.atDay(2)).registeredUntil()).isEqualTo(month.atDay(2));
        assertSnapshot(home, campaign, "70000");
    }

    @Test
    void validatesMonthAndRequiresAnActiveAdmin() throws Exception {
        String admin = token("ADMIN");
        String resident = token("USER");
        for (String suffix : List.of("", "?month=", "?month=2019-13", "?month=2019-6", "?month=0999-12")) {
            var response = call(GET, FEES + "/preview" + suffix, admin);
            assertThat(response.getStatusCode()).isEqualTo(BAD_REQUEST);
            assertThat(json.readTree(response.getBody()).path("detail").asText()).contains("YYYY-MM");
        }
        String url = FEES + "/preview?month=" + MONTH;
        assertThat(call(GET, url, null).getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(call(GET, url, resident).getStatusCode()).isEqualTo(FORBIDDEN);
        JsonNode preview = preview(admin);
        assertThat(postIssue(preview, resident).getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(postIssue(preview, null).getStatusCode()).isEqualTo(FORBIDDEN);
        jdbc.update("UPDATE users SET activation=0 WHERE name=?", prefix + "-ADMIN");
        assertThat(call(GET, url, admin).getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(postIssue(preview, admin).getStatusCode()).isEqualTo(FORBIDDEN);
    }

    @Test
    void issuesBothTypesAtFixedPricesEvenWhenLegacyCampaignPricesDiffer() throws Exception {
        long home = household("BILL", BEFORE, null);
        long residentId = resident(home, "BILL");
        park(home, "1", MOTORBIKE, BEFORE, null);
        park(home, "2", CAR, BEFORE, null);
        long bikeCampaign = campaign("MOTORBIKE_PARKING", "OPEN", "81000");
        long carCampaign = campaign("CAR_PARKING", "OPEN", "1300400");
        String admin = token("ADMIN");
        JsonNode before = preview(admin);
        assertRow(before, home, 1, 1, "70000", "1200000", "1270000");
        assertThat(before.path("issuance").path("enabled").asBoolean()).isTrue();
        var first = issue(before, admin);
        assertThat(first.path("created").asInt()).isEqualTo(2);
        assertThat(first.path("existing").asInt()).isZero();
        long bikeBillId = bills.findByCampaignIdAndHouseholdId(bikeCampaign, home).orElseThrow().getId();
        long carBillId = bills.findByCampaignIdAndHouseholdId(carCampaign, home).orElseThrow().getId();
        assertThat(notificationCount(residentId, bikeBillId)).isEqualTo(1);
        assertThat(inAppNotificationCount(residentId, bikeBillId)).isEqualTo(1);
        assertThat(notificationCount(residentId, carBillId)).isEqualTo(1);
        assertThat(inAppNotificationCount(residentId, carBillId)).isEqualTo(1);
        assertThat(issue(before, admin).path("existing").asInt()).isEqualTo(2);
        assertThat(notificationCount(residentId, bikeBillId)).isEqualTo(1);
        assertThat(notificationCount(residentId, carBillId)).isEqualTo(1);
        assertSnapshot(home, bikeCampaign, "70000");
        assertSnapshot(home, carCampaign, "1200000");
        var row = preview(admin).path("households").get(0);
        assertThat(row.path("motorbikeBill").path("amountDue").asText()).isEqualTo("70000");
        assertThat(row.path("carBill").path("status").asText()).isEqualTo("UNPAID");

        park(home, "3", MOTORBIKE, BEFORE, null);
        assertThat(postIssue(before, admin).getStatusCode()).isEqualTo(CONFLICT);
        var changed = issue(preview(admin), admin);
        assertThat(changed.path("created").asInt()).isZero();
        assertThat(changed.path("existing").asInt()).isEqualTo(1);
        assertThat(changed.path("rejected").asInt()).isEqualTo(1);
        assertSnapshot(home, bikeCampaign, "70000");
    }

    @Test
    void concurrentIssuanceCreatesOneBillAndRejectsDraftCampaign() throws Exception {
        long home = household("RACE", BEFORE, null);
        park(home, "1", MOTORBIKE, BEFORE, null);
        park(home, "2", CAR, BEFORE, null);
        campaign("MOTORBIKE_PARKING", "OPEN", "70000");
        long draft = campaign("CAR_PARKING", "DRAFT", "1200000");
        String admin = token("ADMIN");
        var before = preview(admin);
        var barrier = new CyclicBarrier(2);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var actions = List.of(workers.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return issue(before, admin);
            }), workers.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return issue(before, admin);
            }));
            var first = actions.get(0).get(30, TimeUnit.SECONDS);
            var second = actions.get(1).get(30, TimeUnit.SECONDS);
            assertThat(first.path("created").asInt() + second.path("created").asInt()).isEqualTo(1);
            assertThat(first.path("existing").asInt() + second.path("existing").asInt()).isEqualTo(1);
            assertThat(List.of(first.path("rejected").asInt(), second.path("rejected").asInt()))
                    .containsExactly(1, 1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE household_id=?", Long.class, home))
                    .isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE campaign_id=?", Long.class, draft))
                    .isZero();
        } finally {
            workers.shutdownNow();
        }
    }

    private long campaign(String code, String status, String price) {
        return campaign(code, status, price, CUTOFF);
    }

    private long campaign(String code, String status, String price, LocalDate cutoff) {
        return insert("""
                INSERT INTO fee_campaigns (fee_type_code,campaign_code,name,billing_month,starts_on,ends_on,due_date,
                    obligation,calculation_basis,unit_price,status)
                VALUES (?,?,?,?,?,?,?,'MANDATORY','VEHICLE_COUNT',?,?)
                """, code, prefix + code, code, cutoff, cutoff, cutoff.plusMonths(1), cutoff.plusMonths(1),
                new BigDecimal(price), status);
    }

    private void assertSnapshot(long household, long campaign, String amount) {
        var bill = bills.findByCampaignIdAndHouseholdId(campaign, household).orElseThrow();
        assertThat(bill.getQuantity()).isEqualTo(1);
        assertThat(bill.getUnitPriceSnapshot()).isEqualByComparingTo(amount);
        assertThat(bill.getAmountDue()).isEqualByComparingTo(amount);
        assertThat(bill.getSourceKey()).isEqualTo("VEH:" + campaign + ":HOUSEHOLD:" + household);
    }

    private JsonNode issue(JsonNode preview, String token) throws Exception {
        var response = postIssue(preview, token);
        assertThat(response.getStatusCode()).withFailMessage(response.getBody()).isEqualTo(OK);
        return json.readTree(response.getBody());
    }

    private ResponseEntity<String> postIssue(JsonNode preview, String token) {
        var headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        return http.exchange(FEES + "/issue?month=" + MONTH, POST,
                new HttpEntity<>(Map.of("confirmationToken", preview.path("confirmationToken").asText(),
                        "amountDue", "1", "quantity", 999), headers), String.class);
    }

    private JsonNode preview() throws Exception {
        return preview(token("ADMIN"));
    }

    private JsonNode preview(String admin) throws Exception {
        var response = call(GET, FEES + "/preview?month=" + MONTH, admin);
        assertThat(response.getStatusCode()).isEqualTo(OK);
        return json.readTree(response.getBody());
    }

    private ResponseEntity<String> call(HttpMethod method, String url, String token) {
        return request(method, url, null, token);
    }

    private ResponseEntity<String> request(HttpMethod method, String url, Object body, String token) {
        var headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        return http.exchange(url, method, new HttpEntity<>(body, headers), String.class);
    }

    private JsonNode read(ResponseEntity<String> response) throws Exception {
        assertThat(response.getStatusCode().is2xxSuccessful()).withFailMessage(response.getBody()).isTrue();
        return json.readTree(response.getBody());
    }

    private String token(String role) {
        String username = prefix + "-" + role;
        jdbc.update("INSERT INTO users (name,password,role,activation) VALUES (?,?,?,1)", username, "unused-fixture", role);
        return tokenFor(jwt, jdbc, username, "ROLE_" + role);
    }

    private long household(String suffix, LocalDate from, LocalDate until) {
        String code = prefix + suffix;
        long apartment = insert("INSERT INTO apartments (apartment_number, room_number) VALUES (?,'1')", code);
        apartments.add(apartment);
        long household = insert("INSERT INTO households (apartment_id,household_code,start_date,end_date) VALUES (?,?,?,?)",
                apartment, code, from, until);
        households.add(household);
        return household;
    }

    private long resident(long householdId, String suffix) {
        long id = insert("INSERT INTO residents (full_name,email) VALUES (?,?)",
                prefix + " Resident " + suffix, prefix.toLowerCase(Locale.ROOT) + "-" + suffix.toLowerCase(Locale.ROOT) + "@test.local");
        residents.add(id);
        jdbc.update("INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date) "
                        + "VALUES (?,?,'MEMBER',1,1,?)",
                householdId, id, LocalDate.now().minusYears(1));
        return id;
    }

    private long notificationCount(long residentId, long billId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=? AND bill_id=?",
                Long.class, residentId, billId);
    }

    private long inAppNotificationCount(long residentId, long billId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=? AND bill_id=? "
                        + "AND delivery_status='PENDING' AND linkapi='/user/billing'",
                Long.class, residentId, billId);
    }

    private VehicleFixture vehicle(long household, String suffix, VehicleType type, LocalDate from, LocalDate until) {
        long id = insert("""
                INSERT INTO vehicles (household_id,license_plate,vehicle_type,registered_from,registered_until)
                VALUES (?,?,?,?,?)
                """, household, prefix + suffix, type.name(), from, until);
        return new VehicleFixture(id, household, type);
    }

    private void park(long household, String suffix, VehicleType type, LocalDate from, LocalDate until) {
        rent(vehicle(household, suffix, type, from, until), "ACTIVE", from, until);
    }

    private void rent(VehicleFixture vehicle, String status, LocalDate from, LocalDate until) {
        long lot = insert("INSERT INTO parking_lots (lot_code,vehicle_type,status) VALUES (?,?,'AVAILABLE')",
                prefix + "L" + lots.size(), vehicle.type().name());
        lots.add(lot);
        jdbc.update("""
                INSERT INTO parking_rentals (parking_lot_id,vehicle_id,household_id,vehicle_type,starts_on,ends_on,status)
                VALUES (?,?,?,?,?,?,?)
                """, lot, vehicle.id(), vehicle.household(), vehicle.type().name(), from, until, status);
    }

    private long insert(String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    private long billCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bills", Long.class);
    }

    private static void assertRow(JsonNode result, long household, long bikes, long cars, String bikeAmount,
                                  String carAmount, String total) {
        JsonNode row = StreamSupport.stream(result.path("households").spliterator(), false)
                .filter(item -> item.path("householdId").asText().equals(Long.toString(household)))
                .findFirst().orElseThrow();
        assertThat(row.path("householdId").isTextual()).isTrue();
        assertThat(row.path("apartmentId").isTextual()).isTrue();
        assertThat(row.path("motorbikeCount").asLong()).isEqualTo(bikes);
        assertThat(row.path("carCount").asLong()).isEqualTo(cars);
        assertThat(row.path("motorbikeAmount").asText()).isEqualTo(bikeAmount);
        assertThat(row.path("carAmount").asText()).isEqualTo(carAmount);
        assertThat(row.path("totalAmount").asText()).isEqualTo(total);
    }

    private static void assertRate(JsonNode rate, String code, String amount) {
        assertThat(rate.path("feeTypeCode").asText()).isEqualTo(code);
        assertThat(rate.path("unitPrice").isTextual()).isTrue();
        assertThat(rate.path("unitPrice").asText()).isEqualTo(amount);
    }

    private record VehicleFixture(long id, long household, VehicleType type) {}
}

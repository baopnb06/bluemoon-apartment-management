package com.example.demo;

import com.example.demo.service.JwtService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.admin.username=qa-household-bootstrap")
class HouseholdHttpTests {
    private static final String API = "/api/admin/households";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper json;

    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> residents = new ArrayList<>();
    private final List<Long> lots = new ArrayList<>();
    private final List<Long> campaigns = new ArrayList<>();
    private final String prefix = "H" + UUID.randomUUID().toString().substring(0, 7).toUpperCase();

    private long aptA;
    private long aptB;
    private long resA;
    private long resB;
    private long resC;
    private String admin;

    @BeforeEach
    void setUp() {
        aptA = apartment("A1", 1, 75.5);
        aptB = apartment("B1", 2, 82.0);
        resA = resident("Nguyen Van A", "0901000001");
        resB = resident("Tran Thi B", "0901000002");
        resC = resident("Le Van C", "0901000003");
        admin = accountToken("ADMIN");
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM users WHERE name IN (?, ?)", prefix + "-ADMIN", prefix + "-USER");
        List<Long> householdIds = apartments.isEmpty() ? List.of() : jdbc.queryForList(
                "SELECT id FROM households WHERE apartment_id IN ("
                        + String.join(",", apartments.stream().map(String::valueOf).toList()) + ")",
                Long.class);
        if (!householdIds.isEmpty()) {
            String hIn = String.join(",", householdIds.stream().map(String::valueOf).toList());
            jdbc.update("DELETE FROM residence_events WHERE membership_id IN (SELECT id FROM memberships WHERE household_id IN (" + hIn + "))");
            jdbc.update("DELETE FROM utility_charges WHERE household_id IN (" + hIn + ")");
            jdbc.update("DELETE FROM notifications WHERE bill_id IN (SELECT id FROM bills WHERE household_id IN (" + hIn + "))");
            jdbc.update("DELETE FROM bills WHERE household_id IN (" + hIn + ")");
            jdbc.update("DELETE FROM invoices WHERE household_id IN (" + hIn + ")");
            jdbc.update("DELETE FROM parking_rentals WHERE household_id IN (" + hIn + ")");
            jdbc.update("DELETE FROM vehicles WHERE household_id IN (" + hIn + ")");
            jdbc.update("DELETE FROM memberships WHERE household_id IN (" + hIn + ")");
            jdbc.update("DELETE FROM households WHERE id IN (" + hIn + ")");
        }
        for (long campaign : campaigns) {
            jdbc.update("""
                    DELETE FROM notifications WHERE campaign_id = ?
                      OR bill_id IN (SELECT id FROM bills WHERE campaign_id = ?)
                    """, campaign, campaign);
            jdbc.update("DELETE FROM bills WHERE campaign_id = ?", campaign);
            jdbc.update("DELETE FROM fee_campaigns WHERE id = ?", campaign);
        }
        lots.forEach(id -> jdbc.update("DELETE FROM parking_lots WHERE id = ?", id));
        apartments.forEach(id -> jdbc.update("DELETE FROM apartments WHERE id = ?", id));
        for (long resident : residents) {
            jdbc.update("DELETE FROM notifications WHERE resident_id = ?", resident);
            jdbc.update("DELETE FROM residents WHERE id = ?", resident);
        }
    }

    @Test
    void extendsForOneMonthSixMonthsAndIndefinitelyWithRequiredHeadAndSelectedMembers() {
        LocalDate oldEnd = TODAY.plusDays(18);
        long home = finiteHousehold(oldEnd);
        long head = expect(GET, "/" + home, null, OK).path("memberships").get(0).path("id").asLong();
        expect(POST, "/api/admin/residence-events", Map.of(
                "membershipId", Long.toString(head), "eventType", "MOVE_OUT", "effectiveFrom", TODAY.plusDays(1)), CONFLICT);
        long selected = addPeriodMember(home, resB, oldEnd);
        long unselected = addPeriodMember(home, resC, oldEnd);
        var oneMonth = periodRequest(oldEnd.plusMonths(1));
        JsonNode preview = previewPeriod(home, oneMonth);
        assertThat(preview.path("requiredMembers")).hasSize(1);
        assertThat(preview.path("requiredMembers").get(0).path("head").asBoolean()).isTrue();
        assertThat(preview.path("optionalMembers").findValuesAsText("id"))
                .containsExactlyInAnyOrder(Long.toString(selected), Long.toString(unselected));
        expect(PUT, "/" + home, oneMonth, CONFLICT);
        JsonNode extended = confirmPeriod(home, oneMonth, preview, OK, selected);
        assertThat(extended.path("endDate").asText()).as("HH01").isEqualTo(oldEnd.plusMonths(1).toString());
        assertThat(extended.path("memberships").get(0).path("endDate").asText()).as("HH04")
                .isEqualTo(oldEnd.plusMonths(1).toString());
        assertThat(memberEnd(extended, selected).asText()).as("HH05").isEqualTo(oldEnd.plusMonths(1).toString());
        assertThat(memberEnd(extended, unselected).asText()).isEqualTo(oldEnd.toString());

        var sixMonths = periodRequest(oldEnd.plusMonths(7));
        assertThat(confirmPeriod(home, sixMonths, previewPeriod(home, sixMonths), OK, selected)
                .path("endDate").asText()).as("HH02").isEqualTo(oldEnd.plusMonths(7).toString());
        var unlimited = periodRequest(null);
        JsonNode open = confirmPeriod(home, unlimited, previewPeriod(home, unlimited), OK, selected);
        assertThat(open.path("endDate").isNull()).as("HH03").isTrue();
        assertThat(open.path("memberships").get(0).path("endDate").isNull()).isTrue();
        assertThat(memberEnd(open, selected).isNull()).isTrue();
        assertThat(memberEnd(open, unselected).asText()).isEqualTo(oldEnd.toString());
    }

    @Test
    void preservesMovedOutMembersSeparateDatesAndPriorHeadStage() {
        LocalDate oldEnd = TODAY.plusDays(18);
        long home = finiteHousehold(oldEnd);
        long mover = addPeriodMember(home, resB, TODAY.minusDays(1));
        insert("""
                INSERT INTO residence_events (membership_id, event_type, effective_from, recorded_at)
                VALUES (?, 'MOVE_OUT', ?, NOW())
                """, mover, TODAY.minusDays(1));
        long distinct = addPeriodMember(home, resC, oldEnd.minusDays(5));
        long next = addPeriodMember(home, resident("New head", "0901000205"), oldEnd);
        long pendingDeparture = addPeriodMember(home, resident("Pending departure", "0901000206"), oldEnd);
        insert("""
                INSERT INTO residence_events (membership_id, event_type, effective_from, recorded_at)
                VALUES (?, 'MOVE_OUT', ?, NOW())
                """, pendingDeparture, oldEnd);
        JsonNode history = expect(PUT, "/" + home + "/transfer-head", Map.of(
                "newHeadMembershipId", next, "effectiveDate", TODAY.minusDays(2), "keepPreviousHeadAsMember", false), OK);
        var request = periodRequest(oldEnd.plusMonths(1));
        JsonNode preview = previewPeriod(home, request);
        assertThat(preview.path("optionalMembers")).isEmpty();
        confirmPeriod(home, request, preview, CONFLICT, pendingDeparture);
        JsonNode updated = confirmPeriod(home, request, preview, OK);
        assertThat(memberEnd(updated, mover)).as("HH06").isEqualTo(memberEnd(history, mover));
        assertThat(memberEnd(updated, pendingDeparture)).isEqualTo(memberEnd(history, pendingDeparture));
        assertThat(memberEnd(updated, distinct)).as("HH07").isEqualTo(memberEnd(history, distinct));
        assertThat(nodes(updated.path("memberships")).filter(member -> member.path("head").asBoolean()
                && member.path("residentId").asLong() == resA).findFirst().orElseThrow()).as("HH08")
                .isEqualTo(nodes(history.path("memberships")).filter(member -> member.path("head").asBoolean()
                        && member.path("residentId").asLong() == resA).findFirst().orElseThrow());
        assertThat(preview.path("requiredMembers").get(0).path("fullName").asText()).isEqualTo("New head");
        assertThat(updated.path("memberships")).hasSize(history.path("memberships").size());
    }

    @Test
    void rejectsApartmentOverlapAndRollsBackWhenSelectedResidentHasAnotherPrimaryHome() {
        LocalDate oldEnd = TODAY.plusDays(18);
        long home = finiteHousehold(oldEnd);
        long selected = addPeriodMember(home, resB, oldEnd);
        expect(POST, "", createReq(aptA, prefix + "-NEXT", oldEnd.plusDays(3), oldEnd.plusDays(9), resC, true), CREATED);
        var draft = periodRequest(oldEnd.plusMonths(1));
        assertThat(expect(POST, "/" + home + "/period-preview", draft, CONFLICT).path("detail").asText())
                .as("HH09").contains(prefix + "-NEXT", oldEnd.plusDays(3).toString());
        var shortExtension = periodRequest(oldEnd.plusDays(1));
        JsonNode before = expect(GET, "/" + home, null, OK);
        JsonNode preview = previewPeriod(home, shortExtension);
        expect(POST, "", createReq(aptB, prefix + "-PRIMARY", oldEnd, null, resB, true), CREATED);
        shortExtension.put("householdCode", prefix + "-UNCHANGED");
        JsonNode failure = confirmPeriod(home, shortExtension, preview, CONFLICT, selected);
        assertThat(failure.path("detail").asText()).contains(Long.toString(selected), oldEnd.toString(), "nơi ở chính");
        assertThat(expect(GET, "/" + home, null, OK)).as("HH12").isEqualTo(before);
        expect(PUT, "/" + home, updateReq(aptA, prefix + "-EDITED", "0999888777", TODAY.minusDays(20), oldEnd), OK);
        JsonNode metadata = expect(GET, "/" + home, null, OK);
        assertThat(metadata.path("endDate")).as("HH16").isEqualTo(before.path("endDate"));
        assertThat(metadata.path("memberships")).isEqualTo(before.path("memberships"));
        assertThat(metadata.path("householdCode").asText()).isEqualTo(prefix + "-EDITED");
        assertThat(metadata.path("contactPhone").asText()).isEqualTo("0999888777");
    }

    @Test
    void previewsShorteningAndChecksParkingAndStaleMembershipsBeforeSaving() {
        LocalDate oldEnd = TODAY.plusDays(18);
        long home = finiteHousehold(oldEnd);
        long selected = addPeriodMember(home, resB, oldEnd);
        var shorter = periodRequest(TODAY.plusDays(4));
        assertThat(expect(POST, "/" + home + "/period-preview", periodRequest(TODAY.minusDays(20)), BAD_REQUEST)
                .path("detail").asText()).as("HH11").contains("Ngày kết thúc");
        JsonNode preview = previewPeriod(home, shorter);
        assertThat(preview.path("shortening").asBoolean()).isTrue();
        assertThat(preview.path("requiredMembers")).hasSize(2);

        long vehicle = insert("""
                INSERT INTO vehicles (household_id, registered_by_membership_id, license_plate, vehicle_type, registered_from, registered_until)
                VALUES (?, ?, ?, 'MOTORBIKE', ?, ?)
                """, home, selected, prefix + "V1", TODAY.minusDays(5), oldEnd);
        assertThat(confirmPeriod(home, shorter, preview, CONFLICT).path("detail").asText())
                .as("HH15 vehicle").contains("Đăng ký phương tiện #" + vehicle);
        jdbc.update("UPDATE vehicles SET registered_until=? WHERE id=?", TODAY.plusDays(4), vehicle);
        long lot = insert("INSERT INTO parking_lots (lot_code, vehicle_type, status) VALUES (?, 'MOTORBIKE', 'AVAILABLE')",
                prefix + "-LOT");
        lots.add(lot);
        long rental = insert("""
                INSERT INTO parking_rentals (parking_lot_id, vehicle_id, household_id, vehicle_type, starts_on, ends_on, status)
                VALUES (?, ?, ?, 'MOTORBIKE', ?, ?, 'ACTIVE')
                """, lot, vehicle, home, TODAY.minusDays(3), oldEnd);
        assertThat(confirmPeriod(home, shorter, preview, CONFLICT).path("detail").asText())
                .as("HH15 parking").contains("Hợp đồng đỗ xe #" + rental);
        jdbc.update("UPDATE parking_rentals SET ends_on=? WHERE id=?", TODAY.plusDays(4), rental);
        addPeriodMember(home, resC, oldEnd);
        assertThat(confirmPeriod(home, shorter, preview, CONFLICT).path("detail").asText()).contains("xem trước lại");
        JsonNode result = confirmPeriod(home, shorter, previewPeriod(home, shorter), OK);
        assertThat(result.path("endDate").asText()).as("HH10").isEqualTo(TODAY.plusDays(4).toString());
        assertThat(result.path("memberships").findValuesAsText("endDate"))
                .containsExactly(TODAY.plusDays(4).toString(), TODAY.plusDays(4).toString(), TODAY.plusDays(4).toString());
    }

    @Test
    void includesExtendedHomeInRecurringFeesAndPreservesInvoicesAndExistingBills() {
        LocalDate nextPeriod = YearMonth.from(TODAY).plusMonths(1).atDay(1);
        long home = expect(POST, "", createReq(aptA, prefix + "-FINITE", TODAY.withDayOfMonth(1),
                nextPeriod, resA, true), CREATED).path("id").asLong();
        long oldCampaign = serviceCampaign(TODAY.withDayOfMonth(1), "-OLD");
        long nextCampaign = serviceCampaign(nextPeriod, "-NEW");
        String fees = "/api/admin/fee-campaigns/";
        JsonNode oldPreview = expect(GET, fees + oldCampaign + "/preview", null, OK);
        JsonNode issued = expect(POST, fees + oldCampaign + "/issue",
                Map.of("confirmationToken", oldPreview.path("confirmationToken").asText()), OK);
        JsonNode oldBill = nodes(issued.path("results"))
                .filter(row -> row.path("householdId").asLong() == home).findFirst().orElseThrow();
        String billId = oldBill.path("billId").asText();
        String invoices = "/api/admin/invoices";
        JsonNode invoice = expect(POST, invoices,
                Map.of("householdId", home, "apartmentId", aptA, "billIds", List.of(billId),
                        "idempotencyKey", prefix + "-invoice"), OK);
        String invoicePath = invoices + "/" + invoice.path("id").asText();
        JsonNode before = expect(POST, invoicePath + "/issue", null, OK);
        var oldBillRow = jdbc.queryForMap("SELECT * FROM bills WHERE id=?", billId);
        assertThat(expect(GET, fees + nextCampaign + "/preview", null, OK).path("items").findValuesAsText("householdId"))
                .doesNotContain(Long.toString(home));
        var extension = periodRequest(nextPeriod.plusMonths(1));
        extension.put("startDate", TODAY.withDayOfMonth(1));
        confirmPeriod(home, extension, previewPeriod(home, extension), OK);
        assertThat(expect(GET, invoicePath, null, OK)).as("HH13").isEqualTo(before);
        assertThat(jdbc.queryForMap("SELECT * FROM bills WHERE id=?", billId)).isEqualTo(oldBillRow);
        JsonNode nextPreview = expect(GET, fees + nextCampaign + "/preview", null, OK);
        assertThat(nodes(nextPreview.path("items")).filter(item -> item.path("householdId").asLong() == home)
                .findFirst().orElseThrow().path("amountDue").asLong()).as("HH14").isEqualTo(377500);
        expect(POST, fees + nextCampaign + "/issue",
                Map.of("confirmationToken", nextPreview.path("confirmationToken").asText()), OK);
        assertThat(jdbc.queryForObject("SELECT amount_due FROM bills WHERE campaign_id=? AND household_id=?",
                Long.class, nextCampaign, home)).isEqualTo(377500L);
    }

    @Test
    void existingSystemMembershipRemainsInHistoryButIsNotCountedOrEditable() {
        JsonNode created = expect(POST, "", createReq(aptA, prefix + "-SYS", TODAY.minusDays(10), null, resA, true), CREATED);
        long household = created.path("id").asLong();
        jdbc.update("INSERT INTO users(name, password, role, activation, resident_id) VALUES (?, ?, 'ADMIN', 1, ?)",
                "qa-household-bootstrap", "qa-only-placeholder", resB);
        try {
            jdbc.update("""
                    INSERT INTO memberships(household_id, resident_id, relationship_to_head, is_head, is_primary, start_date)
                    VALUES (?, ?, 'Hồ sơ cũ', 0, 0, ?)
                    """, household, resB, TODAY.minusDays(9));
            JsonNode detail = expect(GET, "/" + household, null, OK);
            JsonNode technical = detail.path("memberships").get(1);
            assertThat(technical.path("systemProfile").asBoolean()).isTrue();
            JsonNode summary = expect(GET, "?query=" + prefix + "-SYS", null, OK).path("items").get(0);
            assertThat(summary.path("activeMemberCount").asInt()).isEqualTo(1);
            expect(PUT, "/" + household + "/memberships/" + technical.path("id").asText(),
                    Map.of("relationshipToHead", "Thành viên", "primaryResidence", false,
                            "startDate", TODAY.minusDays(8).toString()), BAD_REQUEST);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM memberships WHERE household_id = ? AND resident_id = ? AND end_date IS NULL",
                    Integer.class, household, resB)).isEqualTo(1);
        } finally {
            jdbc.update("DELETE FROM users WHERE name = 'qa-household-bootstrap'");
        }
    }

    @Test
    void crudSearchFilterAndApartmentIntervalRules() {
        JsonNode created = expect(POST, "", createReq(aptA, prefix + "-01", TODAY.minusDays(10), null, resA, true), CREATED);
        assertThat(created.path("id").isTextual()).isTrue();
        assertThat(created.path("apartmentId").asText()).isEqualTo(Long.toString(aptA));
        assertThat(created.path("status").asText()).isEqualTo("ACTIVE");
        assertThat(created.path("memberships")).hasSize(1);
        assertThat(created.path("memberships").get(0).path("head").asBoolean()).isTrue();
        long h1 = created.path("id").asLong();

        assertThat(expect(GET, "/" + h1, null, OK).path("householdCode").asText()).isEqualTo(prefix + "-01");
        assertThat(expect(GET, "/apartments", null, OK).isArray()).isTrue();
        assertThat(expect(GET, "/residents", null, OK).isArray()).isTrue();

        // Overlapping open household on same apartment -> 409
        expect(POST, "", createReq(aptA, prefix + "-02", TODAY.minusDays(5), null, resB, true), CONFLICT);
        // Duplicate household code on another apartment -> 409
        expect(POST, "", createReq(aptB, prefix + "-01", TODAY, null, resB, true), CONFLICT);

        // Finite adjacent intervals on aptB: [TODAY-20, TODAY) and [TODAY, TODAY+20)
        expect(POST, "", createReq(aptB, prefix + "-HIST", TODAY.minusDays(20), TODAY, resB, false), CREATED);
        // Overlapping finite interval [TODAY-5, TODAY+5) -> 409
        expect(POST, "", createReq(aptB, prefix + "-OVL", TODAY.minusDays(5), TODAY.plusDays(5), resC, false), CONFLICT);
        // Exact adjacent boundary [TODAY, TODAY+20) -> 201
        expect(POST, "", createReq(aptB, prefix + "-ADJ", TODAY, TODAY.plusDays(20), resC, true), CREATED);

        // Update h1 contactPhone & code; reject changing apartmentId -> 409
        var updateBadApt = updateReq(aptB, prefix + "-01", "0999888777", TODAY.minusDays(10), null);
        expect(PUT, "/" + h1, updateBadApt, CONFLICT);
        var updateOk = updateReq(aptA, prefix + "-01A", "+8499 988 8777", TODAY.minusDays(10), null);
        JsonNode updated = expect(PUT, "/" + h1, updateOk, OK);
        assertThat(updated.path("householdCode").asText()).isEqualTo(prefix + "-01A");
        assertThat(updated.path("contactPhone").asText()).isEqualTo("0999888777");

        // Search & filter
        JsonNode byCode = expect(GET, "?query=" + prefix + "-01A&status=ACTIVE", null, OK);
        assertThat(byCode.path("totalElements").asLong()).isEqualTo(1);
        assertThat(byCode.path("items").get(0).path("headFullName").asText()).isEqualTo("Nguyen Van A");

        JsonNode byResident = expect(GET, "?query=Nguyen+Van+A", null, OK);
        assertThat(byResident.path("totalElements").asLong()).isEqualTo(1);

        JsonNode endedSearch = expect(GET, "?apartmentId=" + aptB + "&status=ENDED", null, OK);
        assertThat(endedSearch.path("totalElements").asLong()).isEqualTo(1);
    }

    @Test
    void movesOccupancyThroughEndAndCreateAndGuardsLegacyVacantUpdate() {
        jdbc.update("UPDATE apartments SET status = 'VACANT' WHERE id IN (?, ?)", aptA, aptB);
        long ended = expect(POST, "", createReq(aptA, prefix + "-MOVE-OLD", TODAY.minusDays(10), null, resA, true), CREATED)
                .path("id").asLong();
        assertThat(jdbc.queryForObject("SELECT status FROM apartments WHERE id = ?", String.class, aptA))
                .isEqualTo("OCCUPIED");
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(admin);
        var legacy = http.exchange("/api/admin/apartments/batch-update-status", POST,
                new HttpEntity<>(Map.of("ids", List.of(aptA), "status", "VACANT"), headers), JsonNode.class);
        assertThat(legacy.getStatusCode()).isEqualTo(CONFLICT);

        expect(PUT, "/" + ended + "/end", Map.of("endDate", TODAY), OK);
        expect(POST, "", createReq(aptB, prefix + "-MOVE-NEW", TODAY, null, resA, true), CREATED);
        assertThat(jdbc.queryForObject("SELECT status FROM apartments WHERE id = ?", String.class, aptA))
                .isEqualTo("VACANT");
        assertThat(jdbc.queryForObject("SELECT status FROM apartments WHERE id = ?", String.class, aptB))
                .isEqualTo("OCCUPIED");
        assertThat(jdbc.queryForObject("SELECT end_date FROM memberships WHERE household_id = ?", LocalDate.class, ended))
                .isEqualTo(TODAY);
    }

    @Test
    void membershipRulesPrimaryResidenceAndAtomicHeadTransfer() {
        long h1 = expect(POST, "", createReq(aptA, prefix + "-H1", TODAY.minusDays(30), null, resA, true), CREATED)
                .path("id").asLong();
        long h2 = expect(POST, "", createReq(aptB, prefix + "-H2", TODAY.minusDays(30), null, resC, true), CREATED)
                .path("id").asLong();

        // Member outside household startDate -> 400
        expect(POST, "/" + h1 + "/memberships",
                memberReq(resB, "Vợ/Chồng", false, true, TODAY.minusDays(40), null), BAD_REQUEST);
        // Adding head=true while head already exists -> 409
        expect(POST, "/" + h1 + "/memberships",
                memberReq(resB, "Chủ hộ", true, true, TODAY.minusDays(10), null), CONFLICT);

        // Add resB to h1 as primary member
        JsonNode afterAddB = expect(POST, "/" + h1 + "/memberships",
                memberReq(resB, "Vợ/Chồng", false, true, TODAY.minusDays(10), null), CREATED);
        long memberBId = afterAddB.path("memberships").get(0).path("residentId").asLong() == resB
                ? afterAddB.path("memberships").get(0).path("id").asLong()
                : afterAddB.path("memberships").get(1).path("id").asLong();

        // Same resident resB cannot have overlapping primary residence in h2 -> 409
        expect(POST, "/" + h2 + "/memberships",
                memberReq(resB, "Thành viên", false, true, TODAY.minusDays(5), TODAY.plusDays(10)), CONFLICT);
        // Non-primary residence in h2 is allowed -> 201
        expect(POST, "/" + h2 + "/memberships",
                memberReq(resB, "Ở ghép", false, false, TODAY.minusDays(5), TODAY.plusDays(10)), CREATED);

        // Cannot end head directly via endMember -> 409
        long headAId = nodes(afterAddB.path("memberships"))
                .filter(m -> m.path("head").asBoolean()).findFirst().orElseThrow().path("id").asLong();
        expect(PUT, "/" + h1 + "/memberships/" + headAId + "/end", Map.of("endDate", TODAY), CONFLICT);

        // Atomic transfer head from resA to resB on TODAY
        var transferReq = new LinkedHashMap<String, Object>();
        transferReq.put("newHeadMembershipId", memberBId);
        transferReq.put("effectiveDate", TODAY);
        transferReq.put("newHeadRelationship", "Chủ hộ");
        transferReq.put("keepPreviousHeadAsMember", true);
        transferReq.put("previousHeadRelationship", "Thành viên");
        JsonNode afterTransfer = expect(PUT, "/" + h1 + "/transfer-head", transferReq, OK);

        // History preserved: 4 membership rows (2 closed stages + 2 new stages starting TODAY)
        assertThat(afterTransfer.path("memberships")).hasSize(4);
        long openHeads = nodes(afterTransfer.path("memberships"))
                .filter(m -> m.path("head").asBoolean() && m.path("endDate").isNull()).count();
        assertThat(openHeads).isEqualTo(1);
        long newHeadResident = nodes(afterTransfer.path("memberships"))
                .filter(m -> m.path("head").asBoolean() && m.path("endDate").isNull())
                .findFirst().orElseThrow().path("residentId").asLong();
        assertThat(newHeadResident).isEqualTo(resB);

        // Old head (now regular member) can now end membership on TODAY+5
        long demotedAId = nodes(afterTransfer.path("memberships"))
                .filter(m -> m.path("residentId").asLong() == resA && m.path("endDate").isNull())
                .findFirst().orElseThrow().path("id").asLong();
        JsonNode afterEndA = expect(PUT, "/" + h1 + "/memberships/" + demotedAId + "/end",
                Map.of("endDate", TODAY.plusDays(5)), OK);
        assertThat(nodes(afterEndA.path("memberships"))
                .filter(m -> m.path("id").asLong() == demotedAId)
                .findFirst().orElseThrow().path("endDate").asText()).isEqualTo(TODAY.plusDays(5).toString());
        // Idempotent retry of endMember returns 200
        expect(PUT, "/" + h1 + "/memberships/" + demotedAId + "/end",
                Map.of("endDate", TODAY.plusDays(5)), OK);
    }

    @Test
    void downstreamReferencesBlockInvalidHouseholdOrMemberShrinkage() {
        JsonNode created = expect(POST, "", createReq(aptA, prefix + "-REF", TODAY.minusDays(30), null, resA, true), CREATED);
        long hId = created.path("id").asLong();
        long headId = created.path("memberships").get(0).path("id").asLong();

        // Add non-head member resB
        JsonNode withB = expect(POST, "/" + hId + "/memberships",
                memberReq(resB, "Thành viên", false, true, TODAY.minusDays(20), null), CREATED);
        long memberBId = nodes(withB.path("memberships"))
                .filter(m -> m.path("residentId").asLong() == resB).findFirst().orElseThrow().path("id").asLong();

        // Vehicle registered by memberB with open registered_until blocks ending memberB or household
        long vehicleId = insert("""
                INSERT INTO vehicles (household_id, registered_by_membership_id, license_plate, vehicle_type, registered_from, registered_until)
                VALUES (?, ?, ?, 'MOTORBIKE', ?, NULL)
                """, hId, memberBId, prefix + "V1", TODAY.minusDays(10));
        expect(PUT, "/" + hId + "/memberships/" + memberBId + "/end", Map.of("endDate", TODAY), CONFLICT);
        expect(PUT, "/" + hId + "/end", Map.of("endDate", TODAY), CONFLICT);

        // Close vehicle on TODAY -> memberB can end on TODAY+1? Wait: parking rental also blocks household end!
        jdbc.update("UPDATE vehicles SET registered_until = ? WHERE id = ?", TODAY, vehicleId);
        long lotId = insert("INSERT INTO parking_lots (lot_code, vehicle_type, status) VALUES (?, 'MOTORBIKE', 'AVAILABLE')", prefix + "-L1");
        lots.add(lotId);
        long rentalId = insert("""
                INSERT INTO parking_rentals (parking_lot_id, vehicle_id, household_id, vehicle_type, starts_on, ends_on, status)
                VALUES (?, ?, ?, 'MOTORBIKE', ?, NULL, 'ACTIVE')
                """, lotId, vehicleId, hId, TODAY.minusDays(5));
        expect(PUT, "/" + hId + "/end", Map.of("endDate", TODAY), CONFLICT);

        jdbc.update("UPDATE parking_rentals SET ends_on = ?, status = 'ENDED' WHERE id = ?", TODAY, rentalId);

        // Utility charge in next month blocks ending household on TODAY
        LocalDate nextMonth = TODAY.plusMonths(1).withDayOfMonth(1);
        long utilId = insert("""
                INSERT INTO utility_charges (household_id, fee_type_code, billing_month, reported_amount, received_at)
                VALUES (?, 'ELECTRICITY', ?, 250000, NOW())
                """, hId, nextMonth);
        expect(PUT, "/" + hId + "/end", Map.of("endDate", TODAY), CONFLICT);
        jdbc.update("DELETE FROM utility_charges WHERE id = ?", utilId);

        // Campaign bill in next month blocks ending household on TODAY
        long campaignId = insert("""
                INSERT INTO fee_campaigns (fee_type_code, campaign_code, name, billing_month, starts_on, ends_on, due_date, obligation, calculation_basis, unit_price, status)
                VALUES ('SERVICE', ?, 'Test Campaign', ?, ?, ?, ?, 'MANDATORY', 'AREA', 5000, 'OPEN')
                """, prefix + "-C1", nextMonth, nextMonth, nextMonth.plusDays(15), nextMonth.plusDays(20));
        campaigns.add(campaignId);
        long billId = insert("""
                INSERT INTO bills (apartment_number, bill_type, amount, due_date, status, created_at, household_id, campaign_id, obligation, calculation_basis, area_m2, unit_price_snapshot, amount_due, source_key)
                VALUES (?, 'SERVICE_COST', 377500, ?, 'UNPAID', NOW(), ?, ?, 'MANDATORY', 'AREA', 75.50, 5000, 377500, ?)
                """, prefix + "A1", nextMonth.plusDays(20), hId, campaignId, prefix + "-SRC1");
        expect(PUT, "/" + hId + "/end", Map.of("endDate", TODAY), CONFLICT);
        jdbc.update("DELETE FROM bills WHERE id = ?", billId);

        // Residence event on headId with effective_from = TODAY+2 blocks ending household at TODAY
        long eventId = insert("""
                INSERT INTO residence_events (membership_id, event_type, effective_from, effective_to, recorded_at)
                VALUES (?, 'TEMPORARY_ABSENCE', ?, ?, NOW())
                """, headId, TODAY.plusDays(2), TODAY.plusDays(6));
        expect(PUT, "/" + hId + "/end", Map.of("endDate", TODAY), CONFLICT);
        jdbc.update("DELETE FROM residence_events WHERE id = ?", eventId);

        // Now all downstream references end <= TODAY -> ending household succeeds and closes active memberships!
        JsonNode ended = expect(PUT, "/" + hId + "/end", Map.of("endDate", TODAY), OK);
        assertThat(ended.path("status").asText()).isEqualTo("ENDED");
        assertThat(ended.path("endDate").asText()).isEqualTo(TODAY.toString());
        assertThat(ended.path("memberships")).hasSize(2);
        assertThat(ended.path("memberships").get(0).path("endDate").asText()).isEqualTo(TODAY.toString());
        assertThat(ended.path("memberships").get(1).path("endDate").asText()).isEqualTo(TODAY.toString());
    }

    @Test
    void concurrentApartmentCreateAndPrimaryResidenceSerializeCleanly() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            // Race 1: two concurrent finite households on the SAME apartment aptA
            var req1 = createReq(aptA, prefix + "-R1", TODAY.minusDays(5), TODAY.plusDays(10), resA, true);
            var req2 = createReq(aptA, prefix + "-R2", TODAY, TODAY.plusDays(15), resB, true);
            var gate = new CyclicBarrier(2);
            var f1 = pool.submit(() -> { gate.await(5, TimeUnit.SECONDS); return call(POST, "", req1, admin); });
            var f2 = pool.submit(() -> { gate.await(5, TimeUnit.SECONDS); return call(POST, "", req2, admin); });
            List<HttpStatus> createStatuses = List.of(
                    HttpStatus.valueOf(f1.get(30, TimeUnit.SECONDS).getStatusCode().value()),
                    HttpStatus.valueOf(f2.get(30, TimeUnit.SECONDS).getStatusCode().value()));
            assertThat(createStatuses).containsExactlyInAnyOrder(CREATED, CONFLICT);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM households WHERE apartment_id = ?", Long.class, aptA))
                    .isEqualTo(1L);

            // Race 2: two concurrent finite primary memberships for resC across two households (aptA's winner & new hB)
            long resD = resident("Pham Thi D", "0901000004");
            long hB = expect(POST, "", createReq(aptB, prefix + "-RB", TODAY.minusDays(10), TODAY.plusDays(30), resD, true), CREATED)
                    .path("id").asLong();
            long hA = jdbc.queryForObject("SELECT id FROM households WHERE apartment_id = ?", Long.class, aptA);

            var gate2 = new CyclicBarrier(2);
            var m1 = memberReq(resC, "Thành viên", false, true, TODAY, TODAY.plusDays(5));
            var m2 = memberReq(resC, "Thành viên", false, true, TODAY.plusDays(2), TODAY.plusDays(8));
            var p1 = pool.submit(() -> { gate2.await(5, TimeUnit.SECONDS); return call(POST, "/" + hA + "/memberships", m1, admin); });
            var p2 = pool.submit(() -> { gate2.await(5, TimeUnit.SECONDS); return call(POST, "/" + hB + "/memberships", m2, admin); });
            List<HttpStatus> primaryStatuses = List.of(
                    HttpStatus.valueOf(p1.get(30, TimeUnit.SECONDS).getStatusCode().value()),
                    HttpStatus.valueOf(p2.get(30, TimeUnit.SECONDS).getStatusCode().value()));
            assertThat(primaryStatuses).containsExactlyInAnyOrder(CREATED, CONFLICT);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM memberships WHERE resident_id = ? AND is_primary = 1",
                    Long.class, resC)).isEqualTo(1L);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void enforcesAdminAuthorizationAndValidationErrors() {
        String userToken = accountToken("USER");
        var create = createReq(aptA, prefix + "-SEC", TODAY, null, resA, true);
        for (String token : new String[] {null, "invalid.jwt.token", userToken}) {
            assertThat(call(GET, "", null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(GET, "/1", null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(GET, "/apartments", null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(GET, "/residents", null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(POST, "", create, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(PUT, "/1/end", Map.of("endDate", TODAY), token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(POST, "/1/period-preview", periodRequest(TODAY.plusMonths(1)), token).getStatusCode())
                    .isEqualTo(FORBIDDEN);
        }

        expect(GET, "/" + Long.MAX_VALUE, null, NOT_FOUND);
        expect(POST, "", createReq(aptA, " ", TODAY, null, resA, true), BAD_REQUEST);
        expect(POST, "", createReq(aptA, prefix + "-BADDATE", TODAY, TODAY, resA, true), BAD_REQUEST);
        expect(POST, "", createReq(999999999L, prefix + "-NOAPT", TODAY, null, resA, true), NOT_FOUND);
    }

    private JsonNode expect(HttpMethod method, String path, Object request, HttpStatus expected) {
        var response = call(method, path, request, admin);
        assertThat(response.getStatusCode()).as("%s %s -> %s", method, path, response.getBody()).isEqualTo(expected);
        return response.getBody();
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, Object request, String token) {
        var headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        var response = http.exchange(path.startsWith("/api/") ? path : API + path,
                method, new HttpEntity<>(request, headers), String.class);
        JsonNode body;
        try {
            body = response.getBody() == null ? null : json.readTree(response.getBody());
        } catch (JsonProcessingException ex) {
            body = TextNode.valueOf(response.getBody());
        }
        return new ResponseEntity<>(body, response.getHeaders(), response.getStatusCode());
    }

    private long finiteHousehold(LocalDate end) {
        return expect(POST, "", createReq(aptA, prefix + "-FINITE", TODAY.minusDays(20), end, resA, true), CREATED)
                .path("id").asLong();
    }

    private long addPeriodMember(long home, long resident, LocalDate end) {
        return nodes(expect(POST, "/" + home + "/memberships",
                memberReq(resident, "Thành viên", false, true, TODAY.minusDays(10), end), CREATED).path("memberships"))
                .filter(member -> member.path("residentId").asLong() == resident).findFirst().orElseThrow().path("id").asLong();
    }

    private Map<String, Object> periodRequest(LocalDate end) {
        return updateReq(aptA, prefix + "-FINITE", "0900000000", TODAY.minusDays(20), end);
    }

    private JsonNode previewPeriod(long home, Map<String, Object> request) {
        return expect(POST, "/" + home + "/period-preview", request, OK);
    }

    private JsonNode confirmPeriod(long home, Map<String, Object> request, JsonNode preview, HttpStatus status,
                                  Long... selected) {
        var payload = new LinkedHashMap<>(request);
        payload.put("periodConfirmation", Map.of("revision", preview.path("revision").asText(),
                "extendMemberIds", List.of(selected).stream().map(String::valueOf).toList()));
        return expect(PUT, "/" + home, payload, status);
    }

    private JsonNode memberEnd(JsonNode home, long membershipId) {
        return nodes(home.path("memberships")).filter(member -> member.path("id").asLong() == membershipId)
                .findFirst().orElseThrow().path("endDate");
    }

    private long serviceCampaign(LocalDate month, String suffix) {
        long campaign = insert("""
                INSERT INTO fee_campaigns (fee_type_code, campaign_code, name, billing_month, starts_on, ends_on, due_date,
                    obligation, calculation_basis, unit_price, status)
                VALUES ('SERVICE', ?, 'Test lưu lịch sử', ?, ?, ?, ?, 'MANDATORY', 'AREA', 5000, 'OPEN')
                """, prefix + suffix, month, month, month.plusDays(20), month.plusDays(25));
        campaigns.add(campaign);
        return campaign;
    }

    private static Map<String, Object> createReq(long aptId, String code, LocalDate start, LocalDate end,
                                                 long headResidentId, boolean primary) {
        var req = new LinkedHashMap<String, Object>();
        req.put("apartmentId", aptId);
        req.put("householdCode", code);
        req.put("contactPhone", "0900000000");
        req.put("startDate", start);
        req.put("endDate", end);
        req.put("headResidentId", headResidentId);
        req.put("headRelationshipToHead", "Chủ hộ");
        req.put("headPrimaryResidence", primary);
        return req;
    }

    private static Map<String, Object> updateReq(long aptId, String code, String phone, LocalDate start, LocalDate end) {
        var req = new LinkedHashMap<String, Object>();
        req.put("apartmentId", aptId);
        req.put("householdCode", code);
        req.put("contactPhone", phone);
        req.put("startDate", start);
        req.put("endDate", end);
        return req;
    }

    private static Map<String, Object> memberReq(long residentId, String relation, boolean head,
                                                 boolean primary, LocalDate start, LocalDate end) {
        var req = new LinkedHashMap<String, Object>();
        req.put("residentId", residentId);
        req.put("relationshipToHead", relation);
        req.put("head", head);
        req.put("primaryResidence", primary);
        req.put("startDate", start);
        req.put("endDate", end);
        return req;
    }

    private long apartment(String suffix, int floor, double area) {
        long id = insert("INSERT INTO apartments (apartment_number, room_number, floor, area, status) VALUES (?, '101', ?, ?, 'OCCUPIED')",
                prefix + suffix, floor, area);
        apartments.add(id);
        return id;
    }

    private long resident(String name, String phone) {
        long id = insert("INSERT INTO residents (full_name, phone) VALUES (?, ?)", name, phone);
        residents.add(id);
        return id;
    }

    private long insert(String sql, Object... args) {
        var keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    private String accountToken(String role) {
        String username = prefix + "-" + role;
        jdbc.update("INSERT INTO users (name, password, role, activation) VALUES (?, ?, ?, 1)",
                username, "fixture-not-used-for-login", role);
        return tokenFor(jwt, jdbc, username, "ROLE_" + role);
    }

    private static java.util.stream.Stream<JsonNode> nodes(JsonNode array) {
        return java.util.stream.StreamSupport.stream(array.spliterator(), false);
    }
}

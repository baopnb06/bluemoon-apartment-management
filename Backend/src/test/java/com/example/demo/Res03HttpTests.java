package com.example.demo;

import com.example.demo.service.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Res03HttpTests {
    private static final String API = "/api/admin/residence-events";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private JwtService jwt;

    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> residents = new ArrayList<>();
    private final List<Long> households = new ArrayList<>();
    private final List<String> users = new ArrayList<>();
    private final String prefix = "R3_" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

    @AfterEach
    void cleanup() {
        for (Long hid : households) {
            jdbc.update("DELETE FROM residence_events WHERE membership_id IN (SELECT id FROM memberships WHERE household_id = ?)", hid);
            jdbc.update("DELETE FROM vehicles WHERE household_id = ?", hid);
            jdbc.update("DELETE FROM memberships WHERE household_id = ?", hid);
            jdbc.update("DELETE FROM households WHERE id = ?", hid);
        }
        for (Long aid : apartments) {
            jdbc.update("DELETE FROM apartments WHERE id = ?", aid);
        }
        for (Long rid : residents) {
            jdbc.update("DELETE FROM residents WHERE id = ?", rid);
        }
        for (String u : users) {
            jdbc.update("DELETE FROM users WHERE name = ?", u);
        }
    }

    @Test
    void enforcesAdminAuthorization() {
        ResponseEntity<JsonNode> res = http.exchange(
                API, GET, new HttpEntity<>(authHeaders("USER")), JsonNode.class);
        assertThat(res.getStatusCode()).isEqualTo(FORBIDDEN);
    }

    @Test
    void recordsTemporaryAbsenceRelationshipChangeAndMoveOutAtomically() {
        HttpHeaders admin = authHeaders("ADMIN");
        long aptId = insertApartment(prefix + "-301");
        apartments.add(aptId);
        long hhId = insertHousehold(aptId, prefix + "-HH1");
        households.add(hhId);
        long headId = insertResident(prefix + " Head");
        long memberId = insertResident(prefix + " Member");
        residents.add(headId);
        residents.add(memberId);

        long headMemId = insertMembership(hhId, headId, "Chủ hộ", true, true);
        long memberMemId = insertMembership(hhId, memberId, "Con", false, true);

        // 1. TEMPORARY_ABSENCE without effectiveTo -> 400
        Map<String, Object> badTemp = new LinkedHashMap<>();
        badTemp.put("membershipId", memberMemId);
        badTemp.put("eventType", "TEMPORARY_ABSENCE");
        badTemp.put("effectiveFrom", TODAY.toString());
        ResponseEntity<JsonNode> badTempRes = http.exchange(API, POST, new HttpEntity<>(badTemp, admin), JsonNode.class);
        assertThat(badTempRes.getStatusCode()).isEqualTo(BAD_REQUEST);

        // 2. Valid TEMPORARY_ABSENCE -> 201, is_primary remains true
        Map<String, Object> tempReq = new LinkedHashMap<>(badTemp);
        tempReq.put("effectiveTo", TODAY.plusDays(10).toString());
        tempReq.put("reason", "Công tác");
        tempReq.put("destination", "Đà Nẵng");
        ResponseEntity<JsonNode> tempRes = http.exchange(API, POST, new HttpEntity<>(tempReq, admin), JsonNode.class);
        assertThat(tempRes.getStatusCode()).isEqualTo(CREATED);
        Boolean isPrimary = jdbc.queryForObject("SELECT is_primary FROM memberships WHERE id = ?", Boolean.class, memberMemId);
        assertThat(isPrimary).isTrue();

        // 3. RELATIONSHIP_CHANGE for member -> 201, updates relationship_to_head
        Map<String, Object> relReq = Map.of(
                "membershipId", memberMemId,
                "eventType", "RELATIONSHIP_CHANGE",
                "effectiveFrom", TODAY.toString(),
                "newRelationshipToHead", "Vợ/Chồng"
        );
        ResponseEntity<JsonNode> relRes = http.exchange(API, POST, new HttpEntity<>(relReq, admin), JsonNode.class);
        assertThat(relRes.getStatusCode()).isEqualTo(CREATED);
        String rel = jdbc.queryForObject("SELECT relationship_to_head FROM memberships WHERE id = ?", String.class, memberMemId);
        assertThat(rel).isEqualTo("Vợ/Chồng");

        // 4. MOVE_OUT for head while another member is active -> 409
        Map<String, Object> headOut = Map.of(
                "membershipId", headMemId,
                "eventType", "MOVE_OUT",
                "effectiveFrom", TODAY.toString()
        );
        ResponseEntity<JsonNode> headOutRes = http.exchange(API, POST, new HttpEntity<>(headOut, admin), JsonNode.class);
        assertThat(headOutRes.getStatusCode()).isEqualTo(CONFLICT);

        // 5. MOVE_OUT for member before TEMPORARY_ABSENCE effectiveTo (TODAY+10) -> 409 CONFLICT
        Map<String, Object> earlyOut = Map.of(
                "membershipId", memberMemId,
                "eventType", "MOVE_OUT",
                "effectiveFrom", TODAY.plusDays(1).toString()
        );
        ResponseEntity<JsonNode> earlyOutRes = http.exchange(API, POST, new HttpEntity<>(earlyOut, admin), JsonNode.class);
        assertThat(earlyOutRes.getStatusCode()).isEqualTo(CONFLICT);

        // 6. MOVE_OUT for member on TODAY+10 (boundary of TEMPORARY_ABSENCE) -> 201, sets end_date on membership
        Map<String, Object> memOut = Map.of(
                "membershipId", memberMemId,
                "eventType", "MOVE_OUT",
                "effectiveFrom", TODAY.plusDays(10).toString()
        );
        ResponseEntity<JsonNode> memOutRes = http.exchange(API, POST, new HttpEntity<>(memOut, admin), JsonNode.class);
        assertThat(memOutRes.getStatusCode()).isEqualTo(CREATED);
        LocalDate endDate = jdbc.queryForObject("SELECT end_date FROM memberships WHERE id = ?", LocalDate.class, memberMemId);
        assertThat(endDate).isEqualTo(TODAY.plusDays(10));

        // 7. Filter by householdId & eventType
        ResponseEntity<JsonNode> listRes = http.exchange(
                API + "?householdId=" + hhId + "&eventType=MOVE_OUT", GET, new HttpEntity<>(admin), JsonNode.class);
        assertThat(listRes.getStatusCode()).isEqualTo(OK);
        assertThat(listRes.getBody().get("items")).hasSize(1);
    }

    @Test
    void testsTemporaryStayHouseholdTransferAndDownstreamVehicleBlocking() {
        HttpHeaders admin = authHeaders("ADMIN");
        long apt1 = insertApartment(prefix + "-401");
        long apt2 = insertApartment(prefix + "-402");
        apartments.add(apt1);
        apartments.add(apt2);
        long hh1 = insertHousehold(apt1, prefix + "-HH401");
        long hh2 = insertHousehold(apt2, prefix + "-HH402");
        households.add(hh1);
        households.add(hh2);

        long head1 = insertResident(prefix + " Head1");
        long mover = insertResident(prefix + " Mover");
        long head2 = insertResident(prefix + " Head2");
        residents.addAll(List.of(head1, mover, head2));

        insertMembership(hh1, head1, "Chủ hộ", true, true);
        long moverMem1 = insertMembership(hh1, mover, "Con", false, true);
        insertMembership(hh2, head2, "Chủ hộ", true, true);

        // 1. TEMPORARY_STAY requires effectiveTo and keeps is_primary unchanged
        Map<String, Object> stayReq = Map.of(
                "membershipId", moverMem1,
                "eventType", "TEMPORARY_STAY",
                "effectiveFrom", TODAY.minusDays(3).toString(),
                "effectiveTo", TODAY.toString(),
                "reason", "Đăng ký tạm trú"
        );
        ResponseEntity<JsonNode> stayRes = http.exchange(API, POST, new HttpEntity<>(stayReq, admin), JsonNode.class);
        assertThat(stayRes.getStatusCode()).isEqualTo(CREATED);
        assertThat(jdbc.queryForObject("SELECT is_primary FROM memberships WHERE id = ?", Boolean.class, moverMem1)).isTrue();

        // 2. Active vehicle registered by mover blocks MOVE_OUT on TODAY -> 409 CONFLICT
        jdbc.update("""
                INSERT INTO vehicles (household_id, registered_by_membership_id, license_plate, vehicle_type, registered_from, registered_until)
                VALUES (?, ?, ?, 'MOTORBIKE', ?, NULL)
                """, hh1, moverMem1, prefix.replace("_", "") + "M1", TODAY.minusDays(2));
        Map<String, Object> moveOutReq = Map.of(
                "membershipId", moverMem1,
                "eventType", "MOVE_OUT",
                "effectiveFrom", TODAY.toString(),
                "reason", "Chuyển sang hộ mới"
        );
        ResponseEntity<JsonNode> blockedOut = http.exchange(API, POST, new HttpEntity<>(moveOutReq, admin), JsonNode.class);
        assertThat(blockedOut.getStatusCode()).isEqualTo(CONFLICT);

        // 3. End vehicle on TODAY -> MOVE_OUT succeeds and closes membership on TODAY
        jdbc.update("UPDATE vehicles SET registered_until = ? WHERE registered_by_membership_id = ?", TODAY, moverMem1);
        ResponseEntity<JsonNode> okOut = http.exchange(API, POST, new HttpEntity<>(moveOutReq, admin), JsonNode.class);
        assertThat(okOut.getStatusCode()).isEqualTo(CREATED);
        assertThat(jdbc.queryForObject("SELECT end_date FROM memberships WHERE id = ?", LocalDate.class, moverMem1))
                .isEqualTo(TODAY);

        // 4. Household transfer: overlapping primary membership in hh2 starting TODAY-1 -> 409 CONFLICT
        Map<String, Object> overlapMember = new LinkedHashMap<>();
        overlapMember.put("residentId", mover);
        overlapMember.put("relationshipToHead", "Thành viên");
        overlapMember.put("head", false);
        overlapMember.put("primaryResidence", true);
        overlapMember.put("startDate", TODAY.minusDays(1).toString());
        ResponseEntity<JsonNode> overlapRes = http.exchange(
                "/api/admin/households/" + hh2 + "/memberships", POST, new HttpEntity<>(overlapMember, admin), JsonNode.class);
        assertThat(overlapRes.getStatusCode()).isEqualTo(CONFLICT);

        // 5. Adjacent primary membership in hh2 starting TODAY -> 201 CREATED, then record MOVE_IN
        overlapMember.put("startDate", TODAY.toString());
        ResponseEntity<JsonNode> transferred = http.exchange(
                "/api/admin/households/" + hh2 + "/memberships", POST, new HttpEntity<>(overlapMember, admin), JsonNode.class);
        assertThat(transferred.getStatusCode()).isEqualTo(CREATED);
        long moverMem2 = jdbc.queryForObject(
                "SELECT id FROM memberships WHERE household_id = ? AND resident_id = ?", Long.class, hh2, mover);
        Map<String, Object> moveInReq = Map.of(
                "membershipId", moverMem2,
                "eventType", "MOVE_IN",
                "effectiveFrom", TODAY.toString(),
                "reason", "Chuyển đến từ hộ " + prefix + "-HH401"
        );
        ResponseEntity<JsonNode> moveInRes = http.exchange(API, POST, new HttpEntity<>(moveInReq, admin), JsonNode.class);
        assertThat(moveInRes.getStatusCode()).isEqualTo(CREATED);
    }

    private HttpHeaders authHeaders(String role) {
        String username = prefix + "-" + role.toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 4);
        jdbc.update("INSERT INTO users (name, password, role, activation) VALUES (?, ?, ?, 1)",
                username, "fixture-not-used-for-login", role);
        users.add(username);
        String token = tokenFor(jwt, jdbc, username, "ROLE_" + role);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private long insertApartment(String number) {
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO apartments (apartment_number, room_number, floor, area, status, type) VALUES (?, '301', 3, 80.0, 'OCCUPIED', 'STANDARD')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, number);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    private long insertHousehold(long apartmentId, String code) {
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO households (apartment_id, household_code, start_date) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, apartmentId);
            ps.setString(2, code);
            ps.setObject(3, TODAY.minusDays(5));
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    private long insertResident(String fullName) {
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO residents (full_name, role, status) VALUES (?, 'RESIDENT', 'THUONGTRU')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, fullName);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    private long insertMembership(long householdId, long residentId, String rel, boolean head, boolean primary) {
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date) VALUES (?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, householdId);
            ps.setLong(2, residentId);
            ps.setString(3, rel);
            ps.setBoolean(4, head);
            ps.setBoolean(5, primary);
            ps.setObject(6, TODAY.minusDays(5));
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }
}

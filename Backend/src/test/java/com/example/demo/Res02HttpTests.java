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
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import java.math.BigDecimal;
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
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NO_CONTENT;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Res02HttpTests {
    private static final String APT_API = "/api/admin/apartments";
    private static final String RES_API = "/api/admin/residents";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private JwtService jwt;

    private final List<Long> createdApartments = new ArrayList<>();
    private final List<Long> createdResidents = new ArrayList<>();
    private final List<Long> createdHouseholds = new ArrayList<>();
    private final List<String> createdUsers = new ArrayList<>();
    private final String prefix = "R2" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

    @AfterEach
    void cleanup() {
        for (Long hid : createdHouseholds) {
            jdbc.update("DELETE FROM memberships WHERE household_id = ?", hid);
            jdbc.update("DELETE FROM households WHERE id = ?", hid);
        }
        for (Long aid : createdApartments) {
            jdbc.update("DELETE FROM apartment_rooms WHERE apartment_id = ?", aid);
            jdbc.update("DELETE FROM apartments WHERE id = ?", aid);
        }
        for (Long rid : createdResidents) {
            jdbc.update("DELETE FROM residents WHERE id = ?", rid);
        }
        for (String u : createdUsers) {
            jdbc.update("DELETE FROM users WHERE name = ?", u);
        }
    }

    @Test
    void enforcesAdminAuthorization() {
        ResponseEntity<JsonNode> userRes = http.exchange(
                APT_API, GET, new HttpEntity<>(authHeaders("USER")), JsonNode.class);
        assertThat(userRes.getStatusCode()).isEqualTo(FORBIDDEN);

        ResponseEntity<JsonNode> resUser = http.exchange(
                RES_API, GET, new HttpEntity<>(authHeaders("USER")), JsonNode.class);
        assertThat(resUser.getStatusCode()).isEqualTo(FORBIDDEN);
    }

    @Test
    void validatesBuildingFloorOnCreateUpdateAndBulk() {
        HttpHeaders admin = authHeaders("ADMIN");
        var request = new LinkedHashMap<String, Object>(Map.of("apartmentNumber", prefix + "FLOOR",
                "roomNumber", "2", "floor", 30, "area", 80, "status", "VACANT"));
        var created = http.exchange(APT_API, POST, new HttpEntity<>(request, admin), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long id = created.getBody().path("id").asLong();
        createdApartments.add(id);
        assertThat(created.getBody().path("floor").asInt()).isEqualTo(30);

        for (Object invalid : List.of(31, 0, 29.5, "29.5")) {
            request.put("apartmentNumber", prefix + "INVALID");
            request.put("floor", invalid);
            var createError = http.exchange(APT_API, POST, new HttpEntity<>(request, admin), JsonNode.class);
            assertThat(createError.getStatusCode()).isEqualTo(BAD_REQUEST);
            assertThat(createError.getBody().path("detail").asText()).contains("tầng");
            request.put("apartmentNumber", prefix + "FLOOR");
            var updateError = http.exchange(APT_API + "/" + id, PUT, new HttpEntity<>(request, admin), JsonNode.class);
            assertThat(updateError.getStatusCode()).isEqualTo(BAD_REQUEST);
        }

        assertThat(jdbc.queryForObject("SELECT floor FROM apartments WHERE id = ?", Integer.class, id)).isEqualTo(30);
        String validCode = prefix + "VALID";
        String invalidCode = prefix + "INVALID";
        request.put("apartmentNumber", validCode);
        request.put("floor", "1");
        var invalidRow = new LinkedHashMap<>(request);
        invalidRow.put("apartmentNumber", invalidCode);
        invalidRow.put("floor", "31");
        var bulk = http.exchange("/api/admin/bulk/apartments", POST,
                new HttpEntity<>(Map.of("rows", List.of(request, invalidRow)), admin), JsonNode.class);
        assertThat(bulk.getStatusCode()).isEqualTo(BAD_REQUEST);
        assertThat(bulk.getBody().path("errors").get(0).path("row").asInt()).isEqualTo(2);
        assertThat(bulk.getBody().path("errors").get(0).path("field").asText()).isEqualTo("floor");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM apartments WHERE apartment_number IN (?, ?)",
                Integer.class, validCode, invalidCode)).isZero();
    }

    @Test
    void rejectsInvalidRoomCountsCodesAndConcurrentRoomOverfillAndDeletesAtomically() throws Exception {
        HttpHeaders admin = authHeaders("ADMIN");
        var request = new LinkedHashMap<String, Object>(Map.of("apartmentNumber", prefix + "A",
                "roomNumber", "2", "floor", 1, "area", 100, "status", "VACANT"));
        request.put("roomNumber", "2.5");
        assertThat(http.exchange(APT_API, POST, new HttpEntity<>(request, admin), String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
        request.put("roomNumber", "2");
        request.put("apartmentNumber", "@@@");
        assertThat(http.exchange(APT_API, POST, new HttpEntity<>(request, admin), String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
        request.put("apartmentNumber", prefix + "A");
        var created = http.exchange(APT_API, POST, new HttpEntity<>(request, admin), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long first = created.getBody().path("id").asLong();
        createdApartments.add(first);
        String apartment = APT_API + "/" + first;
        String roomEndpoint = apartment + "/rooms";
        request.put("roomNumber", "2.5");
        assertThat(http.exchange(apartment, PUT, new HttpEntity<>(request, admin), String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
        request.put("roomNumber", "2");
        for (String invalid : List.of("@@@", "A 1")) {
            assertThat(http.exchange(roomEndpoint, POST, new HttpEntity<>(Map.of("roomCode", invalid,
                    "kind", "Phòng ngủ"), admin), String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
        }
        var room = http.exchange(roomEndpoint, POST, new HttpEntity<>(Map.of("roomCode", "A1",
                "kind", "Phòng ngủ", "areaM2", new BigDecimal("30.50")), admin), JsonNode.class);
        assertThat(room.getStatusCode()).isEqualTo(CREATED);
        long roomId = room.getBody().path("rooms").get(0).path("id").asLong();
        for (String invalid : List.of("@@@", "A 1")) {
            assertThat(http.exchange(roomEndpoint + "/" + roomId, PUT, new HttpEntity<>(Map.of("roomCode", invalid,
                    "kind", "Phòng ngủ"), admin), String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
        }
        var pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var ready = new java.util.concurrent.CyclicBarrier(2);
            var results = new ArrayList<java.util.concurrent.Future<org.springframework.http.HttpStatusCode>>();
            for (String code : List.of("B1", "C1")) {
                results.add(pool.submit(() -> {
                    ready.await(10, java.util.concurrent.TimeUnit.SECONDS);
                    return http.exchange(roomEndpoint, POST, new HttpEntity<>(Map.of("roomCode", code,
                            "kind", "Phòng khách", "areaM2", 60), admin), String.class).getStatusCode();
                }));
            }
            assertThat(List.of(results.get(0).get(20, java.util.concurrent.TimeUnit.SECONDS),
                    results.get(1).get(20, java.util.concurrent.TimeUnit.SECONDS))).containsExactlyInAnyOrder(CREATED, CONFLICT);
        } finally {
            pool.shutdownNow();
        }
        request.put("roomNumber", "1");
        assertThat(http.exchange(apartment, PUT, new HttpEntity<>(request, admin), String.class).getStatusCode()).isEqualTo(CONFLICT);
        request.put("roomNumber", "2");
        request.put("area", 80);
        assertThat(http.exchange(apartment, PUT, new HttpEntity<>(request, admin), String.class).getStatusCode()).isEqualTo(CONFLICT);
        assertThat(http.exchange(roomEndpoint + "/" + roomId, PUT, new HttpEntity<>(Map.of("roomCode", "A1",
                "kind", "Phòng ngủ", "areaM2", 50), admin), String.class).getStatusCode()).isEqualTo(CONFLICT);
        request.put("area", 100);
        request.put("apartmentNumber", prefix + "B");
        var second = http.exchange(APT_API, POST, new HttpEntity<>(request, admin), JsonNode.class);
        assertThat(second.getStatusCode()).isEqualTo(CREATED);
        long empty = second.getBody().path("id").asLong();
        createdApartments.add(empty);
        var blocked = http.exchange(APT_API + "/batch-delete", POST,
                new HttpEntity<>(Map.of("ids", List.of(first, empty)), admin), JsonNode.class);
        assertThat(blocked.getStatusCode()).isEqualTo(CONFLICT);
        assertThat(blocked.getBody().path("blocked").get(0).asText()).contains(prefix + "A");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM apartments WHERE id IN (?,?)", Integer.class, first, empty)).isEqualTo(2);
        var batch = new HttpEntity<>(Map.of("ids", List.of(empty, empty)), admin);
        assertThat(http.exchange(APT_API + "/batch-delete", POST, batch, JsonNode.class)
                .getBody().path("deletedCount").asInt()).isEqualTo(1);
    }

    @Test
    void normalizesResidentInputAndRejectsInvalidNamesPhonesAndFractionalYears() {
        HttpHeaders admin = authHeaders("ADMIN");
        for (String name : List.of("111", "1111", "Nguyễn Văn 123", "@@@")) {
            assertThat(http.exchange(RES_API, POST, new HttpEntity<>(Map.of("fullName", name), admin),
                    String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
        }
        for (String phone : List.of("111", "abc123", "-0961234567")) {
            assertThat(http.exchange(RES_API, POST, new HttpEntity<>(Map.of("fullName", "Jean-Pierre", "phone", phone),
                    admin), String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
        }
        assertThat(http.exchange(RES_API, POST, new HttpEntity<>(Map.of("fullName", "Jean-Pierre", "birthYear", 2001.5),
                admin), String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
        var request = Map.of("fullName", " Nguyễn   Văn   An ", "email", " " + prefix + "@EXAMPLE.INVALID ",
                "phone", "+8496 123 4567");
        var created = http.exchange(RES_API, POST, new HttpEntity<>(request, admin), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long id = created.getBody().path("id").asLong();
        createdResidents.add(id);
        assertThat(created.getBody().path("fullName").asText()).isEqualTo("Nguyễn Văn An");
        assertThat(created.getBody().path("phone").asText()).isEqualTo("0961234567");
        assertThat(created.getBody().path("email").asText()).isEqualTo(prefix + "@EXAMPLE.INVALID");
        assertThat(http.exchange(RES_API + "/" + id, PUT, new HttpEntity<>(request, admin),
                JsonNode.class).getStatusCode()).isEqualTo(OK);
        assertThat(http.exchange(RES_API + "/" + id, PUT, new HttpEntity<>(Map.of("fullName", "123"), admin),
                String.class).getStatusCode()).isEqualTo(BAD_REQUEST);
    }

    @Test
    void apartmentAndRoomCrudValidationAndConsistency() {
        HttpHeaders admin = authHeaders("ADMIN");

        Map<String, Object> aptReq = new LinkedHashMap<>();
        aptReq.put("apartmentNumber", prefix + "-101");
        aptReq.put("roomNumber", "101");
        aptReq.put("floor", 1);
        aptReq.put("area", 75.5);
        aptReq.put("status", "OCCUPIED");
        aptReq.put("type", "STANDARD");

        ResponseEntity<JsonNode> created = http.exchange(APT_API, POST, new HttpEntity<>(aptReq, admin), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long aptId = created.getBody().get("id").asLong();
        createdApartments.add(aptId);

        // Duplicate apartmentNumber -> 409
        ResponseEntity<String> dupApt = http.exchange(APT_API, POST, new HttpEntity<>(aptReq, admin), String.class);
        assertThat(dupApt.getStatusCode()).isEqualTo(CONFLICT);

        // Add room
        Map<String, Object> roomReq = Map.of("roomCode", "P01", "kind", "BEDROOM", "areaM2", new BigDecimal("20.50"));
        ResponseEntity<JsonNode> roomAdded = http.exchange(
                APT_API + "/" + aptId + "/rooms", POST, new HttpEntity<>(roomReq, admin), JsonNode.class);
        assertThat(roomAdded.getStatusCode()).isEqualTo(CREATED);
        assertThat(roomAdded.getBody().get("rooms")).hasSize(1);
        long roomId = roomAdded.getBody().get("rooms").get(0).get("id").asLong();

        // Duplicate roomCode in same apartment -> 409
        ResponseEntity<JsonNode> dupRoom = http.exchange(
                APT_API + "/" + aptId + "/rooms", POST, new HttpEntity<>(roomReq, admin), JsonNode.class);
        assertThat(dupRoom.getStatusCode()).isEqualTo(CONFLICT);

        // Cannot delete apartment while it has rooms -> 409
        ResponseEntity<JsonNode> delWithRoom = http.exchange(
                APT_API + "/" + aptId, DELETE, new HttpEntity<>(admin), JsonNode.class);
        assertThat(delWithRoom.getStatusCode()).isEqualTo(CONFLICT);

        // Create active household -> cannot set apartment to VACANT
        long hhId = insertHousehold(aptId, prefix + "-HH1");
        createdHouseholds.add(hhId);

        Map<String, Object> vacantReq = new LinkedHashMap<>(aptReq);
        vacantReq.put("status", "VACANT");
        ResponseEntity<JsonNode> toVacant = http.exchange(
                APT_API + "/" + aptId, PUT, new HttpEntity<>(vacantReq, admin), JsonNode.class);
        assertThat(toVacant.getStatusCode()).isEqualTo(CONFLICT);

        // Delete room works
        ResponseEntity<JsonNode> delRoom = http.exchange(
                APT_API + "/" + aptId + "/rooms/" + roomId, DELETE, new HttpEntity<>(admin), JsonNode.class);
        assertThat(delRoom.getStatusCode()).isEqualTo(OK);
        assertThat(delRoom.getBody().get("rooms")).isEmpty();
    }

    @Test
    void unifiedListAndFilterPreserveUnknownApartmentType() {
        HttpHeaders admin = authHeaders("ADMIN");
        String number = prefix + "-UNKNOWN";
        var request = Map.of("apartmentNumber", number, "roomNumber", "101", "floor", 1,
                "area", 80, "status", "VACANT");
        var created = http.exchange(APT_API, POST, new HttpEntity<>(request, admin), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long id = created.getBody().path("id").asLong();
        createdApartments.add(id);
        assertThat(created.getBody().path("type").isNull()).isTrue();

        var filtered = http.exchange(APT_API + "?query=" + number + "&minArea=75&maxArea=85",
                GET, new HttpEntity<>(admin), JsonNode.class);
        assertThat(filtered.getStatusCode()).isEqualTo(OK);
        assertThat(filtered.getBody().path("items")).singleElement().satisfies(row -> {
            assertThat(row.path("id").asLong()).isEqualTo(id);
            assertThat(row.path("type").isNull()).isTrue();
        });
        assertThat(filtered.getBody().path("statusTotals").path("vacant").asInt()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT type FROM apartments WHERE id = ?", String.class, id)).isNull();
    }

    @Test
    void deletesAnUnreferencedApartmentAndRefreshesFilteredTotals() {
        HttpHeaders admin = authHeaders("ADMIN");
        String number = prefix + "-EMPTY";
        var request = Map.of("apartmentNumber", number, "roomNumber", "1", "floor", 1,
                "area", 80, "status", "VACANT");
        var created = http.exchange(APT_API, POST, new HttpEntity<>(request, admin), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long id = created.getBody().path("id").asLong();
        createdApartments.add(id);

        var deleted = http.exchange(APT_API + "/" + id, DELETE, new HttpEntity<>(admin), String.class);
        assertThat(deleted.getStatusCode()).isEqualTo(NO_CONTENT);
        var filtered = http.exchange(APT_API + "?query=" + number + "&page=2",
                GET, new HttpEntity<>(admin), JsonNode.class);
        assertThat(filtered.getBody().path("page").asInt()).isZero();
        assertThat(filtered.getBody().path("totalElements").asLong()).isZero();
        assertThat(filtered.getBody().path("statusTotals").path("vacant").asLong()).isZero();
    }

    @Test
    void legacyResidentLinkIsPreservedAndExcludedFromCurrentResidence() {
        HttpHeaders admin = authHeaders("ADMIN");
        String number = prefix + "-LEGACY";
        var request = Map.of("apartmentNumber", number, "roomNumber", "1", "floor", 1,
                "area", 80, "status", "VACANT");
        var created = http.exchange(APT_API, POST, new HttpEntity<>(request, admin), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long id = created.getBody().path("id").asLong();
        createdApartments.add(id);
        var resident = http.exchange(RES_API, POST, new HttpEntity<>(Map.of(
                "fullName", "Cư dân dữ liệu cũ", "email", prefix + "@example.invalid"), admin), JsonNode.class);
        assertThat(resident.getStatusCode()).isEqualTo(CREATED);
        long residentId = resident.getBody().path("id").asLong();
        createdResidents.add(residentId);
        jdbc.update("INSERT INTO apartment_residents (apartment_id, resident_id) VALUES (?, ?)", id, residentId);
        jdbc.update("INSERT INTO resident_apartment_numbers (resident_id, apartment_number) VALUES (?, ?)", residentId, number);
        try {
            var detail = http.exchange(APT_API + "/" + id, GET, new HttpEntity<>(admin), JsonNode.class);
            assertThat(detail.getBody().path("activeResidents")).isEmpty();
            assertThat(detail.getBody().path("activeHouseholds")).isEmpty();
            assertThat(detail.getBody().path("hasLegacyResidenceLinks").asBoolean()).isTrue();
            var filtered = http.exchange(RES_API + "?apartmentId=" + id, GET, new HttpEntity<>(admin), JsonNode.class);
            assertThat(filtered.getBody().path("items")).isEmpty();
            var deleted = http.exchange(APT_API + "/" + id, DELETE, new HttpEntity<>(admin), JsonNode.class);
            assertThat(deleted.getStatusCode()).isEqualTo(CONFLICT);
            assertThat(deleted.getBody().path("detail").asText()).contains("liên kết cư dân");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM apartment_residents WHERE apartment_id = ?", Long.class, id))
                    .isEqualTo(1L);
        } finally {
            jdbc.update("DELETE FROM apartment_residents WHERE apartment_id = ?", id);
            jdbc.update("DELETE FROM resident_apartment_numbers WHERE resident_id = ?", residentId);
        }
    }

    @Test
    void residentCrudMembershipLookupAndDeleteProtection() {
        HttpHeaders admin = authHeaders("ADMIN");

        Map<String, Object> resReq = new LinkedHashMap<>();
        resReq.put("fullName", "Nguyễn Văn An");
        resReq.put("email", prefix.toLowerCase() + "@example.com");
        resReq.put("phone", "0901234567");
        resReq.put("birthDate", "1995-05-10");
        resReq.put("birthYear", 1995);
        resReq.put("gender", "MALE");
        resReq.put("status", "THUONGTRU");

        ResponseEntity<JsonNode> created = http.exchange(RES_API, POST, new HttpEntity<>(resReq, admin), JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(CREATED);
        long resId = created.getBody().get("id").asLong();
        createdResidents.add(resId);

        // Duplicate email -> 409 (including case-insensitive variant for AUTH-02 compatibility)
        ResponseEntity<JsonNode> dupEmail = http.exchange(RES_API, POST, new HttpEntity<>(resReq, admin), JsonNode.class);
        assertThat(dupEmail.getStatusCode()).isEqualTo(CONFLICT);

        Map<String, Object> dupUpperEmail = new LinkedHashMap<>(resReq);
        dupUpperEmail.put("email", prefix.toUpperCase() + "@EXAMPLE.COM");
        ResponseEntity<JsonNode> dupEmailCase = http.exchange(RES_API, POST, new HttpEntity<>(dupUpperEmail, admin), JsonNode.class);
        assertThat(dupEmailCase.getStatusCode()).isEqualTo(CONFLICT);

        // Unreferenced resident can be deleted cleanly (no SQL error on V3 tables)
        Map<String, Object> tempResReq = new LinkedHashMap<>(resReq);
        tempResReq.put("fullName", "Trần Thị Hà");
        tempResReq.put("email", prefix.toLowerCase() + "-temp@example.com");
        ResponseEntity<JsonNode> tempCreated = http.exchange(RES_API, POST, new HttpEntity<>(tempResReq, admin), JsonNode.class);
        assertThat(tempCreated.getStatusCode()).isEqualTo(CREATED);
        long tempResId = tempCreated.getBody().get("id").asLong();
        ResponseEntity<Void> delUnreferenced = http.exchange(
                RES_API + "/" + tempResId, DELETE, new HttpEntity<>(admin), Void.class);
        assertThat(delUnreferenced.getStatusCode()).isEqualTo(NO_CONTENT);

        // Mismatched birthDate & birthYear -> 400
        Map<String, Object> badBirth = new LinkedHashMap<>(resReq);
        badBirth.put("email", prefix.toLowerCase() + "2@example.com");
        badBirth.put("birthYear", 1990);
        ResponseEntity<JsonNode> badRes = http.exchange(RES_API, POST, new HttpEntity<>(badBirth, admin), JsonNode.class);
        assertThat(badRes.getStatusCode()).isEqualTo(BAD_REQUEST);

        // Link via household + membership and query by apartmentId
        long aptId = insertApartment(prefix + "-202");
        createdApartments.add(aptId);
        long hhId = insertHousehold(aptId, prefix + "-HH2");
        createdHouseholds.add(hhId);
        insertMembership(hhId, resId);

        ResponseEntity<JsonNode> byApt = http.exchange(
                RES_API + "?apartmentId=" + aptId, GET, new HttpEntity<>(admin), JsonNode.class);
        assertThat(byApt.getStatusCode()).isEqualTo(OK);
        assertThat(byApt.getBody().get("items")).hasSize(1);
        assertThat(byApt.getBody().get("items").get(0).get("id").asLong()).isEqualTo(resId);

        // Cannot hard-delete resident with membership -> 409
        ResponseEntity<JsonNode> delProtected = http.exchange(
                RES_API + "/" + resId, DELETE, new HttpEntity<>(admin), JsonNode.class);
        assertThat(delProtected.getStatusCode()).isEqualTo(CONFLICT);
    }

    private HttpHeaders authHeaders(String role) {
        String username = prefix + "-" + role.toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 4);
        jdbc.update("INSERT INTO users (name, password, role, activation) VALUES (?, ?, ?, 1)",
                username, "fixture-not-used-for-login", role);
        createdUsers.add(username);
        String token = tokenFor(jwt, jdbc, username, "ROLE_" + role);
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private long insertApartment(String number) {
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO apartments (apartment_number, room_number, floor, area, status, type) VALUES (?, '202', 2, 80.0, 'OCCUPIED', 'STANDARD')",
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
            ps.setObject(3, TODAY);
            return ps;
        }, kh);
        return kh.getKey().longValue();
    }

    private void insertMembership(long householdId, long residentId) {
        jdbc.update(
                "INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date) VALUES (?, ?, 'Chủ hộ', 1, 1, ?)",
                householdId, residentId, TODAY);
    }
}

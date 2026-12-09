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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VehicleHttpTests {
    private static final String API = "/api/admin/vehicles";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper json;

    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> households = new ArrayList<>();
    private final List<Long> residents = new ArrayList<>();
    private final String prefix = "T" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    private long home;
    private long otherHome;
    private long member;
    private long otherMember;
    private long lot;
    private String admin;

    @BeforeEach
    void setUp() {
        home = household("A", TODAY.minusYears(1), null);
        otherHome = household("B", TODAY.minusYears(1), TODAY.plusDays(30));
        member = membership(home, TODAY.minusMonths(1), TODAY.plusDays(10));
        otherMember = membership(otherHome, TODAY.minusMonths(1), TODAY.plusDays(20));
        admin = accountToken("ADMIN");
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM users WHERE name IN (?, ?)", prefix + "-ADMIN", prefix + "-USER");
        for (long house : households) {
            jdbc.update("DELETE FROM parking_rentals WHERE household_id = ?", house);
            jdbc.update("DELETE FROM vehicles WHERE household_id = ?", house);
            jdbc.update("DELETE FROM memberships WHERE household_id = ?", house);
            jdbc.update("DELETE FROM households WHERE id = ?", house);
        }
        if (lot != 0) jdbc.update("DELETE FROM parking_lots WHERE id = ?", lot);
        apartments.forEach(id -> jdbc.update("DELETE FROM apartments WHERE id = ?", id));
        residents.forEach(id -> jdbc.update("DELETE FROM residents WHERE id = ?", id));
    }

    @Test
    void adminCanNormalizeSearchFilterAndReadStatusBoundaries() {
        var active = registration(prefix.toLowerCase() + "-a. 01", home, TODAY, TODAY.plusDays(5));
        active.put("registeredByMembershipId", member);
        JsonNode created = expect(POST, "", active, CREATED);
        assertThat(created.path("licensePlate").asText()).isEqualTo(prefix + "A01");
        assertThat(created.path("status").asText()).isEqualTo("ACTIVE");
        assertThat(created.path("householdId").asText()).isEqualTo(Long.toString(home));
        assertThat(created.path("id").isTextual()).isTrue();
        assertThat(created.has("openLicensePlate")).isFalse();
        long id = created.path("id").asLong();
        assertThat(expect(GET, "/" + id, null, OK)).isEqualTo(created);
        assertThat(expect(GET, "/households/" + home + "/memberships", null, OK).get(0).path("id").asLong())
                .isEqualTo(member);
        assertThat(expect(GET, "/households", null, OK).isArray()).isTrue();
        assertThat(expect(GET, "/households/9223372036854775807/memberships", null, NOT_FOUND)).isNotNull();

        expect(POST, "", registration(prefix + "A02", home, TODAY.plusDays(1), null), CREATED);
        var ended = registration(prefix + "A03", otherHome, TODAY.minusDays(10), TODAY);
        ended.put("vehicleType", "MOTORBIKE");
        expect(POST, "", ended, CREATED);
        assertThat(expect(GET, "?licensePlate=" + prefix.toLowerCase() + "-a&vehicleType=CAR&householdId=" + home
                + "&status=ACTIVE", null, OK).path("items").get(0)).isEqualTo(created);
        assertThat(expect(GET, "?licensePlate=" + prefix + "&status=SCHEDULED", null, OK)
                .path("items").get(0).path("licensePlate").asText()).endsWith("A02");
        assertThat(expect(GET, "?licensePlate=" + prefix + "&status=ENDED&vehicleType=MOTORBIKE", null, OK)
                .path("totalElements").asLong()).isEqualTo(1);
        assertThat(expect(GET, "?licensePlate=" + prefix + "&size=1&page=1", null, OK)
                .path("totalPages").asInt()).isEqualTo(3);
        expect(GET, "?status=UNKNOWN", null, BAD_REQUEST);
        expect(GET, "?size=101", null, BAD_REQUEST);
    }

    @Test
    void invalidRequestsLeaveNoRegistration() {
        var request = registration("12@ABC", home, TODAY, null);
        expect(POST, "", request, BAD_REQUEST);
        request.put("licensePlate", "1-2");
        expect(POST, "", request, BAD_REQUEST);
        request.put("licensePlate", "A".repeat(21));
        expect(POST, "", request, BAD_REQUEST);
        request.put("licensePlate", prefix);
        request.put("vehicleType", "TRUCK");
        expect(POST, "", request, BAD_REQUEST);
        request.put("vehicleType", 0);
        expect(POST, "", request, BAD_REQUEST);
        request.put("vehicleType", "CAR");
        request.put("registeredFrom", "2026-02-30");
        expect(POST, "", request, BAD_REQUEST);
        request.put("registeredFrom", TODAY);
        request.put("registeredUntil", TODAY);
        expect(POST, "", request, BAD_REQUEST);
        request.put("registeredUntil", null);
        request.put("householdId", 1.25);
        expect(POST, "", request, BAD_REQUEST);
        request.put("householdId", "9999999999999999999");
        expect(POST, "", request, BAD_REQUEST);
        request.put("householdId", Long.MAX_VALUE);
        expect(POST, "", request, NOT_FOUND);
        request.put("householdId", otherHome);
        expect(POST, "", request, BAD_REQUEST);
        request.put("householdId", home);
        request.put("registeredFrom", TODAY.minusYears(2));
        expect(POST, "", request, BAD_REQUEST);
        request.put("registeredFrom", TODAY);
        request.put("registeredByMembershipId", Long.MAX_VALUE);
        expect(POST, "", request, NOT_FOUND);
        request.put("registeredUntil", TODAY.plusDays(1));
        request.put("registeredByMembershipId", otherMember);
        expect(POST, "", request, BAD_REQUEST);
        request.put("registeredByMembershipId", member);
        request.put("registeredFrom", TODAY.minusMonths(2));
        expect(POST, "", request, BAD_REQUEST);
        request.put("registeredFrom", TODAY);
        request.put("registeredUntil", TODAY.plusDays(11));
        expect(POST, "", request, BAD_REQUEST);
        assertThat(count(prefix)).isZero();
    }

    @Test
    void acceptsAdjacentIntervalsAndRejectsFiniteAndOpenOverlapAcrossHouseholds() {
        expect(POST, "", registration(prefix, home, TODAY, TODAY.plusDays(5)), CREATED);
        expect(POST, "", registration(prefix, home, TODAY, TODAY.plusDays(2)), CONFLICT);
        expect(POST, "", registration(prefix, home, TODAY.plusDays(5), TODAY.plusDays(10)), CREATED);
        expect(POST, "", registration(prefix, otherHome, TODAY.plusDays(1), TODAY.plusDays(6)), CONFLICT);
        expect(POST, "", registration(prefix, home, TODAY.plusDays(10), null), CREATED);
        expect(POST, "", registration(prefix, home, TODAY.plusDays(11), null), CONFLICT);
        expect(POST, "", registration(prefix, home, TODAY.plusDays(11), TODAY.plusDays(12)), CONFLICT);
        assertThat(count(prefix)).isEqualTo(3);
    }

    @Test
    void concurrentFiniteRequestsOnAnEmptyPlateCannotOverlapAcrossHouseholds() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        try {
            for (int i = 0; i < 8; i++) {
                String plate = prefix + i;
                var first = registration(plate, home, TODAY.plusDays(1), TODAY.plusDays(8));
                var second = registration(plate, otherHome, TODAY.plusDays(3), TODAY.plusDays(9));
                var responses = race(pool, first, second);
                assertThat(responses).extracting(response -> response.getStatusCode().value())
                        .containsExactlyInAnyOrder(201, 409);
                assertThat(responses.stream().filter(response -> response.getStatusCode() == CONFLICT)
                        .findFirst().orElseThrow().getBody().path("detail").asText()).contains("chồng lấn");
                assertThat(count(plate)).isEqualTo(1);
            }
            String plate = prefix + "ADJ";
            assertThat(race(pool, registration(plate, home, TODAY.plusDays(1), TODAY.plusDays(3)),
                    registration(plate, otherHome, TODAY.plusDays(3), TODAY.plusDays(5))))
                    .extracting(response -> response.getStatusCode().value())
                    .containsExactlyInAnyOrder(201, 201);
            assertThat(count(plate)).isEqualTo(2);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void changesOnlyFutureRegistrantAndPreservesEndedHistory() {
        var planned = registration(prefix + "PLAN", home, TODAY.plusDays(1), TODAY.plusDays(10));
        long plannedId = expect(POST, "", planned, CREATED).path("id").asLong();
        planned.put("registeredByMembershipId", member);
        assertThat(expect(PUT, "/" + plannedId, planned, OK).path("registeredByMembershipId").asLong()).isEqualTo(member);
        planned.put("licensePlate", prefix + "OTHER");
        expect(PUT, "/" + plannedId, planned, CONFLICT);
        planned.put("licensePlate", prefix + "PLAN");
        planned.put("vehicleType", "MOTORBIKE");
        expect(PUT, "/" + plannedId, planned, CONFLICT);
        planned.put("vehicleType", "CAR");
        planned.put("householdId", otherHome);
        expect(PUT, "/" + plannedId, planned, CONFLICT);
        planned.put("householdId", home);
        planned.put("registeredFrom", TODAY.plusDays(2));
        expect(PUT, "/" + plannedId, planned, CONFLICT);
        planned.put("registeredFrom", TODAY.plusDays(1));
        planned.put("registeredUntil", TODAY.plusDays(9));
        expect(PUT, "/" + plannedId, planned, CONFLICT);

        var active = registration(prefix, home, TODAY.minusDays(3), null);
        long activeId = expect(POST, "", active, CREATED).path("id").asLong();
        active.put("registeredByMembershipId", member);
        expect(PUT, "/" + activeId, active, CONFLICT);
        String endPath = "/" + activeId + "/end-registration";
        expect(PUT, endPath, Map.of("registeredUntil", TODAY.minusDays(1)), BAD_REQUEST);
        JsonNode ended = expect(PUT, endPath, Map.of("registeredUntil", TODAY), OK);
        assertThat(ended.path("status").asText()).isEqualTo("ENDED");
        assertThat(expect(PUT, endPath, Map.of("registeredUntil", TODAY), OK)).isEqualTo(ended);
        expect(PUT, endPath, Map.of("registeredUntil", TODAY.plusDays(1)), CONFLICT);
        expect(POST, "", registration(prefix, otherHome, TODAY, TODAY.plusDays(2)), CREATED);
        assertThat(expect(GET, "/" + activeId, null, OK)).isEqualTo(ended);
        assertThat(count(prefix)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT open_license_plate IS NULL FROM vehicles WHERE id=?", Boolean.class, activeId))
                .isTrue();
    }

    @Test
    void endingChecksActiveReservedAndHistoricalParkingBoundaries() {
        long id = expect(POST, "", registration(prefix, home, TODAY.minusDays(10), null), CREATED)
                .path("id").asLong();
        lot = insert("INSERT INTO parking_lots (lot_code, vehicle_type, status) VALUES (?, 'CAR', 'AVAILABLE')", prefix);
        long rental = insert("""
                INSERT INTO parking_rentals (parking_lot_id,vehicle_id,household_id,vehicle_type,starts_on,status)
                VALUES (?, ?, ?, 'CAR', ?, 'ACTIVE')
                """, lot, id, home, TODAY.minusDays(5));
        String path = "/" + id + "/end-registration";
        expect(PUT, path, Map.of("registeredUntil", TODAY), CONFLICT);
        assertThat(expect(GET, "/" + id, null, OK).path("registeredUntil").isNull()).isTrue();
        jdbc.update("UPDATE parking_rentals SET starts_on=?, ends_on=?, status='RESERVED' WHERE id=?",
                TODAY.plusDays(1), TODAY.plusDays(4), rental);
        expect(PUT, path, Map.of("registeredUntil", TODAY), CONFLICT);
        jdbc.update("UPDATE parking_rentals SET status='CANCELLED' WHERE id=?", rental);
        jdbc.update("""
                INSERT INTO parking_rentals (parking_lot_id,vehicle_id,household_id,vehicle_type,starts_on,ends_on,status)
                VALUES (?, ?, ?, 'CAR', ?, ?, 'ENDED')
                """, lot, id, home, TODAY.minusDays(5), TODAY);
        expect(PUT, path, Map.of("registeredUntil", TODAY), OK);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM parking_rentals WHERE vehicle_id=?", Long.class, id))
                .isEqualTo(2);
    }

    @Test
    void requiresAdminOnReadsWritesAndLookupsAndReturnsMissingVehicle() {
        String user = accountToken("USER");
        var request = registration(prefix, home, TODAY, null);
        for (String token : new String[] {null, "invalid", user}) {
            assertThat(call(GET, "", null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(GET, "/1", null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(GET, "/households", null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(GET, "/households/" + home + "/memberships", null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(POST, "", request, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(PUT, "/1", request, token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(PUT, "/1/end-registration", Map.of("registeredUntil", TODAY), token).getStatusCode())
                    .isEqualTo(FORBIDDEN);
        }
        expect(GET, "/" + Long.MAX_VALUE, null, NOT_FOUND);
        expect(PUT, "/" + Long.MAX_VALUE, request, NOT_FOUND);
        expect(PUT, "/" + Long.MAX_VALUE + "/end-registration", Map.of("registeredUntil", TODAY), NOT_FOUND);
        HttpHeaders cors = new HttpHeaders();
        cors.setOrigin("http://localhost:3000");
        cors.setAccessControlRequestMethod(PUT);
        cors.setAccessControlRequestHeaders(List.of("authorization", "content-type"));
        var preflight = http.exchange(API + "/1/end-registration", HttpMethod.OPTIONS, new HttpEntity<>(cors), String.class);
        assertThat(preflight.getStatusCode()).isEqualTo(OK);
        assertThat(preflight.getHeaders().getAccessControlAllowMethods()).contains(PUT);
        assertThat(count(prefix)).isZero();
    }

    private List<ResponseEntity<JsonNode>> race(ExecutorService pool, Map<String, Object> first,
                                                Map<String, Object> second) throws Exception {
        var gate = new CyclicBarrier(2);
        var left = pool.submit(() -> {
            gate.await(5, TimeUnit.SECONDS);
            return call(POST, "", first, admin);
        });
        var right = pool.submit(() -> {
            gate.await(5, TimeUnit.SECONDS);
            return call(POST, "", second, admin);
        });
        return List.of(left.get(30, TimeUnit.SECONDS), right.get(30, TimeUnit.SECONDS));
    }

    private JsonNode expect(HttpMethod method, String path, Object request, HttpStatus status) {
        var response = call(method, path, request, admin);
        assertThat(response.getStatusCode()).as("%s %s: %s", method, path, response.getBody()).isEqualTo(status);
        return response.getBody();
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String path, Object request, String token) {
        var headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        var response = http.exchange(API + path, method, new HttpEntity<>(request, headers), String.class);
        JsonNode body;
        try {
            body = response.getBody() == null ? null : json.readTree(response.getBody());
        } catch (JsonProcessingException error) {
            body = TextNode.valueOf(response.getBody());
        }
        return new ResponseEntity<>(body, response.getHeaders(), response.getStatusCode());
    }

    private static Map<String, Object> registration(String plate, long house, LocalDate start, LocalDate end) {
        var request = new LinkedHashMap<String, Object>();
        request.put("licensePlate", plate);
        request.put("householdId", house);
        request.put("vehicleType", "CAR");
        request.put("registeredFrom", start);
        request.put("registeredUntil", end);
        return request;
    }

    private long count(String plate) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM vehicles WHERE license_plate = ?", Long.class, plate);
    }

    private long household(String suffix, LocalDate start, LocalDate end) {
        long apartment = insert("INSERT INTO apartments (apartment_number,room_number) VALUES (?,'1')", prefix + suffix);
        apartments.add(apartment);
        long household = insert("INSERT INTO households (apartment_id,household_code,start_date,end_date) VALUES (?,?,?,?)",
                apartment, prefix + suffix, start, end);
        households.add(household);
        return household;
    }

    private long membership(long house, LocalDate start, LocalDate end) {
        long resident = insert("INSERT INTO residents (full_name) VALUES ('Vehicle test resident')");
        residents.add(resident);
        return insert("""
                INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date,end_date)
                VALUES (?,?,'SELF',1,1,?,?)
                """, house, resident, start, end);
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
}

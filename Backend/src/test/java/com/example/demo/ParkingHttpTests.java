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
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.OPTIONS;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ParkingHttpTests {
    private static final String LOTS = "/api/admin/parking-lots";
    private static final String RENTALS = "/api/admin/parking-rentals";
    private static final String VEHICLES = "/api/admin/vehicles";
    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

    @Autowired private TestRestTemplate http;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper json;

    private final String prefix = "P" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    private final List<Long> households = new ArrayList<>();
    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> residents = new ArrayList<>();
    private final List<Long> lots = new ArrayList<>();
    private long home;
    private long otherHome;
    private long car;
    private long otherCar;
    private String admin;

    @BeforeEach
    void setup() {
        home = household("H1", null);
        otherHome = household("H2", null);
        car = vehicle(home, "V1", "CAR", TODAY.minusDays(20), null, null);
        otherCar = vehicle(otherHome, "V2", "CAR", TODAY.minusDays(20), null, null);
        admin = accountToken("ADMIN");
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM users WHERE name IN (?, ?)", prefix + "-ADMIN", prefix + "-USER");
        for (long id : households) {
            jdbc.update("DELETE FROM parking_rentals WHERE household_id=?", id);
            jdbc.update("DELETE FROM vehicles WHERE household_id=?", id);
            jdbc.update("DELETE FROM memberships WHERE household_id=?", id);
            jdbc.update("DELETE FROM households WHERE id=?", id);
        }
        lots.forEach(id -> jdbc.update("DELETE FROM parking_lots WHERE id=?", id));
        apartments.forEach(id -> jdbc.update("DELETE FROM apartments WHERE id=?", id));
        residents.forEach(id -> jdbc.update("DELETE FROM residents WHERE id=?", id));
    }

    @Test
    void managesLotsAndPreservesIdentityAfterHistory() {
        long lot = createLot("A", "CAR", "AVAILABLE");
        var detail = expect(GET, LOTS + "/" + lot, null, OK);
        assertThat(detail.path("id").isTextual()).isTrue();
        assertThat(detail.path("lotCode").asText()).isEqualTo(prefix + "A");
        expect(POST, LOTS, lotData(prefix.toLowerCase() + "a", "CAR", "AVAILABLE", "B2"), CONFLICT);
        expect(POST, LOTS, lotData("A".repeat(51), "CAR", "AVAILABLE", "B2"), BAD_REQUEST);
        expect(POST, LOTS, lotData(prefix, "BUS", "AVAILABLE", "B2"), BAD_REQUEST);
        expect(POST, LOTS, lotData(prefix, "CAR", "OCCUPIED", "B2"), BAD_REQUEST);
        expect(POST, LOTS, lotData(prefix, "CAR", "AVAILABLE", "A".repeat(101)), BAD_REQUEST);
        expect(PUT, LOTS + "/" + lot, lotData(prefix + "B", "MOTORBIKE", "OUT_OF_SERVICE", "B2"), OK);
        var listed = expect(GET, LOTS + "?q=" + prefix.toLowerCase()
                + "&vehicleType=MOTORBIKE&status=OUT_OF_SERVICE&size=1", null, OK);
        assertThat(listed.path("totalElements").asInt()).isEqualTo(1);
        assertThat(listed.path("items").get(0).path("lotCode").asText()).isEqualTo(prefix + "B");
        expect(PUT, LOTS + "/" + lot, lotData(prefix + "B", "CAR", "AVAILABLE", "B3"), OK);
        long rental = reserve(lot, car, home, TODAY.plusDays(1), TODAY.plusDays(3));
        expect(PUT, LOTS + "/" + lot, lotData(prefix + "B", "CAR", "OUT_OF_SERVICE", "B3"), CONFLICT);
        expect(PUT, RENTALS + "/" + rental + "/cancel", null, OK);
        expect(PUT, LOTS + "/" + lot, lotData(prefix + "B", "MOTORBIKE", "AVAILABLE", "B3"), CONFLICT);
        expect(PUT, LOTS + "/" + lot, lotData(prefix + "C", "CAR", "AVAILABLE", "B3"), CONFLICT);
        expect(PUT, LOTS + "/" + lot, lotData(prefix + "B", "CAR", "OUT_OF_SERVICE", "B4"), OK);
        assertThat(expect(GET, RENTALS + "/" + rental, null, OK).path("lotCode").asText()).isEqualTo(prefix + "B");
        expect(GET, LOTS + "/" + Long.MAX_VALUE, null, NOT_FOUND);
        expect(GET, LOTS + "?page=-1", null, BAD_REQUEST);
    }

    @Test
    void validatesRentalReferencesTypeAndEverySourceInterval() {
        long lot = createLot("A", "CAR", "AVAILABLE");
        long disabled = createLot("D", "CAR", "OUT_OF_SERVICE");
        long motorcycleLot = createLot("M", "MOTORBIKE", "AVAILABLE");
        expect(POST, RENTALS, rentalData(lot, car, otherHome, TODAY, null), BAD_REQUEST);
        expect(POST, RENTALS, rentalData(lot, Long.MAX_VALUE, home, TODAY, null), NOT_FOUND);
        expect(POST, RENTALS, rentalData(Long.MAX_VALUE, car, home, TODAY, null), NOT_FOUND);
        expect(POST, RENTALS, rentalData(disabled, car, home, TODAY, null), CONFLICT);
        expect(POST, RENTALS, rentalData(motorcycleLot, car, home, TODAY, null), BAD_REQUEST);
        expect(POST, RENTALS, rentalData(lot, car, home, TODAY.minusDays(1), null), BAD_REQUEST);
        expect(POST, RENTALS, rentalData(lot, car, home, TODAY, TODAY), BAD_REQUEST);
        var malformed = rentalData(lot, car, home, TODAY, null);
        malformed.put("vehicleId", 1.25);
        expect(POST, RENTALS, malformed, BAD_REQUEST);
        malformed.put("vehicleId", car);
        malformed.put("startsOn", "2026-02-30");
        expect(POST, RENTALS, malformed, BAD_REQUEST);

        long finite = vehicle(home, "F", "CAR", TODAY.plusDays(1), TODAY.plusDays(10), null);
        expect(POST, RENTALS, rentalData(lot, finite, home, TODAY, TODAY.plusDays(5)), CONFLICT);
        expect(POST, RENTALS, rentalData(lot, finite, home, TODAY.plusDays(1), null), CONFLICT);
        expect(POST, RENTALS, rentalData(lot, finite, home, TODAY.plusDays(1), TODAY.plusDays(11)), CONFLICT);
        long boundedHome = household("BOUND", TODAY.plusDays(6));
        long legacyCar = vehicle(boundedHome, "VH", "CAR", TODAY.minusDays(10), null, null);
        expect(POST, RENTALS, rentalData(lot, legacyCar, boundedHome, TODAY, TODAY.plusDays(7)), BAD_REQUEST);
        long member = member(TODAY.plusDays(3));
        long memberCar = vehicle(home, "VM", "CAR", TODAY.minusDays(10), null, member);
        expect(POST, RENTALS, rentalData(lot, memberCar, home, TODAY, TODAY.plusDays(4)), BAD_REQUEST);
        assertThat(count("parking_lot_id", lot)).isZero();

        var options = expect(GET, RENTALS + "/eligible-vehicles?householdId=" + home
                + "&licensePlate=" + prefix.toLowerCase() + "-f&startsOn=" + TODAY.plusDays(1)
                + "&endsOn=" + TODAY.plusDays(10) + "&vehicleType=CAR", null, OK);
        assertThat(options.path("totalElements").asInt()).isEqualTo(1);
        assertThat(options.path("items").get(0).path("id").asLong()).isEqualTo(finite);
        expect(GET, RENTALS + "/eligible-vehicles?householdId=" + home, null, BAD_REQUEST);
        expect(GET, RENTALS + "/eligible-vehicles?householdId=" + Long.MAX_VALUE + "&startsOn=" + TODAY, null, NOT_FOUND);
        reserve(lot, finite, home, TODAY.plusDays(1), TODAY.plusDays(10));
    }

    @Test
    void availabilityAndSearchUseHalfOpenIntervalsIncludingReservations() {
        long first = createLot("A", "CAR", "AVAILABLE");
        long second = createLot("B", "CAR", "AVAILABLE");
        createLot("C", "CAR", "OUT_OF_SERVICE");
        long rental = reserve(first, car, home, TODAY.plusDays(1), TODAY.plusDays(4));
        var period = LOTS + "?q=" + prefix + "&from=" + TODAY.plusDays(3) + "&until=" + TODAY.plusDays(5);
        var slots = expect(GET, period, null, OK).path("items");
        assertThat(slots.get(0).path("status").asText()).isEqualTo("AVAILABLE");
        assertThat(slots.get(0).path("freeForPeriod").asBoolean()).isFalse();
        assertThat(slots.get(2).path("freeForPeriod").asBoolean()).isFalse();
        var free = expect(GET, period + "&freeOnly=true", null, OK).path("items");
        assertThat(free).hasSize(1);
        assertThat(free.get(0).path("id").asLong()).isEqualTo(second);
        assertThat(expect(GET, LOTS + "?q=" + prefix + "&from=" + TODAY.plusDays(4)
                + "&freeOnly=true", null, OK).path("totalElements").asInt()).isEqualTo(2);
        expect(GET, LOTS + "?freeOnly=true", null, BAD_REQUEST);
        expect(GET, LOTS + "?from=" + TODAY + "&until=" + TODAY, null, BAD_REQUEST);

        var match = expect(GET, RENTALS + "?q=" + prefix.toLowerCase() + "-v1&householdId=" + home
                + "&lotId=" + first + "&status=RESERVED", null, OK);
        assertThat(match.path("items").get(0).path("id").asLong()).isEqualTo(rental);
        assertThat(match.path("items").get(0).path("effective").asBoolean()).isFalse();
        expect(PUT, RENTALS + "/" + rental + "/cancel", null, OK);
        assertThat(expect(GET, period + "&freeOnly=true", null, OK).path("totalElements").asInt()).isEqualTo(2);
    }

    @Test
    void rejectsFiniteAndOpenOverlapOnSlotOrVehicleAndAllowsAdjacentIntervals() {
        long first = createLot("A", "CAR", "AVAILABLE");
        long second = createLot("B", "CAR", "AVAILABLE");
        reserve(first, car, home, TODAY, TODAY.plusDays(3));
        expect(POST, RENTALS, rentalData(first, otherCar, otherHome, TODAY.plusDays(2), TODAY.plusDays(5)), CONFLICT);
        expect(POST, RENTALS, rentalData(second, car, home, TODAY.plusDays(2), TODAY.plusDays(5)), CONFLICT);
        long open = reserve(first, car, home, TODAY.plusDays(3), null);
        expect(POST, RENTALS, rentalData(first, otherCar, otherHome, TODAY.plusDays(5), null), CONFLICT);
        expect(POST, RENTALS, rentalData(second, car, home, TODAY.plusDays(5), TODAY.plusDays(6)), CONFLICT);
        expect(PUT, RENTALS + "/" + open + "/cancel", null, OK);
        reserve(second, car, home, TODAY.plusDays(3), null);
        assertThat(count("vehicle_id", car)).isEqualTo(3);
        assertThat(overlaps()).isZero();
    }

    @Test
    void transitionsExplicitlyAndKeepsCancelledAndEndedRows() {
        long lot = createLot("A", "CAR", "AVAILABLE");
        long future = reserve(lot, car, home, TODAY.plusDays(4), TODAY.plusDays(6));
        expect(PUT, RENTALS + "/" + future + "/activate", null, CONFLICT);
        expect(PUT, RENTALS + "/" + future + "/end", Map.of("endsOn", TODAY.plusDays(5)), CONFLICT);
        var cancelled = expect(PUT, RENTALS + "/" + future + "/cancel", null, OK);
        assertThat(cancelled.path("status").asText()).isEqualTo("CANCELLED");
        assertThat(cancelled.path("endsOn").asText()).isEqualTo(TODAY.plusDays(6).toString());
        assertThat(expect(PUT, RENTALS + "/" + future + "/cancel", null, OK)).isEqualTo(cancelled);
        expect(PUT, RENTALS + "/" + future + "/activate", null, CONFLICT);

        long todayRental = reserve(lot, car, home, TODAY, TODAY.plusDays(5));
        var active = expect(PUT, RENTALS + "/" + todayRental + "/activate", null, OK);
        assertThat(active.path("status").asText()).isEqualTo("ACTIVE");
        assertThat(active.path("effective").asBoolean()).isTrue();
        assertThat(expect(PUT, RENTALS + "/" + todayRental + "/activate", null, OK)).isEqualTo(active);
        expect(PUT, RENTALS + "/" + todayRental + "/cancel", null, CONFLICT);
        expect(PUT, RENTALS + "/" + todayRental + "/end", Map.of("endsOn", TODAY), BAD_REQUEST);

        long pastLot = createLot("P", "CAR", "AVAILABLE");
        long expired = insertRental(pastLot, car, home, TODAY.minusDays(10), TODAY.minusDays(5), "ACTIVE");
        var old = expect(GET, RENTALS + "/" + expired, null, OK);
        assertThat(old.path("status").asText()).isEqualTo("ACTIVE");
        assertThat(old.path("effective").asBoolean()).isFalse();
        expect(PUT, RENTALS + "/" + expired + "/end", Map.of("endsOn", TODAY.minusDays(6)), CONFLICT);
        var ended = expect(PUT, RENTALS + "/" + expired + "/end", Map.of("endsOn", TODAY.minusDays(5)), OK);
        assertThat(ended.path("status").asText()).isEqualTo("ENDED");
        assertThat(ended.path("startsOn").asText()).isEqualTo(TODAY.minusDays(10).toString());
        assertThat(expect(PUT, RENTALS + "/" + expired + "/end", Map.of("endsOn", TODAY.minusDays(5)), OK)).isEqualTo(ended);
        assertThat(count("parking_lot_id", pastLot)).isEqualTo(1);
        assertThat(expect(GET, RENTALS + "/" + future, null, OK)).isEqualTo(cancelled);
        long oldActive = insertRental(pastLot, otherCar, otherHome, TODAY.minusDays(3), null, "ACTIVE");
        expect(PUT, RENTALS + "/" + oldActive + "/end", Map.of("endsOn", TODAY.plusDays(2)), CONFLICT);
        assertThat(expect(PUT, RENTALS + "/" + oldActive + "/end", Map.of("endsOn", TODAY), OK)
                .path("effective").asBoolean()).isFalse();
    }

    @Test
    void serializesConcurrentFiniteReservationsForEitherSharedResource() throws Exception {
        for (int i = 0; i < 4; i++) {
            long lot = createLot("A" + i, "CAR", "AVAILABLE");
            LocalDate from = TODAY.plusDays(i * 10L + 1);
            var sharedLot = race(
                    () -> call(POST, RENTALS, rentalData(lot, car, home, from, from.plusDays(3)), admin),
                    () -> call(POST, RENTALS, rentalData(lot, otherCar, otherHome, from.plusDays(1), from.plusDays(4)), admin));
            assertThat(sharedLot).extracting(result -> result.getStatusCode().value()).containsExactlyInAnyOrder(201, 409);
            assertThat(conflictDetail(sharedLot)).contains("Vị trí", "chồng lấn");
            assertThat(count("parking_lot_id", lot)).isEqualTo(1);

            long first = createLot("B" + i, "CAR", "AVAILABLE");
            long second = createLot("C" + i, "CAR", "AVAILABLE");
            LocalDate later = from.plusDays(5);
            var sharedVehicle = race(
                    () -> call(POST, RENTALS, rentalData(first, car, home, later, later.plusDays(3)), admin),
                    () -> call(POST, RENTALS, rentalData(second, car, home, later.plusDays(1), later.plusDays(4)), admin));
            assertThat(sharedVehicle).extracting(result -> result.getStatusCode().value()).containsExactlyInAnyOrder(201, 409);
            assertThat(conflictDetail(sharedVehicle)).contains("Xe", "chồng lấn");
            assertThat(count("parking_lot_id", first) + count("parking_lot_id", second)).isEqualTo(1);
        }
        long adjacent = createLot("ADJ", "CAR", "AVAILABLE");
        var compatible = race(
                () -> call(POST, RENTALS, rentalData(adjacent, car, home, TODAY.plusDays(50), TODAY.plusDays(52)), admin),
                () -> call(POST, RENTALS, rentalData(adjacent, otherCar, otherHome, TODAY.plusDays(52), TODAY.plusDays(54)), admin));
        assertThat(compatible).extracting(result -> result.getStatusCode().value()).containsExactly(201, 201);
        assertThat(overlaps()).isZero();
    }

    @Test
    void serializesParkingWithVehicleEndAndTakingLotOutOfService() throws Exception {
        for (int i = 0; i < 4; i++) {
            long lot = createLot("X" + i, "CAR", "AVAILABLE");
            long vehicle = vehicle(home, "VX" + i, "CAR", TODAY.minusDays(4), null, null);
            var endRace = race(
                    () -> call(POST, RENTALS, rentalData(lot, vehicle, home, TODAY.plusDays(1), TODAY.plusDays(4)), admin),
                    () -> call(PUT, VEHICLES + "/" + vehicle + "/end-registration",
                            Map.of("registeredUntil", TODAY.plusDays(2)), admin));
            assertThat(endRace).extracting(result -> result.getStatusCode().value())
                    .contains(409).anyMatch(status -> status == 200 || status == 201);
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM parking_rentals r JOIN vehicles v ON v.id=r.vehicle_id
                    WHERE r.vehicle_id=? AND r.status<>'CANCELLED' AND v.registered_until IS NOT NULL
                      AND (r.ends_on IS NULL OR r.ends_on>v.registered_until)
                    """, Long.class, vehicle)).isZero();

            String suffix = "Y" + i;
            long off = createLot(suffix, "CAR", "AVAILABLE");
            long different = vehicle(home, "VY" + i, "CAR", TODAY.minusDays(4), null, null);
            var offRace = race(
                    () -> call(POST, RENTALS, rentalData(off, different, home, TODAY.plusDays(1), null), admin),
                    () -> call(PUT, LOTS + "/" + off, lotData(prefix + suffix, "CAR", "OUT_OF_SERVICE", "B2"), admin));
            assertThat(offRace).extracting(result -> result.getStatusCode().value())
                    .contains(409).anyMatch(status -> status == 200 || status == 201);
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM parking_rentals r JOIN parking_lots l ON l.id=r.parking_lot_id
                    WHERE l.id=? AND l.status='OUT_OF_SERVICE' AND r.status<>'CANCELLED'
                    """, Long.class, off)).isZero();
        }
        assertThat(overlaps()).isZero();
    }

    @Test
    void protectsAllEndpointsAndSupportsExistingCors() {
        long lot = createLot("A", "CAR", "AVAILABLE");
        long rental = reserve(lot, car, home, TODAY, null);
        String resident = accountToken("USER");
        for (String token : new String[]{null, "invalid", resident}) {
            for (String url : List.of(LOTS, LOTS + "/" + lot, RENTALS, RENTALS + "/" + rental,
                    RENTALS + "/eligible-vehicles?householdId=" + home + "&startsOn=" + TODAY)) {
                assertThat(call(GET, url, null, token).getStatusCode()).isEqualTo(FORBIDDEN);
            }
            assertThat(call(POST, LOTS, lotData(prefix, "CAR", "AVAILABLE", "B2"), token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(POST, RENTALS, rentalData(lot, car, home, TODAY, null), token).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(PUT, LOTS + "/" + lot, lotData(prefix, "CAR", "AVAILABLE", "B2"), token)
                    .getStatusCode()).isEqualTo(FORBIDDEN);
            for (String action : List.of("activate", "end", "cancel")) {
                assertThat(call(PUT, RENTALS + "/" + rental + "/" + action,
                        Map.of("endsOn", TODAY.plusDays(1)), token).getStatusCode()).isEqualTo(FORBIDDEN);
            }
        }
        expect(GET, RENTALS + "/" + Long.MAX_VALUE, null, NOT_FOUND);
        expect(PUT, RENTALS + "/" + Long.MAX_VALUE + "/activate", null, NOT_FOUND);
        var headers = new HttpHeaders();
        headers.setOrigin("http://localhost:3000");
        headers.setAccessControlRequestMethod(PUT);
        headers.setAccessControlRequestHeaders(List.of("authorization", "content-type"));
        var cors = http.exchange(RENTALS + "/" + rental + "/activate", OPTIONS, new HttpEntity<>(headers), String.class);
        assertThat(cors.getStatusCode()).isEqualTo(OK);
        assertThat(cors.getHeaders().getAccessControlAllowMethods()).contains(PUT);
    }

    private long overlaps() {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM parking_rentals a JOIN parking_rentals b ON a.id<b.id
                WHERE a.household_id IN (?,?) AND b.household_id IN (?,?)
                  AND a.status<>'CANCELLED' AND b.status<>'CANCELLED'
                  AND (a.vehicle_id=b.vehicle_id OR a.parking_lot_id=b.parking_lot_id)
                  AND (a.ends_on IS NULL OR b.starts_on<a.ends_on)
                  AND (b.ends_on IS NULL OR a.starts_on<b.ends_on)
                """, Long.class, home, otherHome, home, otherHome);
    }

    private long count(String column, long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM parking_rentals WHERE " + column + "=?", Long.class, id);
    }

    private long household(String suffix, LocalDate end) {
        String code = prefix + suffix;
        long apartment = insert("INSERT INTO apartments (apartment_number,room_number) VALUES (?,'1')", code);
        apartments.add(apartment);
        long household = insert("INSERT INTO households (apartment_id,household_code,start_date,end_date) VALUES (?,?,?,?)",
                apartment, code, TODAY.minusYears(1), end);
        households.add(household);
        return household;
    }

    private long member(LocalDate end) {
        long resident = insert("INSERT INTO residents (full_name) VALUES ('Parking test fixture')");
        residents.add(resident);
        return insert("""
                INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date,end_date)
                VALUES (?,?,'SELF',1,1,?,?)
                """, home, resident, TODAY.minusMonths(1), end);
    }

    private long vehicle(long house, String suffix, String type, LocalDate from, LocalDate until, Long member) {
        return insert("""
                INSERT INTO vehicles (household_id, license_plate, vehicle_type, registered_from, registered_until,
                    registered_by_membership_id) VALUES (?,?,?,?,?,?)
                """, house, prefix + suffix, type, from, until, member);
    }

    private long createLot(String suffix, String type, String status) {
        long id = expect(POST, LOTS, lotData(prefix + suffix, type, status, "B2"), CREATED).path("id").asLong();
        lots.add(id);
        return id;
    }

    private long reserve(long lot, long vehicle, long house, LocalDate from, LocalDate until) {
        return expect(POST, RENTALS, rentalData(lot, vehicle, house, from, until), CREATED).path("id").asLong();
    }

    private long insertRental(long lot, long vehicle, long house, LocalDate from, LocalDate until, String status) {
        return insert("""
                INSERT INTO parking_rentals (parking_lot_id,vehicle_id,household_id,vehicle_type,starts_on,ends_on,status)
                VALUES (?,?,?,'CAR',?,?,?)
                """, lot, vehicle, house, from, until, status);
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

    private static Map<String, Object> rentalData(long lot, long vehicle, long house, LocalDate from, LocalDate to) {
        var data = new LinkedHashMap<String, Object>();
        data.put("parkingLotId", Long.toString(lot));
        data.put("vehicleId", Long.toString(vehicle));
        data.put("householdId", Long.toString(house));
        data.put("startsOn", from);
        data.put("endsOn", to);
        return data;
    }

    private static Map<String, String> lotData(String code, String type, String status, String location) {
        return Map.of("lotCode", code, "vehicleType", type, "status", status, "location", location);
    }

    private JsonNode expect(HttpMethod method, String url, Object data, HttpStatus status) {
        var result = call(method, url, data, admin);
        assertThat(result.getStatusCode()).as("%s %s: %s", method, url, result.getBody()).isEqualTo(status);
        return result.getBody();
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String url, Object data, String token) {
        var headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        var result = http.exchange(url, method, new HttpEntity<>(data, headers), String.class);
        JsonNode body;
        try {
            body = result.getBody() == null ? null : json.readTree(result.getBody());
        } catch (JsonProcessingException error) {
            body = TextNode.valueOf(result.getBody());
        }
        return new ResponseEntity<>(body, result.getHeaders(), result.getStatusCode());
    }

    private static String conflictDetail(List<ResponseEntity<JsonNode>> results) {
        return results.stream().filter(result -> result.getStatusCode() == CONFLICT)
                .findFirst().orElseThrow().getBody().path("detail").asText();
    }

    private static List<ResponseEntity<JsonNode>> race(Callable<ResponseEntity<JsonNode>> first,
                                                        Callable<ResponseEntity<JsonNode>> second) throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var barrier = new CyclicBarrier(2);
        try {
            var left = executor.submit(() -> { barrier.await(5, TimeUnit.SECONDS); return first.call(); });
            var right = executor.submit(() -> { barrier.await(5, TimeUnit.SECONDS); return second.call(); });
            return List.of(left.get(30, TimeUnit.SECONDS), right.get(30, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
        }
    }

    private String accountToken(String role) {
        String username = prefix + "-" + role;
        jdbc.update("INSERT INTO users (name, password, role, activation) VALUES (?, ?, ?, 1)",
                username, "fixture-not-used-for-login", role);
        return tokenFor(jwt, jdbc, username, "ROLE_" + role);
    }
}

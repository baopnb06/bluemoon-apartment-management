package com.example.demo;

import com.example.demo.service.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "payment.demo.enabled=true", "payment.demo.frontend-origin=http://192.168.50.20:3000",
        "payment.qr.enabled=false", "app.admin.enabled=false"
})
@ActiveProfiles("qr-demo")
@EnabledIfEnvironmentVariable(named = "RUN_QR_DEMO_QA", matches = "true")
class BulkOperationsHttpTests {
    private static final String API = "/api/admin/bulk";
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;

    private String seed;
    private String admin;
    private LocalDate today;

    @BeforeEach
    void fixture() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("bluemoon_qr_demo");
        seed = "BK" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        admin = account(seed + "ADMIN", "ADMIN", null);
    }

    @Test
    void validatesApartmentAndRoomBatchesAndSerializesRoomCapacity() throws Exception {
        String first = seed + "A";
        String second = seed + "B";
        var inputs = List.of(apartment(first), apartment(second));
        assertThat(post("/apartments?preview=true", rows(inputs), OK).path("count").asInt()).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM apartments WHERE apartment_number IN (?,?)", first, second)).isZero();
        var duplicate = post("/apartments", rows(List.of(apartment(first), apartment(first))), BAD_REQUEST);
        assertThat(duplicate.path("errors").get(0).path("row").asInt()).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM apartments WHERE apartment_number=?", first)).isZero();
        post("/apartments", rows(inputs), OK);
        post("/apartments", rows(inputs), BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM apartments WHERE apartment_number IN (?,?)", first, second)).isEqualTo(2);

        var route = "/apartments/" + id("SELECT id FROM apartments WHERE apartment_number=?", first) + "/rooms";
        post(route, rows(List.of(room("R1", "30"), room("R2", "30"))), OK);
        post(route, rows(List.of(room("R3", "50"))), CONFLICT);
        post(route, rows(List.of(room("R3", "10"), room("R4", "10"))), CONFLICT);
        post(route, rows(List.of(room("R3", "5"), room("@@@", "5"))), BAD_REQUEST);
        long apartmentId = id("SELECT id FROM apartments WHERE apartment_number=?", first);
        assertThat(count("SELECT COUNT(*) FROM apartment_rooms WHERE apartment_id=?", apartmentId)).isEqualTo(2);
        var one = CompletableFuture.supplyAsync(() -> status(POST, API + route, rows(List.of(room("R3", "10"))), admin));
        var two = CompletableFuture.supplyAsync(() -> status(POST, API + route, rows(List.of(room("R4", "10"))), admin));
        assertThat(List.of(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS))).containsExactlyInAnyOrder(200, 409);
        assertThat(count("SELECT COUNT(*) FROM apartment_rooms WHERE apartment_id=?", apartmentId)).isEqualTo(3);
    }

    @Test
    void createsResidentsVehiclesAndLotsWithRowErrorsAndNoSideEffects() {
        String email = seed + "@example.invalid";
        var resident = Map.of("fullName", "Nguyễn   Văn An", "email", email);
        post("/residents", rows(List.of(resident, Map.of("fullName", "1234"))), BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM residents WHERE email=?", email)).isZero();
        post("/residents", rows(List.of(resident, Map.of("fullName", "Nguyễn Văn An", "email", "B" + email))), OK);
        var residence = id("SELECT id FROM residents WHERE email=?", email);
        assertThat(count("SELECT COUNT(*) FROM memberships WHERE resident_id=?", residence)).isZero();
        assertThat(count("SELECT COUNT(*) FROM users WHERE resident_id=?", residence)).isZero();

        Home home = home("V");
        String plate = "29A" + UUID.randomUUID().toString().substring(0, 5).replace('a', '1').toUpperCase(Locale.ROOT);
        String plate2 = "30" + plate.substring(2);
        var one = vehicle(home, plate);
        post("/vehicles", rows(List.of(one, vehicle(home, plate.substring(0, 3) + "-" + plate.substring(3)))), BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM vehicles WHERE household_id=?", home.household())).isZero();
        post("/vehicles", rows(List.of(one, vehicle(home, plate2))), OK);
        post("/vehicles", rows(List.of(one, vehicle(home, "31" + plate.substring(2)))), BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM vehicles WHERE household_id=?", home.household())).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM parking_rentals WHERE household_id=?", home.household())).isZero();
        assertThat(count("SELECT COUNT(*) FROM bills WHERE household_id=?", home.household())).isZero();

        var lotA = lot(seed + "-001");
        var lotB = lot(seed + "-002");
        post("/parking-lots", rows(List.of(lotA, lotA)), BAD_REQUEST);
        post("/parking-lots", rows(List.of(lotA, lot("@@@"))), BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM parking_lots WHERE lot_code LIKE ?", seed + "%")).isZero();
        post("/parking-lots", rows(List.of(lotA, lotB)), OK);
        post("/parking-lots", rows(List.of(lotA, lotB)), BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM parking_lots WHERE lot_code LIKE ?", seed + "%")).isEqualTo(2);
        for (String route : List.of("/apartments", "/apartments/1/rooms", "/residents", "/vehicles", "/parking-lots", "/apartment-charges", "/invoices"))
            assertThat(status(POST, API + route, Map.of(), home.token())).isEqualTo(403);
    }

    @Test
    void createsAtomicChargesAndInvoicesAndSettlesThroughDemoQr() {
        Home a = home("A"), b = home("B");
        var batch = Map.of("batchKey", UUID.randomUUID(), "householdIds", List.of(a.household(), b.household()),
                "description", "Phí thử lô", "amount", "200000", "dueDate", today.plusDays(3),
                "feeTypeCode", "UC004_SERVICE_COST");
        var broken = new java.util.HashMap<String, Object>(batch);
        broken.put("householdIds", List.of(a.household(), Long.MAX_VALUE));
        post("/apartment-charges", broken, BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM bills WHERE household_id=?", a.household())).isZero();
        assertThat(post("/apartment-charges?preview=true", batch, OK).path("total").asText()).isEqualTo("400000");
        post("/apartment-charges", batch, OK);
        post("/apartment-charges", batch, OK);
        assertThat(count("SELECT COUNT(*) FROM bills WHERE household_id IN (?,?) AND ad_hoc=1", a.household(), b.household())).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM payments WHERE invoice_id IN (SELECT id FROM invoices WHERE household_id IN (?,?))",
                a.household(), b.household())).isZero();
        assertThat(debt(a)).isEqualTo(200000);
        assertThat(debt(b)).isEqualTo(200000);
        long billA = id("SELECT id FROM bills WHERE household_id=?", a.household());
        long billB = id("SELECT id FROM bills WHERE household_id=?", b.household());
        post("/invoices", invoices(List.of(group(a, billA), group(b, Long.MAX_VALUE))), BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM invoices WHERE household_id IN (?,?)", a.household(), b.household())).isZero();
        var request = invoices(List.of(group(a, billA), group(b, billB)));
        assertThat(post("/invoices?preview=true", request, OK).path("total").asText()).isEqualTo("400000");
        post("/invoices", request, OK);
        post("/invoices", request, OK);
        assertThat(count("SELECT COUNT(*) FROM invoices WHERE household_id IN (?,?) AND status='ISSUED'", a.household(), b.household())).isEqualTo(2);
        post("/invoices", invoices(List.of(group(a, billA))), BAD_REQUEST);

        long invoiceA = id("SELECT id FROM invoices WHERE household_id=?", a.household());
        var qr = expect(GET, "/api/user/billing/invoices/" + invoiceA + "/qr", null, a.token(), OK);
        assertThat(qr.path("mode").asText()).isEqualTo("DEMO");
        String confirm = "/api/user/billing/demo-payments/" + qr.path("token").asText();
        expect(POST, confirm, null, a.token(), OK);
        expect(POST, confirm, null, a.token(), OK);
        assertThat(count("SELECT COUNT(*) FROM payments WHERE invoice_id=? AND provider_code='BLUEMOON_DEMO'", invoiceA)).isEqualTo(1);
        assertThat(debt(a)).isZero();

        long invoiceB = id("SELECT id FROM invoices WHERE household_id=?", b.household());
        expect(POST, "/api/admin/invoices/" + invoiceB + "/cancel", null, admin, OK);
        expect(POST, "/api/admin/bills/" + billB + "/cancel", Map.of("reason", "Hủy fixture QA"), admin, OK);
        post("/invoices", invoices(List.of(group(b, billB))), BAD_REQUEST);
        assertThat(count("SELECT COUNT(*) FROM cancelled_invoice_lines WHERE invoice_id=?", invoiceB)).isEqualTo(1);
    }

    private long debt(Home home) {
        return expect(GET, "/api/admin/fee-statistics?householdId=" + home.household(), null, admin, OK).path("mandatoryDebt").asLong();
    }
    private static Map<String, Object> invoices(List<Map<String, Object>> groups) {
        return Map.of("batchKey", UUID.randomUUID(), "groups", groups, "issue", true);
    }
    private static Map<String, Object> group(Home home, long bill) {
        return Map.of("householdId", home.household(), "apartmentId", home.apartment(), "billIds", List.of(bill));
    }
    private Map<String, Object> vehicle(Home home, String plate) {
        return Map.of("householdId", home.household(), "licensePlate", plate,
                "vehicleType", "MOTORBIKE", "registeredFrom", today);
    }
    private static Map<String, String> lot(String code) {
        return Map.of("lotCode", code, "vehicleType", "MOTORBIKE", "status", "AVAILABLE");
    }
    private static Map<String, String> room(String code, String area) {
        return Map.of("roomCode", code, "areaM2", area, "kind", "Phòng ngủ");
    }
    private static Map<String, Object> apartment(String code) {
        return Map.of("apartmentNumber", code, "floor", 6, "area", "100", "roomNumber", "3",
                "status", "VACANT", "type", "STANDARD");
    }
    private static Map<String, Object> rows(List<?> value) { return Map.of("rows", value); }
    private Long id(String sql, Object key) { return jdbc.queryForObject(sql, Long.class, key); }
    private long count(String sql, Object... args) { return jdbc.queryForObject(sql, Long.class, args); }

    private Home home(String suffix) {
        String code = seed + "H" + suffix;
        jdbc.update("INSERT INTO apartments (apartment_number,room_number,area) VALUES (?,'3',100)", code);
        long apartment = id("SELECT id FROM apartments WHERE apartment_number=?", code);
        jdbc.update("INSERT INTO households (apartment_id,household_code,start_date) VALUES (?,?,?)", apartment, code, today.minusDays(2));
        long household = id("SELECT id FROM households WHERE household_code=?", code);
        jdbc.update("INSERT INTO residents (full_name,email) VALUES (?,?)", code, code + "@example.invalid");
        long resident = id("SELECT id FROM residents WHERE email=?", code + "@example.invalid");
        jdbc.update("""
                INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date)
                VALUES (?,?,'Head',1,1,?)
                """, household, resident, today.minusDays(2));
        return new Home(apartment, household, account(code, "USER", resident));
    }

    private String account(String username, String role, Long resident) {
        jdbc.update("INSERT INTO users (name,password,role,activation,resident_id) VALUES (?,'fixture',?,1,?)", username, role, resident);
        return tokenFor(jwt, jdbc, username, "ROLE_" + role);
    }
    private int status(HttpMethod method, String path, Object body, String token) {
        return http.exchange(path, method, entity(body, token), JsonNode.class).getStatusCode().value();
    }
    private JsonNode post(String path, Object body, HttpStatus status) { return expect(POST, API + path, body, admin, status); }
    private JsonNode expect(HttpMethod method, String path, Object body, String token, HttpStatus status) {
        var response = http.exchange(path, method, entity(body, token), JsonNode.class);
        assertThat(response.getStatusCode()).as("%s %s %s", method, path, response.getBody()).isEqualTo(status);
        return response.getBody();
    }
    private static HttpEntity<Object> entity(Object body, String token) {
        var headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(body, headers);
    }
    private record Home(long apartment, long household, String token) {}
}

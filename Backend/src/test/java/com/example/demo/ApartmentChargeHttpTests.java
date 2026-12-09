package com.example.demo;

import com.example.demo.service.JwtService;
import com.example.demo.service.NotificationService;
import com.fasterxml.jackson.databind.JsonNode;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpStatus.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApartmentChargeHttpTests {
    private static final String ENDPOINT = "/api/admin/bills/apartment-charges";
    private static final String UC004_TYPES = "('UC004_FIXED_COST','UC004_SERVICE_COST')";
    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    private final String prefix = "UC" + UUID.randomUUID().toString().substring(0, 8);

    @Autowired private TestRestTemplate http;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwt;
    @MockitoSpyBean private NotificationService notifications;

    private Home a;
    private Home b;
    private String admin;

    @BeforeEach
    void setUp() {
        a = home("A");
        b = home("B");
        apartment("EMPTY");
        admin = account("admin", "ADMIN", null);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM payments WHERE invoice_id IN (SELECT id FROM invoices WHERE household_id IN (?,?))",
                a.householdId(), b.householdId());
        jdbc.update("DELETE FROM notifications WHERE resident_id IN (?,?)", a.residentId(), b.residentId());
        jdbc.update("DELETE FROM bills WHERE household_id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM invoices WHERE household_id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM fee_campaigns WHERE fee_type_code IN " + UC004_TYPES);
        jdbc.update("DELETE FROM fee_types WHERE code IN " + UC004_TYPES);
        jdbc.update("DELETE FROM users WHERE name IN (?,?,?)", prefix + "admin", prefix + "A", prefix + "B");
        jdbc.update("DELETE FROM memberships WHERE household_id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM households WHERE id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM residents WHERE id IN (?,?)", a.residentId(), b.residentId());
        jdbc.update("DELETE FROM apartments WHERE apartment_number IN (?,?,?)", a.number(), b.number(), prefix + "EMPTY");
    }

    @Test
    void validatesRequiredFieldsAmountDateAndTargetAndRejectsResidents() {
        var valid = request();
        expect(POST, ENDPOINT, valid, a.token(), FORBIDDEN);
        expect(POST, ENDPOINT, valid, null, FORBIDDEN);
        expect(GET, ENDPOINT + "/households", null, b.token(), FORBIDDEN);
        var options = expect(GET, ENDPOINT + "/households", null, admin, OK);
        assertThat(options.findValuesAsText("apartmentNumber")).contains(a.number(), b.number())
                .doesNotContain(prefix + "EMPTY");

        for (String field : List.of("apartmentNumber", "description", "billType", "amount", "dueDate", "idempotencyKey")) {
            var incomplete = request();
            incomplete.remove(field);
            expect(POST, ENDPOINT, incomplete, admin, BAD_REQUEST);
        }
        for (String amount : List.of("0", "-1", "0500000", "2.50", "1e5", "1000000000000000")) {
            reject("amount", amount, BAD_REQUEST);
        }
        reject("apartmentNumber", "A-01", BAD_REQUEST);
        reject("apartmentNumber", prefix + "MISSING", NOT_FOUND);
        reject("apartmentNumber", prefix + "EMPTY", CONFLICT);
        reject("householdId", b.householdId(), CONFLICT);
        reject("billType", "WATER", BAD_REQUEST);
        reject("description", "   ", BAD_REQUEST);
        reject("dueDate", "2026-02-30", BAD_REQUEST);
        reject("dueDate", today.minusDays(1).toString(), BAD_REQUEST);
        assertThat(issuedCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM fee_campaigns WHERE fee_type_code IN "
                + UC004_TYPES, Long.class)).isZero();
    }

    @Test
    void issuesOneSnapshotOnConcurrentRetryAndFlowsThroughInvoiceLedgerAndPortal() throws Exception {
        var request = request();
        var first = CompletableFuture.supplyAsync(() -> call(POST, ENDPOINT, request, admin));
        var second = call(POST, ENDPOINT, request, admin);
        var other = first.get(20, TimeUnit.SECONDS);
        assertThat(List.of(second.getStatusCode(), other.getStatusCode())).containsExactlyInAnyOrder(CREATED, OK);
        long billId = second.getBody().path("billId").asLong();
        assertThat(other.getBody().path("billId").asLong()).isEqualTo(billId);
        long campaignId = second.getBody().path("campaignId").asLong();
        assertThat(issuedCount()).isEqualTo(1);
        var changed = new LinkedHashMap<>(request);
        changed.put("amount", "550000");
        expect(POST, ENDPOINT, changed, admin, CONFLICT);
        expect(POST, ENDPOINT, request(), admin, CONFLICT);

        var listed = expect(GET, "/api/admin/bills?feeTypeCode=UC004_SERVICE_COST", null, admin, OK);
        assertThat(listed).singleElement().satisfies(row -> {
            assertThat(row.path("householdId").asLong()).isEqualTo(a.householdId());
            assertThat(row.path("description").asText()).isEqualTo("Vệ sinh chung riêng đợt kiểm thử");
            assertThat(row.path("dueDate").asText()).isEqualTo(today.plusDays(6).toString());
        });
        assertThat(jdbc.queryForObject("SELECT bill_type FROM bills WHERE id=?", String.class, billId))
                .isEqualTo("SERVICE_COST");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE bill_id=? AND resident_id=?",
                Long.class, billId, a.residentId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE bill_id=? AND resident_id=?",
                Long.class, billId, b.residentId())).isZero();
        expect(GET, "/api/user/billing/bills/" + billId, null, a.token(), OK);
        expect(GET, "/api/user/billing/bills/" + billId, null, b.token(), FORBIDDEN);

        var invoice = expect(POST, "/api/admin/invoices", Map.of("householdId", a.householdId(),
                "apartmentId", a.apartmentId(), "billIds", List.of(billId), "idempotencyKey", prefix + "-invoice"),
                admin, OK);
        long invoiceId = invoice.path("id").asLong();
        expect(POST, "/api/admin/invoices/" + invoiceId + "/issue", null, admin, OK);
        expect(POST, "/api/admin/payments", Map.of("invoiceId", invoiceId, "payerResidentId", a.residentId(),
                "amount", 500000, "method", "CASH", "channel", "CASH", "idempotencyKey", prefix + "-paid"), admin, OK);
        expect(GET, "/api/user/billing/invoices/" + invoiceId, null, b.token(), FORBIDDEN);
        assertThat(expect(GET, "/api/user/billing/invoices/" + invoiceId, null, a.token(), OK)
                .path("status").asText()).isEqualTo("PAID");
        var report = expect(GET, "/api/admin/fee-statistics?campaignId=" + campaignId, null, admin, OK);
        assertThat(report.path("verifiedCollected").asLong()).isEqualTo(500000);
        assertThat(report.path("totalReceivable").asLong()).isEqualTo(500000);
        assertThat(report.path("mandatoryDebt").asLong()).isZero();
    }

    @Test
    void rollsBackBillAndNoticeThenAllowsSameRequestToSucceed() {
        var fixedCharge = request();
        fixedCharge.put("billType", "FIXED_COST");
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalStateException("UC004 test-only notification failure");
        }).doCallRealMethod().when(notifications).notifyBillIssued(any(), any());

        var headers = new HttpHeaders();
        headers.setBearerAuth(admin);
        var failed = http.exchange(ENDPOINT, POST, new HttpEntity<>(fixedCharge, headers), String.class);
        assertThat(failed.getStatusCode()).isEqualTo(INTERNAL_SERVER_ERROR);
        assertThat(issuedCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=?", Long.class,
                a.residentId())).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM fee_campaigns WHERE fee_type_code='UC004_FIXED_COST'",
                Long.class)).isZero();
        var result = expect(POST, ENDPOINT, fixedCharge, admin, CREATED);
        assertThat(jdbc.queryForObject("SELECT bill_type FROM bills WHERE id=?", String.class,
                result.path("billId").asLong())).isEqualTo("FIXED_COST");
    }

    private void reject(String field, Object value, HttpStatus status) {
        var changed = request();
        changed.put(field, value);
        expect(POST, ENDPOINT, changed, admin, status);
    }

    private Map<String, Object> request() {
        return new LinkedHashMap<>(Map.of("apartmentNumber", a.number(), "householdId", a.householdId(),
                "description", "Vệ sinh chung riêng đợt kiểm thử", "billType", "SERVICE_COST", "amount", "500000",
                "dueDate", today.plusDays(6).toString(), "idempotencyKey", UUID.randomUUID().toString()));
    }

    private long issuedCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE household_id IN (?,?)", Long.class,
                a.householdId(), b.householdId());
    }

    private Home home(String suffix) {
        long apartmentId = apartment(suffix);
        String code = prefix + suffix;
        jdbc.update("INSERT INTO households (apartment_id,household_code,start_date) VALUES (?,?,?)",
                apartmentId, code, today.minusDays(2));
        long householdId = jdbc.queryForObject("SELECT id FROM households WHERE household_code=?", Long.class, code);
        jdbc.update("INSERT INTO residents (full_name,email) VALUES (?,?)", code, code + "@example.invalid");
        long residentId = jdbc.queryForObject("SELECT id FROM residents WHERE email=?", Long.class, code + "@example.invalid");
        jdbc.update("""
                INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date)
                VALUES (?,?,'Head',1,1,?)
                """, householdId, residentId, today.minusDays(2));
        return new Home(code, apartmentId, householdId, residentId, account(suffix, "USER", residentId));
    }

    private long apartment(String suffix) {
        jdbc.update("INSERT INTO apartments (apartment_number,room_number) VALUES (?,'1')", prefix + suffix);
        return jdbc.queryForObject("SELECT id FROM apartments WHERE apartment_number=?", Long.class, prefix + suffix);
    }

    private String account(String suffix, String role, Long residentId) {
        String name = prefix + suffix;
        jdbc.update("INSERT INTO users (name,password,role,activation,resident_id) VALUES (?,'fixture',?,1,?)",
                name, role, residentId);
        return tokenFor(jwt, jdbc, name, "ROLE_" + role);
    }

    private JsonNode expect(HttpMethod method, String route, Object body, String token, HttpStatus status) {
        var response = call(method, route, body, token);
        assertThat(response.getStatusCode()).as("%s %s %s", method, route, response.getBody()).isEqualTo(status);
        return response.getBody();
    }

    private ResponseEntity<JsonNode> call(HttpMethod method, String route, Object body, String token) {
        var headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        return http.exchange(route, method, new HttpEntity<>(body, headers), JsonNode.class);
    }

    private record Home(String number, long apartmentId, long householdId, long residentId, String token) {}
}

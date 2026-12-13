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
        jdbc.update("DELETE FROM cancelled_invoice_lines WHERE household_id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM bills WHERE household_id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM invoices WHERE household_id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM fee_campaigns WHERE fee_type_code IN " + UC004_TYPES);
        jdbc.update("DELETE FROM users WHERE name IN (?,?,?)", prefix + "admin", prefix + "A", prefix + "B");
        jdbc.update("DELETE FROM memberships WHERE household_id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM households WHERE id IN (?,?)", a.householdId(), b.householdId());
        jdbc.update("DELETE FROM residents WHERE id IN (?,?)", a.residentId(), b.residentId());
        jdbc.update("DELETE FROM apartments WHERE apartment_number IN (?,?,?)", a.number(), b.number(), prefix + "EMPTY");
    }

    @Test
    void createsAndOpensManualCampaignsAtomicallyAndSeparatesInternalHistory() {
        String endpoint = "/api/admin/fee-campaigns";
        String month = "2744-03";
        Map<String, Object> water = Map.of("feeTypeCode", "WATER", "billingMonth", month,
                "startsOn", month + "-01", "endsOn", month + "-31", "dueDate", month + "-31");
        var service = new LinkedHashMap<>(water);
        service.put("feeTypeCode", "SERVICE");
        service.put("unitPrice", "10000");
        var contribution = new LinkedHashMap<>(water);
        contribution.put("feeTypeCode", "CONTRIBUTION");
        contribution.put("targetAmount", "123000");
        contribution.remove("dueDate");

        var types = expect(GET, endpoint + "/manual-types", null, admin, OK).findValuesAsText("code");
        assertThat(types).contains("WATER", "SERVICE", "CONTRIBUTION")
                .doesNotContain("UC004_FIXED_COST", "UC004_SERVICE_COST");
        var internal = new LinkedHashMap<>(water);
        internal.put("feeTypeCode", "UC004_FIXED_COST");
        expect(POST, endpoint, internal, admin, CONFLICT);

        try {
            expect(POST, endpoint + "/batch", Map.of("items", List.of(service, contribution)), a.token(), FORBIDDEN);
            var single = expect(POST, endpoint, water, admin, CREATED);
            assertThat(single.path("status").asText()).isEqualTo("OPEN");
            assertThat(single.path("campaignCode").asText()).isEqualTo("WATER-" + month);
            assertThat(single.path("name").asText()).isEqualTo(single.path("feeTypeName").asText());
            expect(POST, endpoint, water, admin, CONFLICT);

            var rejected = expect(POST, endpoint + "/batch", Map.of("items", List.of(service, water)), admin, UNPROCESSABLE_ENTITY);
            assertThat(rejected.path("detail").asText()).contains("2");
            assertThat(expect(GET, endpoint + "?billingMonth=" + month, null, admin, OK).path("items")).hasSize(1);
            var created = expect(POST, endpoint + "/batch", Map.of("items", List.of(service, contribution)), admin, CREATED);
            assertThat(created.findValuesAsText("status")).containsExactly("OPEN", "OPEN");
            assertThat(created.get(0).path("unitPrice").asLong()).isEqualTo(10000);
            assertThat(created.get(1).path("targetAmount").asLong()).isEqualTo(123000);
            assertThat(created.findValuesAsText("billCount")).containsExactly("0", "0");
            assertThat(jdbc.queryForObject("""
                    SELECT COUNT(*) FROM bills b JOIN fee_campaigns c ON c.id=b.campaign_id
                    WHERE c.billing_month='2744-03-01'
                    """, Long.class)).isZero();
        } finally {
            jdbc.update("DELETE FROM fee_campaigns WHERE campaign_code IN (?,?,?)",
                    "WATER-" + month, "SERVICE-" + month, "CONTRIBUTION-" + month);
        }

        var chargeRequest = request();
        chargeRequest.put("billType", "FIXED_COST");
        chargeRequest.put("amount", "100000");
        var charge = expect(POST, ENDPOINT, chargeRequest, admin, CREATED);
        String campaignId = charge.path("campaignId").asText();
        assertThat(expect(GET, endpoint + "?internal=false&feeTypeCode=UC004_FIXED_COST", null, admin, OK).path("items")).isEmpty();
        assertThat(expect(GET, endpoint + "?internal=true&feeTypeCode=UC004_FIXED_COST", null, admin, OK)
                .path("items").findValuesAsText("id")).contains(campaignId);
        expect(POST, endpoint + "/" + campaignId + "/status", Map.of("status", "CLOSED"), admin, CONFLICT);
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
        reject("apartmentNumber", "A 01", BAD_REQUEST);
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
    void cancelsAndReissuesWithoutDuplicatingDebtOrChangingHistoricalLines() {
        var first = expect(POST, ENDPOINT, request(), admin, CREATED);
        var secondRequest = request();
        secondRequest.put("amount", "150000");
        secondRequest.put("description", "Khoản riêng khác");
        secondRequest.put("dueDate", today.plusDays(8).toString());
        var second = expect(POST, ENDPOINT, secondRequest, admin, CREATED);
        long firstBill = first.path("billId").asLong();
        long secondBill = second.path("billId").asLong();
        assertThat(firstBill).isNotEqualTo(secondBill);
        assertThat(second.path("campaignId")).isEqualTo(first.path("campaignId"));
        assertThat(expect(POST, ENDPOINT, secondRequest, admin, OK).path("billId").asLong()).isEqualTo(secondBill);

        var oldRequest = Map.of("householdId", a.householdId(), "apartmentId", a.apartmentId(),
                "billIds", List.of(firstBill, secondBill), "idempotencyKey", prefix + "-old-invoice");
        var old = expect(POST, "/api/admin/invoices", oldRequest, admin, OK);
        long oldId = old.path("id").asLong();
        assertThat(old.path("totalAmount").asText()).isEqualTo("650000");
        expect(POST, "/api/admin/invoices/" + oldId + "/issue", null, admin, OK);

        String cancellation = "/api/admin/bills/" + secondBill + "/cancel";
        var reason = Map.of("reason", "Kiểm tra hủy khoản chưa thanh toán");
        expect(POST, cancellation, reason, a.token(), FORBIDDEN);
        expect(POST, cancellation, reason, admin, CONFLICT);
        expect(POST, "/api/admin/invoices/" + oldId + "/cancel", null, admin, OK);
        expect(POST, "/api/admin/invoices/" + oldId + "/cancel", null, admin, OK);
        assertThat(expect(POST, "/api/admin/invoices", oldRequest, admin, OK).path("id").asLong()).isEqualTo(oldId);
        assertThat(reportDebt()).isEqualTo(650000);

        var cancelled = expect(POST, cancellation, reason, admin, OK);
        assertThat(cancelled.path("status").asText()).isEqualTo("CANCELLED");
        assertThat(cancelled.path("cancelledByUserId").asLong()).isPositive();
        assertThat(cancelled.path("cancelledAt").asText()).isNotBlank();
        assertThat(expect(POST, cancellation, reason, admin, OK)).isEqualTo(cancelled);
        expect(POST, cancellation, Map.of("reason", "Lý do khác"), admin, CONFLICT);
        assertThat(reportDebt()).isEqualTo(500000);
        assertThat(expect(GET, "/api/admin/fee-campaigns/" + first.path("campaignId").asLong(), null, admin, OK)
                .path("campaign").path("totalAmountDue").asLong()).isEqualTo(500000);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments WHERE bill_id IN (?,?) OR invoice_id=?",
                Long.class, firstBill, secondBill, oldId)).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=? AND title='Đã hủy khoản thu'",
                Long.class, a.residentId())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=? AND title='Đã hủy khoản thu'",
                Long.class, b.residentId())).isZero();

        var available = expect(GET, "/api/admin/invoices/available-bills?householdId=" + a.householdId(), null, admin, OK);
        assertThat(available).singleElement().satisfies(item -> assertThat(item.path("id").asLong()).isEqualTo(firstBill));
        expect(POST, "/api/admin/invoices", Map.of("householdId", a.householdId(), "apartmentId", a.apartmentId(),
                "billIds", List.of(secondBill), "idempotencyKey", prefix + "-invalid-reissue"), admin, BAD_REQUEST);
        var replacementRequest = Map.of("householdId", a.householdId(), "apartmentId", a.apartmentId(),
                "billIds", List.of(firstBill), "idempotencyKey", prefix + "-replacement");
        var replacement = expect(POST, "/api/admin/invoices", replacementRequest, admin, OK);
        long replacementId = replacement.path("id").asLong();
        assertThat(replacement.path("invoiceNumber")).isNotEqualTo(old.path("invoiceNumber"));
        assertThat(replacement.path("totalAmount").asText()).isEqualTo("500000");
        assertThat(expect(POST, "/api/admin/invoices", replacementRequest, admin, OK).path("id").asLong()).isEqualTo(replacementId);
        expect(POST, "/api/admin/invoices/" + replacementId + "/issue", null, admin, OK);
        var payment = Map.of("invoiceId", replacementId, "payerResidentId", a.residentId(),
                "amount", 500000, "method", "CASH", "channel", "CASH", "idempotencyKey", prefix + "-paid-v4");
        var paid = expect(POST, "/api/admin/payments", payment, admin, OK);
        assertThat(expect(POST, "/api/admin/payments", payment, admin, OK).path("id")).isEqualTo(paid.path("id"));
        expect(POST, "/api/admin/bills/" + firstBill + "/cancel", reason, admin, CONFLICT);
        assertThat(reportDebt()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM payments WHERE invoice_id=?",
                Long.class, replacementId)).isEqualTo(1);
        var history = expect(GET, "/api/admin/invoices/" + oldId, null, admin, OK);
        assertThat(history.path("totalAmount").asText()).isEqualTo("650000");
        assertThat(history.path("bills").findValuesAsText("status")).containsExactly("UNPAID", "UNPAID");
        assertThat(expect(GET, "/api/user/billing/invoices/" + oldId, null, a.token(), OK)
                .path("bills").findValuesAsText("status")).containsExactly("UNPAID", "UNPAID");
    }

    private long reportDebt() {
        return expect(GET, "/api/admin/fee-statistics?householdId=" + a.householdId(), null, admin, OK)
                .path("mandatoryDebt").asLong();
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

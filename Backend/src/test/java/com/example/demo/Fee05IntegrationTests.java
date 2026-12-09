package com.example.demo;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.BillIssuanceDtos.IssueBillOutcome;
import com.example.demo.dto.InvoiceDtos;
import com.example.demo.dto.RecordPaymentRequest;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.BillIssuanceService;
import com.example.demo.service.InvoiceService;
import com.example.demo.service.JwtService;
import com.example.demo.service.PaymentLedgerService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Fee05IntegrationTests {
    private static final YearMonth MONTH = YearMonth.of(2095, 7);
    private static final LocalDate MONTH_START = LocalDate.of(2095, 7, 1);

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper json;
    @Autowired private BillIssuanceService billIssuance;
    @Autowired private InvoiceService invoiceService;
    @Autowired private PaymentLedgerService paymentLedger;

    private final String prefix = "F05" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    private long aptA;
    private long aptB;
    private long oldHouseholdA;
    private long householdA;
    private long householdB;
    private long resA1;
    private long resA2;
    private long resB1;
    private long adminUserId;
    private long campaignId;
    private long oldBillId;

    private String tokenA1;
    private String tokenA2;
    private String tokenB1;
    private String tokenAdmin;

    @BeforeEach
    void setUp() {
        aptA = insertApartment(prefix + "A", 80.0);
        aptB = insertApartment(prefix + "B", 65.0);

        resA1 = insertResident(prefix + " Resident A1", prefix.toLowerCase() + "-a1@test.local");
        resA2 = insertResident(prefix + " Resident A2", prefix.toLowerCase() + "-a2@test.local");
        resB1 = insertResident(prefix + " Resident B1", prefix.toLowerCase() + "-b1@test.local");

        LocalDate today = LocalDate.now();
        oldHouseholdA = insertHousehold(aptA, prefix + "-H0", today.minusYears(2), today.minusDays(5));
        householdA = insertHousehold(aptA, prefix + "-H1", today.minusDays(5), null);
        householdB = insertHousehold(aptB, prefix + "-H2", today.minusMonths(2), null);

        insertMembership(householdA, resA1, true, today.minusDays(5));
        insertMembership(householdA, resA2, false, today.minusDays(5));
        insertMembership(householdB, resB1, true, today.minusMonths(2));

        adminUserId = insertUser(prefix + "-ADMIN", "ADMIN", null);
        insertUser(prefix + "-UA1", "USER", resA1);
        insertUser(prefix + "-UA2", "USER", resA2);
        insertUser(prefix + "-UB1", "USER", resB1);

        tokenA1 = tokenFor(jwt, jdbc, prefix + "-UA1", "ROLE_USER");
        tokenA2 = tokenFor(jwt, jdbc, prefix + "-UA2", "ROLE_USER");
        tokenB1 = tokenFor(jwt, jdbc, prefix + "-UB1", "ROLE_USER");
        tokenAdmin = tokenFor(jwt, jdbc, prefix + "-ADMIN", "ROLE_ADMIN");

        campaignId = insertCampaign(prefix + "-SVC", "SERVICE", MONTH_START);
        oldBillId = insertLegacyMovedOutBill(oldHouseholdA, prefix + "A", campaignId);
    }

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM notifications WHERE resident_id IN (?, ?, ?)", resA1, resA2, resB1);
        jdbc.update("DELETE FROM payments WHERE payer_resident_id IN (?, ?, ?)", resA1, resA2, resB1);
        jdbc.update("DELETE FROM bills WHERE household_id IN (?, ?, ?)", oldHouseholdA, householdA, householdB);
        jdbc.update("DELETE FROM invoices WHERE household_id IN (?, ?, ?)", oldHouseholdA, householdA, householdB);
        jdbc.update("DELETE FROM fee_campaigns WHERE id = ?", campaignId);
        jdbc.update("DELETE FROM users WHERE name IN (?, ?, ?, ?)",
                prefix + "-ADMIN", prefix + "-UA1", prefix + "-UA2", prefix + "-UB1");
        jdbc.update("DELETE FROM memberships WHERE household_id IN (?, ?, ?)", oldHouseholdA, householdA, householdB);
        jdbc.update("DELETE FROM households WHERE id IN (?, ?, ?)", oldHouseholdA, householdA, householdB);
        jdbc.update("DELETE FROM apartments WHERE id IN (?, ?)", aptA, aptB);
        jdbc.update("DELETE FROM residents WHERE id IN (?, ?, ?)", resA1, resA2, resB1);
    }

    @Test
    void endToEndNotificationsDeduplicationIndependentReadAtAndCrossHouseholdIdor() throws Exception {
        String sourceKey = prefix + ":SVC:H1";
        var first = billIssuance.issueBill(new IssueBillCommand(
                campaignId, MONTH, "SERVICE", householdA, aptA, prefix + "A",
                null, new BigDecimal("80.00"), new BigDecimal("10000"),
                new BigDecimal("800000"), MONTH_START.plusDays(14), "Phí DV T12",
                sourceKey, null
        ));
        assertThat(first.outcome()).isEqualTo(IssueBillOutcome.CREATED);

        var retry = billIssuance.issueBill(new IssueBillCommand(
                campaignId, MONTH, "SERVICE", householdA, aptA, prefix + "A",
                null, new BigDecimal("80.00"), new BigDecimal("10000"),
                new BigDecimal("800000"), MONTH_START.plusDays(14), "Phí DV T12",
                sourceKey, null
        ));
        assertThat(retry.outcome()).isEqualTo(IssueBillOutcome.EXISTING);

        Integer countA1 = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE resident_id = ? AND bill_id = ?",
                Integer.class, resA1, first.billId());
        Integer countA2 = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE resident_id = ? AND bill_id = ?",
                Integer.class, resA2, first.billId());
        Integer countB1 = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE resident_id = ? AND bill_id = ?",
                Integer.class, resB1, first.billId());
        assertThat(countA1).isEqualTo(1);
        assertThat(countA2).isEqualTo(1);
        assertThat(countB1).isZero();

        var invoice = invoiceService.create(new InvoiceDtos.CreateRequest(
                householdA, aptA, List.of(first.billId()), prefix + "-INV-1",
                "Hóa đơn T12", MONTH_START.plusDays(14)
        ));
        invoiceService.transition(invoice.id(), InvoiceStatus.ISSUED);

        paymentLedger.record(
                new RecordPaymentRequest(
                        null, invoice.id(), resA1, new BigDecimal("800000"),
                        PaymentMethod.CASH, PaymentChannel.CASH, prefix + "-PAY-1", null, "Thu tiền mặt"
                ),
                new AccountPrincipal(adminUserId, null, prefix + "-ADMIN", "ADMIN", true)
        );

        ResponseEntity<String> overviewA1 = exchange("/api/user/billing/overview", HttpMethod.GET, tokenA1);
        assertThat(overviewA1.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode rootA1 = json.readTree(overviewA1.getBody());
        assertThat(rootA1.path("bills")).hasSize(1);
        assertThat(rootA1.path("bills").get(0).path("id").asLong()).isEqualTo(first.billId());
        assertThat(rootA1.path("bills").get(0).path("id").asLong()).isNotEqualTo(oldBillId);
        assertThat(rootA1.path("invoices")).hasSize(1);
        assertThat(rootA1.path("payments")).hasSize(1);
        assertThat(rootA1.path("unreadNotificationCount").asInt()).isEqualTo(2);

        long notifIdA1 = rootA1.path("notifications").get(0).path("id").asLong();
        ResponseEntity<String> readA1 = exchange("/api/user/notifications/" + notifIdA1 + "/read", HttpMethod.POST, tokenA1);
        assertThat(readA1.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json.readTree(readA1.getBody()).path("read").asBoolean()).isTrue();
        assertThat(json.readTree(readA1.getBody()).path("readAt").isNull()).isFalse();

        ResponseEntity<String> overviewA2 = exchange("/api/user/billing/overview", HttpMethod.GET, tokenA2);
        assertThat(json.readTree(overviewA2.getBody()).path("unreadNotificationCount").asInt()).isEqualTo(2);

        long paymentIdA1 = rootA1.path("payments").get(0).path("id").asLong();
        assertThat(exchange("/api/user/billing/bills/" + first.billId(), HttpMethod.GET, tokenB1).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange("/api/user/billing/invoices/" + invoice.id(), HttpMethod.GET, tokenB1).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange("/api/user/billing/payments/" + paymentIdA1, HttpMethod.GET, tokenB1).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange("/api/user/billing/overview?householdId=" + householdA, HttpMethod.GET, tokenB1).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange("/api/user/notifications/" + notifIdA1 + "/read", HttpMethod.POST, tokenB1).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        // Independently reconcile V3 bill, paid invoice, payment ledger, and the dashboard API.
        BigDecimal allBills = jdbc.queryForObject(
                "SELECT COALESCE(SUM(amount_due),0) FROM bills WHERE campaign_id=?",
                BigDecimal.class, campaignId);
        BigDecimal invoiceTotal = jdbc.queryForObject(
                "SELECT total_amount FROM invoices WHERE id=?", BigDecimal.class, invoice.id());
        BigDecimal invoiceBillTotal = jdbc.queryForObject(
                "SELECT COALESCE(SUM(amount_due),0) FROM bills WHERE billing_invoice_id=?",
                BigDecimal.class, invoice.id());
        BigDecimal paidLedgerTotal = jdbc.queryForObject(
                "SELECT COALESCE(SUM(amount),0) FROM payments WHERE invoice_id=? AND status='PAID'",
                BigDecimal.class, invoice.id());
        assertThat(invoiceBillTotal).isEqualByComparingTo(invoiceTotal);
        assertThat(paidLedgerTotal).isEqualByComparingTo(invoiceTotal);

        YearMonth paymentMonth = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        ResponseEntity<String> dashboard = exchange("/api/admin/fee-statistics?billingMonth=" + MONTH
                + "&paymentMonth=" + paymentMonth + "&campaignId=" + campaignId, HttpMethod.GET, tokenAdmin);
        assertThat(dashboard.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode report = json.readTree(dashboard.getBody());
        assertThat(report.path("totalReceivable").decimalValue()).isEqualByComparingTo(allBills);
        assertThat(report.path("verifiedCollected").decimalValue()).isEqualByComparingTo(paidLedgerTotal);
        assertThat(report.path("mandatoryDebt").decimalValue())
                .isEqualByComparingTo(allBills.subtract(paidLedgerTotal));
        assertThat(report.path("householdsPaid").asInt()).isEqualTo(1);
        assertThat(report.path("householdsLiable").asInt()).isEqualTo(2);
    }

    @Test
    void adminBillsApiListsV3BillsWithFiltersAndRejectsLegacyWrites() throws Exception {
        assertThat(http.getForEntity("/api/admin/bills", String.class).getStatusCode())
                .isIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
        var headers = new HttpHeaders();
        headers.setBearerAuth(tokenAdmin);
        var residentHeaders = new HttpHeaders();
        residentHeaders.setBearerAuth(tokenA1);
        assertThat(http.exchange("/api/admin/bills", HttpMethod.GET,
                new HttpEntity<Void>(residentHeaders), String.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        var listResponse = http.exchange("/api/admin/bills?billingMonth=" + MONTH
                        + "&householdId=" + oldHouseholdA + "&apartmentNumber=" + prefix
                        + "&feeTypeCode=SERVICE&status=UNPAID",
                HttpMethod.GET, new HttpEntity<Void>(headers), JsonNode.class);

        assertThat(listResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode bills = listResponse.getBody();
        assertThat(bills).isNotNull();
        assertThat(bills.size()).isEqualTo(1);
        assertThat(bills.get(0).get("id").asLong()).isEqualTo(oldBillId);
        assertThat(bills.get(0).get("householdId").asLong()).isEqualTo(oldHouseholdA);
        assertThat(bills.get(0).get("campaignCode").asText()).isEqualTo(prefix + "-SVC");
        assertThat(bills.get(0).get("feeTypeCode").asText()).isEqualTo("SERVICE");
        assertThat(bills.get(0).get("billingMonth").asText()).isEqualTo(MONTH.toString());
        assertThat(bills.get(0).get("amountDue").decimalValue()).isEqualByComparingTo("800000");
        assertThat(bills.get(0).get("billingInvoiceId").isNull()).isTrue();

        var noMatch = http.exchange("/api/admin/bills?billingMonth=2095-08&householdId=" + oldHouseholdA,
                HttpMethod.GET, new HttpEntity<Void>(headers), JsonNode.class);
        assertThat(noMatch.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(noMatch.getBody().size()).isZero();

        assertThat(http.exchange("/api/admin/bills", HttpMethod.POST,
                new HttpEntity<>("{}", headers), String.class).getStatusCode())
                .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(http.exchange("/api/admin/bills/edit/" + oldBillId, HttpMethod.PUT,
                new HttpEntity<>("{}", headers), String.class).getStatusCode())
                .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(http.exchange("/api/admin/bills/" + oldBillId, HttpMethod.DELETE,
                new HttpEntity<Void>(headers), String.class).getStatusCode())
                .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(http.exchange("/api/bills/" + oldBillId + "/mark-paid", HttpMethod.POST,
                new HttpEntity<Void>(headers), String.class).getStatusCode())
                .isEqualTo(HttpStatus.GONE);
        assertThat(http.exchange("/api/bills/" + oldBillId, HttpMethod.DELETE,
                new HttpEntity<Void>(headers), String.class).getStatusCode())
                .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }

    private ResponseEntity<String> exchange(String path, HttpMethod method, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return http.exchange(path, method, new HttpEntity<>(headers), String.class);
    }

    private long insertApartment(String number, double area) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO apartments (apartment_number, room_number, area) VALUES (?, '2', ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, number);
            ps.setDouble(2, area);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    private long insertResident(String fullName, String email) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO residents (full_name, email) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, fullName);
            ps.setString(2, email);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    private long insertHousehold(long apartmentId, String code, LocalDate start, LocalDate end) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO households (apartment_id, household_code, start_date, end_date) VALUES (?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, apartmentId);
            ps.setString(2, code);
            ps.setObject(3, start);
            ps.setObject(4, end);
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    private void insertMembership(long householdId, long residentId, boolean head, LocalDate start) {
        jdbc.update(
                "INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date) "
                        + "VALUES (?, ?, 'MEMBER', ?, 1, ?)",
                householdId, residentId, head, start
        );
    }

    private long insertUser(String username, String role, Long residentId) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO users (name, password, role, resident_id, activation, identity_enforced) VALUES (?, 'hash', ?, ?, 1, 1)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, username);
            ps.setString(2, role);
            if (residentId == null) {
                ps.setNull(3, java.sql.Types.BIGINT);
            } else {
                ps.setLong(3, residentId);
            }
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    private long insertCampaign(String code, String feeTypeCode, LocalDate billingMonth) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO fee_campaigns (fee_type_code, campaign_code, name, billing_month, starts_on, ends_on, due_date, "
                            + "obligation, calculation_basis, unit_price, status) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, 'MANDATORY', 'AREA', 10000, 'OPEN')",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, feeTypeCode);
            ps.setString(2, code);
            ps.setString(3, "Campaign " + code);
            ps.setObject(4, billingMonth);
            ps.setObject(5, billingMonth);
            ps.setObject(6, billingMonth.plusDays(30));
            ps.setObject(7, billingMonth.plusDays(14));
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }

    private long insertLegacyMovedOutBill(long householdId, String aptNumber, long campaignId) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            var ps = con.prepareStatement(
                    "INSERT INTO bills (apartment_number, bill_type, amount, due_date, description, status, created_at, "
                            + "household_id, campaign_id, obligation, calculation_basis, area_m2, unit_price_snapshot, amount_due, source_key) "
                            + "VALUES (?, 'SERVICE_COST', 800000, ?, 'Old debt', 'UNPAID', NOW(6), ?, ?, 'MANDATORY', 'AREA', 80.00, 10000, 800000, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, aptNumber);
            ps.setObject(2, MONTH_START.plusDays(14));
            ps.setLong(3, householdId);
            ps.setLong(4, campaignId);
            ps.setString(5, prefix + ":OLD:H0");
            return ps;
        }, keys);
        return keys.getKey().longValue();
    }
}

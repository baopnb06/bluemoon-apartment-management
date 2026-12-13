package com.example.demo;

import com.example.demo.service.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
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
class DemoQrHttpTests {
    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;

    @Test
    void recordsVoluntaryQrOnlyOnConfirmationAndCountsReceiptsOnce() throws Exception {
        String seed = "QV" + UUID.randomUUID().toString().substring(0, 8);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        Home owner = home(seed + "A", today);
        Home outsider = home(seed + "B", today);
        String admin = account(seed + "C", "ADMIN", null);
        var campaign = expect(POST, "/api/admin/fee-campaigns", Map.of(
                "feeTypeCode", "CONTRIBUTION", "campaignCode", seed, "billingMonth", YearMonth.from(today).toString(),
                "startsOn", today.toString(), "endsOn", today.plusDays(2).toString()), admin, CREATED);
        String campaignId = campaign.path("id").asText();
        String root = "/api/user/billing/demo-contributions";
        var intent = new java.util.LinkedHashMap<String, Object>(Map.of(
                "campaignId", campaignId, "householdId", owner.householdId(),
                "amount", "100000", "requestKey", UUID.randomUUID().toString()));
        var invalid = new java.util.LinkedHashMap<>(intent);
        invalid.put("amount", "1.5");
        assertThat(expect(GET, root, null, owner.token(), OK).path("enabled").asBoolean()).isTrue();
        expect(POST, root, invalid, owner.token(), BAD_REQUEST);
        expect(POST, root, intent, outsider.token(), FORBIDDEN);
        var qr = expect(POST, root, intent, owner.token(), OK);
        assertThat(qr.path("campaignName").asText()).isEqualTo(campaign.path("name").asText());
        String path = "/api/user/billing/demo-payments/" + qr.path("token").asText();
        String retryPath = "/api/user/billing/demo-payments/" + expect(POST, root, intent, owner.token(), OK).path("token").asText();
        var summaryPath = "/api/admin/fee-campaigns/" + campaignId + "/contributions";
        assertThat(expect(GET, summaryPath, null, admin, OK).path("participantCount").asLong()).isZero();
        expect(POST, path, null, null, UNAUTHORIZED);
        expect(POST, path, null, outsider.token(), FORBIDDEN);
        expect(POST, path, null, admin, FORBIDDEN);
        var first = CompletableFuture.supplyAsync(() -> expect(POST, path, null, owner.token(), OK));
        var retry = CompletableFuture.supplyAsync(() -> expect(POST, retryPath, null, owner.token(), OK));
        var result = first.get(20, TimeUnit.SECONDS);
        assertThat(retry.get(20, TimeUnit.SECONDS)).isEqualTo(result);
        assertThat(expect(GET, path, null, owner.token(), OK).path("receiptNumber").asText())
                .isEqualTo(result.path("receiptNumber").asText());
        assertThat(expect(GET, path + "/status", null, owner.token(), OK).path("status").asText()).isEqualTo("PAID");
        var summary = expect(GET, summaryPath, null, admin, OK);
        assertThat(summary.path("totalContributed").asLong()).isEqualTo(100000);
        assertThat(summary.path("successfulPaymentCount").asLong()).isEqualTo(1);
        assertThat(debt(owner, admin)).isZero();
        var statistics = expect(GET, "/api/admin/fee-statistics?householdId=" + owner.householdId(), null, admin, OK);
        assertThat(statistics.path("totalReceivable").asLong()).isZero();
        assertThat(statistics.path("verifiedCollected").asLong()).isEqualTo(100000);
        assertThat(expect(GET, "/api/user/billing/overview", null, owner.token(), OK).path("payments"))
                .singleElement().satisfies(payment -> {
                    assertThat(payment.path("amount").asLong()).isEqualTo(100000);
                    assertThat(payment.path("invoiceId").isNull()).isTrue();
                });

        intent.put("amount", "150000");
        expect(POST, root, intent, owner.token(), CONFLICT);
        intent.put("requestKey", UUID.randomUUID().toString());
        String pending = "/api/user/billing/demo-payments/" + expect(POST, root, intent, owner.token(), OK).path("token").asText();
        expect(POST, "/api/admin/fee-campaigns/" + campaignId + "/status", Map.of("status", "CLOSED"), admin, OK);
        expect(POST, pending, null, owner.token(), CONFLICT);
        expect(POST, root, intent, owner.token(), CONFLICT);
        assertThat(expect(POST, path, null, owner.token(), OK)).isEqualTo(result);
        assertThat(expect(GET, summaryPath, null, admin, OK).path("totalContributed").asLong()).isEqualTo(100000);
    }

    @Test
    void generatesLinkQrAndSettlesExactlyOnceForTheAuthorizedResident() throws Exception {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("bluemoon_qr_demo");
        String seed = "QD" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(java.util.Locale.ROOT);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        Home owner = home(seed + "A", today);
        Home outsider = home(seed + "B", today);
        String admin = account(seed + "C", "ADMIN", null);
        var charge = expect(POST, "/api/admin/bills/apartment-charges", Map.of(
                "apartmentNumber", owner.code(), "householdId", owner.householdId(), "billType", "SERVICE_COST",
                "amount", "500000", "description", "Khoản thu thử QR", "dueDate", today.plusDays(2).toString(),
                "idempotencyKey", UUID.randomUUID().toString()), admin, CREATED);
        String invoiceId = expect(POST, "/api/admin/invoices", Map.of(
                "apartmentId", owner.apartmentId(), "householdId", owner.householdId(),
                "billIds", new String[]{ charge.path("billId").asText() }, "idempotencyKey", seed), admin, OK).path("id").asText();
        expect(POST, "/api/admin/invoices/" + invoiceId + "/issue", null, admin, OK);
        String path = "/api/user/billing/invoices/" + invoiceId;

        expect(GET, path + "/qr", null, outsider.token(), FORBIDDEN);
        var qr = expect(GET, path + "/qr", null, owner.token(), OK);
        assertThat(qr.path("mode").asText()).isEqualTo("DEMO");
        assertThat(qr.path("accountNumber").isMissingNode()).isTrue();
        String token = qr.path("token").asText();
        assertThat(token).matches("[A-Za-z0-9_-]{43}");
        String url = "http://192.168.50.20:3000/demo-payment/" + token;
        String demoPath = "/api/user/billing/demo-payments/" + token;
        var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(qr.path("pngBase64").asText())));
        var source = new RGBLuminanceSource(image.getWidth(), image.getHeight(),
                image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth()));
        assertThat(new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText()).isEqualTo(url);
        assertThat(qr.path("paymentUrl").asText()).isEqualTo(url);

        expect(GET, demoPath, null, null, UNAUTHORIZED);
        expect(POST, demoPath, null, outsider.token(), FORBIDDEN);
        expect(POST, demoPath, null, admin, FORBIDDEN);
        expect(POST, "/api/user/billing/demo-payments/" + invoiceId, null, owner.token(), GONE);
        var preview = expect(GET, demoPath, null, owner.token(), OK);
        assertThat(preview.path("status").asText()).isEqualTo("ISSUED");
        assertThat(preview.path("apartmentNumber").asText()).isEqualTo(owner.code());
        assertThat(preview.path("billingPeriods").get(0).asText()).isEqualTo(java.time.YearMonth.from(today).toString());
        assertThat(expect(GET, demoPath + "/status", null, owner.token(), OK).path("status").asText()).isEqualTo("ISSUED");
        assertThat(debt(owner, admin)).isEqualTo(500000);
        assertThat(paymentCount(invoiceId)).isZero();

        var one = CompletableFuture.supplyAsync(() -> expect(POST, demoPath, Map.of("amount", "1"), owner.token(), OK));
        var two = CompletableFuture.supplyAsync(() -> expect(POST, demoPath, null, owner.token(), OK));
        var first = one.get(20, TimeUnit.SECONDS);
        assertThat(two.get(20, TimeUnit.SECONDS)).isEqualTo(first);
        assertThat(expect(POST, demoPath, null, owner.token(), OK)).isEqualTo(first);
        assertThat(expect(GET, demoPath, null, owner.token(), OK).path("status").asText()).isEqualTo("PAID");
        assertThat(expect(GET, demoPath + "/status", null, owner.token(), OK).path("status").asText()).isEqualTo("PAID");
        expect(GET, path + "/qr", null, owner.token(), CONFLICT);
        assertThat(paymentCount(invoiceId)).isEqualTo(1);
        assertThat(debt(owner, admin)).isZero();

        var overview = expect(GET, "/api/user/billing/overview", null, owner.token(), OK);
        assertThat(overview.path("payments")).singleElement().satisfies(item -> {
            assertThat(item.path("providerCode").asText()).isEqualTo("BLUEMOON_DEMO");
            assertThat(item.path("amount").asLong()).isEqualTo(500000);
        });
        assertThat(overview.path("notifications").findValuesAsText("title"))
                .filteredOn("Thanh toán mô phỏng"::equals).hasSize(1);
    }

    private long paymentCount(String invoiceId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM payments WHERE invoice_id=?", Long.class, invoiceId);
    }

    private long debt(Home household, String admin) {
        return expect(GET, "/api/admin/fee-statistics?householdId=" + household.householdId(), null, admin, OK)
                .path("mandatoryDebt").asLong();
    }

    private Home home(String code, LocalDate today) {
        jdbc.update("INSERT INTO apartments (apartment_number,room_number) VALUES (?,'1')", code);
        long apartment = jdbc.queryForObject("SELECT id FROM apartments WHERE apartment_number=?", Long.class, code);
        jdbc.update("INSERT INTO households (apartment_id,household_code,start_date) VALUES (?,?,?)",
                apartment, code, today.minusDays(2));
        long household = jdbc.queryForObject("SELECT id FROM households WHERE household_code=?", Long.class, code);
        jdbc.update("INSERT INTO residents (full_name,email) VALUES (?,?)", code, code + "@example.invalid");
        long resident = jdbc.queryForObject("SELECT id FROM residents WHERE email=?", Long.class, code + "@example.invalid");
        jdbc.update("""
                INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date)
                VALUES (?,?,'Head',1,1,?)
                """, household, resident, today.minusDays(2));
        return new Home(code, apartment, household, account(code, "USER", resident));
    }

    private String account(String name, String role, Long resident) {
        jdbc.update("INSERT INTO users (name,password,role,activation,resident_id) VALUES (?,'fixture',?,1,?)",
                name, role, resident);
        return tokenFor(jwt, jdbc, name, "ROLE_" + role);
    }

    private JsonNode expect(HttpMethod method, String route, Object body, String token, HttpStatus status) {
        var headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        var response = http.exchange(route, method, new HttpEntity<>(body, headers), JsonNode.class);
        assertThat(response.getStatusCode()).as("%s %s %s", method, route, response.getBody()).isEqualTo(status);
        return response.getBody();
    }

    private record Home(String code, long apartmentId, long householdId, String token) {}
}

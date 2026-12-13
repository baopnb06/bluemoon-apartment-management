package com.example.demo;

import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.UtilityCharge;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.UtilityChargeRepository;
import com.example.demo.service.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static com.example.demo.TestTokens.tokenFor;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.NO_CONTENT;
import static org.springframework.http.HttpStatus.OK;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UtilityChargeHttpTests {
    private static final String API = "/api/admin/utilities";
    private static final LocalDate MONTH = LocalDate.of(2017, 6, 1);
    private static final String RECEIVED = "2017-06-23T10:11:12.123456";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private TestRestTemplate http;
    @Autowired private ObjectMapper json;
    @Autowired private JwtService jwt;
    @Autowired private BillRepository bills;
    @Autowired private FeeCampaignRepository campaigns;
    @Autowired private EntityManager entities;
    @MockitoSpyBean private UtilityChargeRepository charges;

    private final String prefix = "UT" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    private final List<Long> apartments = new ArrayList<>();
    private final List<Long> households = new ArrayList<>();
    private final List<Long> residents = new ArrayList<>();
    private String admin;
    private final List<Long> fixtureCampaigns = new ArrayList<>();

    @BeforeEach
    void setup() {
        admin = account("ADMIN");
    }

    @AfterEach
    void cleanup() {
        residents.forEach(id -> jdbc.update("DELETE FROM notifications WHERE resident_id=?", id));
        households.forEach(id -> jdbc.update("DELETE FROM memberships WHERE household_id=?", id));
        households.forEach(id -> jdbc.update("DELETE FROM utility_charges WHERE household_id=?", id));
        households.forEach(id -> jdbc.update("DELETE FROM bills WHERE household_id=?", id));
        campaigns.deleteAllById(fixtureCampaigns);
        households.forEach(id -> jdbc.update("DELETE FROM households WHERE id=?", id));
        apartments.forEach(id -> jdbc.update("DELETE FROM apartments WHERE id=?", id));
        jdbc.update("DELETE FROM users WHERE name IN (?,?)", prefix + "-ADMIN", prefix + "-USER");
        residents.forEach(id -> jdbc.update("DELETE FROM residents WHERE id=?", id));
    }

    @Test
    void batchIssuesEligibleRowsAndExplainsFailuresAndRetriesPerRow() throws Exception {
        long home = household(apartment("A"), "A", MONTH, null);
        campaign("ELECTRICITY", FeeCampaignStatus.OPEN);
        campaign("WATER", FeeCampaignStatus.OPEN);
        var first = expect(POST, API, request(home, "ELECTRICITY", "100000"), CREATED);
        var second = expect(POST, API, request(home, "WATER", "120000"), CREATED);
        var missing = expect(POST, API, request(home, "INTERNET", "130000"), CREATED);
        var items = List.of(
                Map.of("id", first.path("id").asText(), "campaignId", first.path("issuanceCampaignId").asText(), "expectedAmount", "100000"),
                Map.of("id", second.path("id").asText(), "campaignId", second.path("issuanceCampaignId").asText(), "expectedAmount", "120000"),
                Map.of("id", missing.path("id").asText(), "campaignId", "1", "expectedAmount", "130000"));
        expect(POST, API + "/issue-batch", Map.of("items", List.of(items.get(0), items.get(0))), BAD_REQUEST);
        var issued = expect(POST, API + "/issue-batch", Map.of("items", items), OK);
        assertThat(issued.findValuesAsText("outcome")).containsExactly("CREATED", "CREATED", "REJECTED");
        assertThat(issued.get(2).path("message").asText()).contains("Đợt thu phí");
        assertThat(expect(POST, API + "/issue-batch", Map.of("items", items), OK).findValuesAsText("outcome"))
                .containsExactly("EXISTING", "EXISTING", "REJECTED");
        assertThat(expect(GET, API + "?issued=true", null, OK).path("items").findValuesAsText("id"))
                .contains(first.path("id").asText(), second.path("id").asText()).doesNotContain(missing.path("id").asText());
    }

    @Test
    void managesDraftAndKeepsExactAmountMonthAndLocalTime() throws Exception {
        long home = household(apartment("A"), "A", MONTH, null);
        long billsBefore = countBills();
        var response = call(POST, API, request(home, "ELECTRICITY", "999999999999999.0"), admin);
        assertThat(response.getStatusCode()).isEqualTo(CREATED);
        var created = json.readTree(response.getBody());
        String id = created.path("id").asText();
        assertThat(created.path("id").isTextual()).isTrue();
        assertThat(created.path("householdId").isTextual()).isTrue();
        assertThat(response.getHeaders().getLocation().getPath()).isEqualTo(API + "/" + id);
        assertThat(created.path("billingMonth").asText()).isEqualTo("2017-06");
        assertThat(created.path("receivedAt").asText()).isEqualTo(RECEIVED);
        assertThat(created.path("providerName").asText()).isEqualTo("Nhà cung cấp thử");
        assertThat(created.path("reportedAmount").textValue()).isEqualTo("999999999999999");
        assertThat(created.path("issued").asBoolean()).isFalse();
        assertThat(expect(GET, API + "/" + id, null, OK)).isEqualTo(created);
        assertThat(jdbc.queryForObject("SELECT billing_month FROM utility_charges WHERE id=?", LocalDate.class, id))
                .isEqualTo(MONTH);

        var changes = request(home, "WATER", "0");
        changes.put("billingMonth", "2017-07");
        changes.put("providerNoticeRef", "NOTICE-EDIT");
        changes.put("billId", "99");
        var updated = expect(PUT, API + "/" + id, changes, OK);
        assertThat(updated.path("reportedAmount").textValue()).isEqualTo("0");
        assertThat(updated.path("providerNoticeRef").asText()).isEqualTo("NOTICE-EDIT");
        assertThat(updated.path("feeTypeCode").asText()).isEqualTo("ELECTRICITY");
        assertThat(updated.path("billingMonth").asText()).isEqualTo("2017-06");
        assertThat(updated.path("billId").isNull()).isTrue();
        assertThat(call(DELETE, API + "/" + id, null, admin).getStatusCode()).isEqualTo(NO_CONTENT);
        expect(GET, API + "/" + id, null, NOT_FOUND);
        assertThat(countBills()).isEqualTo(billsBefore);
    }

    @Test
    void filtersAndPaginatesAndAggregatesAmountsAcrossAllMatchingPages() throws Exception {
        long a = household(apartment("A"), "A", MONTH, null);
        long b = household(apartment("B"), "B", MONTH, null);
        expect(POST, API, request(a, "ELECTRICITY", "999999999999999"), CREATED);
        expect(POST, API, request(a, "INTERNET", "335000"), CREATED);
        expect(POST, API, request(b, "WATER", "48000"), CREATED);
        var july = request(b, "WATER", "17");
        july.put("billingMonth", "2017-07");
        expect(POST, API, july, CREATED);

        String month = "?month=2017-06";
        var first = expect(GET, API + month + "&page=0&size=2", null, OK);
        assertThat(first.path("totalElements").asLong()).isEqualTo(3);
        assertThat(first.path("totalPages").asInt()).isEqualTo(2);
        assertThat(first.path("items")).hasSize(2);
        var second = expect(GET, API + month + "&page=1&size=2", null, OK);
        assertThat(second.path("items")).hasSize(1);
        assertThat(expect(GET, API + month + "&feeTypeCode=WATER", null, OK)
                .path("items").get(0).path("householdId").asLong()).isEqualTo(b);
        assertThat(expect(GET, API + month + "&issued=false&householdId=" + a, null, OK)
                .path("items")).hasSize(2);
        assertThat(expect(GET, API + month + "&issued=true", null, OK).path("items")).isEmpty();
        assertThat(expect(GET, API + month + "&q=notice-source", null, OK).path("items")).hasSize(3);
        assertThat(expect(GET, API + month + "&q=" + prefix + "B", null, OK).path("items")).hasSize(1);

        var summary = expect(GET, API + "/summary" + month, null, OK);
        assertThat(summary.path("totalAmount").textValue()).isEqualTo("1000000000382999");
        assertThat(summary.path("householdCount").asLong()).isEqualTo(2);
        assertThat(summary.path("chargeCount").asLong()).isEqualTo(3);
        assertThat(summary.path("byType").get(0).path("amount").textValue()).isEqualTo("999999999999999");
        assertThat(summary.path("byHousehold").get(0).path("amount").textValue()).isEqualTo("1000000000334999");
        assertThat(summary.path("issuance").path("enabled").asBoolean(true)).isFalse();
        assertThat(summary.path("issuance").path("reason").asText()).contains("đợt thu đang mở", "kỳ thu");
        var filtered = expect(GET, API + "/summary" + month + "&householdId=" + b, null, OK);
        assertThat(filtered.path("totalAmount").textValue()).isEqualTo("48000");
        assertThat(filtered.path("byType").get(1).path("amount").textValue()).isEqualTo("48000");
        assertThat(expect(GET, API + "/summary?month=2017-05", null, OK)
                .path("totalAmount").textValue()).isEqualTo("0");
    }

    @Test
    void keepsExplicitHouseholdWhenApartmentChangesHandsMidMonth() throws Exception {
        long apartment = apartment("M");
        LocalDate move = MONTH.plusDays(14);
        long former = household(apartment, "FORMER", MONTH.minusMonths(2), move);
        long current = household(apartment, "CURRENT", move, null);
        assertThat(expect(GET, API + "/households?month=2017-06", null, OK)).hasSize(2);
        assertThat(expect(GET, API + "/households?month=2017-07", null, OK).get(0)
                .path("id").asLong()).isEqualTo(current);
        assertThat(expect(POST, API, request(former, "WATER", "31"), CREATED).path("householdId").asLong())
                .isEqualTo(former);
        assertThat(expect(POST, API, request(current, "WATER", "45"), CREATED).path("householdId").asLong())
                .isEqualTo(current);
        var later = request(former, "WATER", "30");
        later.put("billingMonth", "2017-07");
        expect(POST, API, later, CONFLICT);
    }

    @Test
    void rejectsInvalidAmountsContextAndRequests() throws Exception {
        long home = household(apartment("V"), "V", MONTH, null);
        var fields = Map.of(
                "householdId", List.of("0", "-1", "1.25", "9223372036854775808"),
                "feeTypeCode", List.of("PARKING", "0", "water"),
                "billingMonth", List.of("2017-13", "2017-6", "0999-12"),
                "reportedAmount", List.of("-1", "0.5", "1000000000000000"),
                "providerName", List.of(" ", "X".repeat(121)),
                "providerNoticeRef", List.of(""),
                "receivedAt", List.of("bad", "2017-06-23T10:11:12Z", "2017-06-23T10:11:12.1234567")
        );
        for (var entry : fields.entrySet()) {
            for (String invalid : entry.getValue()) {
                var request = request(home, "WATER", "81000");
                request.put(entry.getKey(), invalid);
                assertThat(expect(POST, API, request, BAD_REQUEST).path("detail").asText()).isNotBlank();
            }
        }
        expect(POST, API, request(Long.MAX_VALUE, "WATER", "1"), NOT_FOUND);
        expect(GET, API + "/0", null, BAD_REQUEST);
        expect(GET, API + "/not-an-id", null, BAD_REQUEST);
        expect(GET, API + "?size=101", null, BAD_REQUEST);
        expect(GET, API + "?page=-1", null, BAD_REQUEST);
        expect(GET, API + "?householdId=x", null, BAD_REQUEST);
        expect(GET, API + "/summary?month=2017-00", null, BAD_REQUEST);
        assertThat(expect(GET, API, null, OK).path("items")).isEmpty();
    }

    @Test
    void uniqueKeyRejectsSequentialAndConcurrentDuplicateEntries() throws Exception {
        long home = household(apartment("R"), "R", MONTH, null);
        var barrier = new CyclicBarrier(2);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var left = workers.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                return call(POST, API, request(home, "INTERNET", "25000"), admin);
            });
            var right = workers.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                return call(POST, API, request(home, "INTERNET", "25001"), admin);
            });
            var results = List.of(left.get(25, TimeUnit.SECONDS), right.get(25, TimeUnit.SECONDS));
            assertThat(results).extracting(ResponseEntity::getStatusCode).containsExactlyInAnyOrder(CREATED, CONFLICT);
            String winner = json.readTree(results.stream().filter(r -> r.getStatusCode() == CREATED)
                    .findFirst().orElseThrow().getBody()).path("reportedAmount").asText();
            assertThat(expect(POST, API, request(home, "INTERNET", winner), CONFLICT)
                    .path("detail").asText()).contains("cùng loại");
            assertThat(jdbc.queryForObject("SELECT reported_amount FROM utility_charges WHERE household_id=?",
                    BigDecimal.class, home)).isEqualByComparingTo(winner);
        } finally {
            workers.shutdownNow();
        }
    }

    @Test
    void locksIssuedChargeAndPreservesExistingLinkedBill() throws Exception {
        long home = household(apartment("I"), "I", MONTH, null);
        var created = expect(POST, API, request(home, "WATER", "48000"), CREATED);
        long id = created.path("id").asLong();
        long billId = createLinkedBillFixture(home, id);
        var linked = expect(GET, API + "/" + id, null, OK);
        assertThat(linked.path("issued").asBoolean()).isTrue();
        assertThat(linked.path("billId").textValue()).isEqualTo(Long.toString(billId));
        assertThat(expect(GET, API + "?issued=true", null, OK).path("items")).hasSize(1);
        expect(PUT, API + "/" + id, request(home, "WATER", "49000"), CONFLICT);
        expect(DELETE, API + "/" + id, null, CONFLICT);
        assertThat(expect(GET, API + "/" + id, null, OK)).isEqualTo(linked);
        assertThat(bills.findById(billId).orElseThrow().getAmountDue()).isEqualByComparingTo("48000");
    }

    @Test
    void requiresAdminForLookupReadAndMutation() throws Exception {
        String resident = account("USER");
        for (String path : List.of(API, API + "/1", API + "/summary", API + "/households")) {
            assertThat(call(GET, path, null, resident).getStatusCode()).isEqualTo(FORBIDDEN);
            assertThat(call(GET, path, null, null).getStatusCode()).isEqualTo(FORBIDDEN);
        }
        assertThat(call(POST, API, request(1, "WATER", "1"), resident).getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(call(PUT, API + "/1", request(1, "WATER", "1"), resident).getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(call(DELETE, API + "/1", null, resident).getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(call(POST, API + "/1/issue", issueRequest(1, "1"), resident).getStatusCode()).isEqualTo(FORBIDDEN);
        assertThat(call(POST, API + "/1/issue", issueRequest(1, "1"), null).getStatusCode()).isEqualTo(FORBIDDEN);
        expect(GET, API, null, OK);
    }

    @Test
    void issuesElectricityWaterAndInternetUsingProviderAmountsAndProtectsLinkedCharges() throws Exception {
        long home = household(apartment("ALL"), "ALL", MONTH, null);
        long residentId = resident(home);
        var examples = Map.of("ELECTRICITY", "999999999999999", "WATER", "48000", "INTERNET", "0");
        for (var example : examples.entrySet()) {
            String code = example.getKey();
            String amount = example.getValue();
            long campaign = campaign(code, FeeCampaignStatus.OPEN).getId();
            var draft = expect(POST, API, request(home, code, amount), CREATED);
            assertThat(draft.path("issuanceCampaignId").asLong()).isEqualTo(campaign);
            assertThat(expect(GET, API + "/summary?month=2017-06", null, OK)
                    .path("issuance").path("enabled").asBoolean()).isTrue();
            String path = API + "/" + draft.path("id").asText();
            var payload = issueRequest(campaign, draft.path("reportedAmount").asText());
            var issued = expect(POST, path + "/issue", payload, OK);
            assertThat(issued.path("outcome").asText()).isEqualTo("CREATED");
            assertThat(issued.path("amountDue").decimalValue()).isEqualByComparingTo(amount);
            long billId = issued.path("billId").asLong();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=? AND bill_id=? AND campaign_id=?",
                    Long.class, residentId, billId, campaign)).isEqualTo(1);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=? AND bill_id=? "
                            + "AND campaign_id=? AND delivery_status='PENDING' AND linkapi='/user/billing'",
                    Long.class, residentId, billId, campaign)).isEqualTo(1);
            var linked = expect(GET, path, null, OK);
            assertThat(linked.path("issued").asBoolean()).isTrue();
            assertThat(linked.path("billId")).isEqualTo(issued.path("billId"));
            assertThat(linked.path("issuanceCampaignId").isNull()).isTrue();
            expect(PUT, path, request(home, code, "1"), CONFLICT);
            expect(DELETE, path, null, CONFLICT);

            var retry = expect(POST, path + "/issue", payload, OK);
            assertThat(retry.path("outcome").asText()).isEqualTo("EXISTING");
            assertThat(retry.path("billId")).isEqualTo(issued.path("billId"));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=? AND bill_id=?",
                    Long.class, residentId, billId)).isEqualTo(1);
            var bill = bills.findByCampaignIdAndHouseholdId(campaign, home).orElseThrow();
            assertThat(bill.getCalculationBasis()).isEqualTo(CalculationBasis.PROVIDER_AMOUNT);
            assertThat(bill.getAmountDue()).isEqualByComparingTo(amount);
            assertThat(bill.getSourceKey()).isEqualTo("UTL:" + draft.path("id").asText());
            assertThat(bill.getUnitPriceSnapshot()).isNull();
            assertThat(bill.getQuantity()).isNull();
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE household_id=?", Long.class, home))
                .isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications WHERE resident_id=?", Long.class, residentId))
                .isEqualTo(3);
    }

    @Test
    void rejectsMissingDraftWrongAndStaleCampaignOrAmount() throws Exception {
        long home = household(apartment("C"), "C", MONTH, null);
        var draft = expect(POST, API, request(home, "WATER", "48000"), CREATED);
        String path = API + "/" + draft.path("id").asText();
        expect(POST, path + "/issue", issueRequest(1, "48000"), CONFLICT);
        long wrong = campaign("ELECTRICITY", FeeCampaignStatus.OPEN).getId();
        var water = campaign("WATER", FeeCampaignStatus.DRAFT);
        expect(POST, path + "/issue", issueRequest(wrong, "48000"), CONFLICT);
        expect(POST, path + "/issue", issueRequest(water.getId(), "48000"), CONFLICT);
        assertThat(expect(GET, path, null, OK).path("issuanceCampaignId").isNull()).isTrue();
        water.setStatus(FeeCampaignStatus.OPEN);
        campaigns.saveAndFlush(water);
        expect(PUT, path, request(home, "WATER", "49000"), OK);
        expect(POST, path + "/issue", issueRequest(water.getId(), "48000"), CONFLICT);
        assertThat(expect(GET, path, null, OK).path("billId").isNull()).isTrue();
        assertThat(bills.findByCampaignIdAndHouseholdId(water.getId(), home)).isEmpty();
    }

    @Test
    void concurrentIssueReturnsOneCreatedAndOneExistingWithTheSameBill() throws Exception {
        long home = household(apartment("CON"), "CON", MONTH, null);
        long campaign = campaign("INTERNET", FeeCampaignStatus.OPEN).getId();
        var saved = expect(POST, API, request(home, "INTERNET", "78400"), CREATED);
        String path = API + "/" + saved.path("id").asText() + "/issue";
        var payload = issueRequest(campaign, "78400");
        var barrier = new CyclicBarrier(2);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var calls = List.of(workers.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return expect(POST, path, payload, OK);
            }), workers.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return expect(POST, path, payload, OK);
            }));
            var first = calls.get(0).get(30, TimeUnit.SECONDS);
            var second = calls.get(1).get(30, TimeUnit.SECONDS);
            assertThat(List.of(first.path("outcome").asText(), second.path("outcome").asText()))
                    .containsExactlyInAnyOrder("CREATED", "EXISTING");
            assertThat(first.path("billId")).isEqualTo(second.path("billId"));
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE campaign_id=?", Long.class, campaign))
                    .isEqualTo(1);
        } finally {
            workers.shutdownNow();
        }
    }

    @Test
    void rollsBackCreatedBillAndUtilityLinkWhenLinkWriteFails() throws Exception {
        long home = household(apartment("ROLL"), "ROLL", MONTH, null);
        long campaign = campaign("WATER", FeeCampaignStatus.OPEN).getId();
        var saved = expect(POST, API, request(home, "WATER", "48000"), CREATED);
        long chargeId = saved.path("id").asLong();
        doAnswer(call -> {
            UtilityCharge source = call.getArgument(0);
            entities.flush();
            assertThat(jdbc.queryForObject("SELECT bill_id FROM utility_charges WHERE id=?", Long.class, chargeId))
                    .isEqualTo(source.getBillId());
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE id=?", Long.class, source.getBillId()))
                    .isEqualTo(1);
            throw new DataIntegrityViolationException("INT-01 test failure after utility link flush");
        }).when(charges).saveAndFlush(argThat(source ->
                source != null && source.getId() == chargeId && source.getBillId() != null));

        String path = API + "/" + chargeId;
        assertThat(expect(POST, path + "/issue", issueRequest(campaign, "48000"), BAD_REQUEST)
                .path("detail").asText()).contains("Dữ liệu khoản thu không hợp lệ");
        assertThat(expect(GET, path, null, OK).path("billId").isNull()).isTrue();
        assertThat(bills.findByCampaignIdAndHouseholdId(campaign, home)).isEmpty();
    }

    private static Map<String, String> issueRequest(long campaign, String amount) {
        return Map.of("campaignId", Long.toString(campaign), "expectedAmount", amount);
    }

    private FeeCampaign campaign(String feeCode, FeeCampaignStatus status) {
        var campaign = new FeeCampaign();
        campaign.setFeeTypeCode(feeCode);
        campaign.setCampaignCode(prefix + feeCode);
        campaign.setName("Fixture " + feeCode);
        campaign.setBillingMonth(MONTH);
        campaign.setStartsOn(MONTH);
        campaign.setEndsOn(MONTH.plusDays(19));
        campaign.setDueDate(campaign.getEndsOn());
        campaign.setObligation(FeeObligation.MANDATORY);
        campaign.setCalculationBasis(CalculationBasis.PROVIDER_AMOUNT);
        campaign.setStatus(status);
        var saved = campaigns.saveAndFlush(campaign);
        fixtureCampaigns.add(saved.getId());
        return saved;
    }

    private long createLinkedBillFixture(long home, long charge) {
        var campaign = campaign("WATER", FeeCampaignStatus.OPEN);
        var bill = new Bill();
        bill.setHouseholdId(home);
        bill.setApartmentNumber(prefix + "I");
        bill.setBillType(BillType.WATER);
        bill.setCampaignId(campaign.getId());
        bill.setObligation(campaign.getObligation());
        bill.setCalculationBasis(campaign.getCalculationBasis());
        bill.setAmountDue(new BigDecimal("48000"));
        bill.setAmount(48000d);
        bill.setDueDate(campaign.getDueDate());
        bill.setStatus(BillStatus.UNPAID);
        bill.setSourceKey(prefix + ":fixture:water");
        long fixtureBill = bills.saveAndFlush(bill).getId();
        jdbc.update("UPDATE utility_charges SET bill_id=? WHERE id=?", fixtureBill, charge);
        return fixtureBill;
    }

    private long countBills() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM bills", Long.class);
    }

    private String account(String role) {
        String username = prefix + "-" + role;
        jdbc.update("INSERT INTO users (name,password,role,activation) VALUES (?,?,?,1)", username, "fixture-unused", role);
        return tokenFor(jwt, jdbc, username, "ROLE_" + role);
    }

    private long apartment(String suffix) {
        long id = insert("INSERT INTO apartments (apartment_number,room_number) VALUES (?,'1')", prefix + suffix);
        apartments.add(id);
        return id;
    }

    private long household(long apartment, String suffix, LocalDate start, LocalDate end) {
        long id = insert("INSERT INTO households (apartment_id,household_code,start_date,end_date) VALUES (?,?,?,?)",
                apartment, prefix + suffix, start, end);
        households.add(id);
        return id;
    }

    private long resident(long householdId) {
        long id = insert("INSERT INTO residents (full_name,email) VALUES (?,?)",
                prefix + " Resident", prefix.toLowerCase(Locale.ROOT) + "-resident@test.local");
        residents.add(id);
        jdbc.update("INSERT INTO memberships (household_id,resident_id,relationship_to_head,is_head,is_primary,start_date) "
                        + "VALUES (?,?,'MEMBER',1,1,?)",
                householdId, id, LocalDate.now().minusYears(1));
        return id;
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

    private static Map<String, Object> request(long household, String type, String amount) {
        return new LinkedHashMap<>(Map.of("householdId", Long.toString(household), "billingMonth", "2017-06",
                "feeTypeCode", type, "providerName", " Nhà cung cấp thử ", "providerNoticeRef", "NOTICE-SOURCE",
                "reportedAmount", amount, "receivedAt", RECEIVED));
    }

    private JsonNode expect(HttpMethod method, String path, Object payload, HttpStatus status) throws Exception {
        var response = call(method, path, payload, admin);
        assertThat(response.getStatusCode()).as("%s %s %s", method, path, response.getBody()).isEqualTo(status);
        return response.getBody() == null ? null : json.readTree(response.getBody());
    }

    private ResponseEntity<String> call(HttpMethod method, String path, Object payload, String token) {
        var headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        return http.exchange(path, method, new HttpEntity<>(payload, headers), String.class);
    }
}

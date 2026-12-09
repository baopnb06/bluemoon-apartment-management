package com.example.demo.service;

import com.example.demo.dto.FeeContributionDtos.AddParticipantRequest;
import com.example.demo.dto.FeeContributionDtos.AddParticipantsRequest;
import com.example.demo.dto.RecordPaymentRequest;
import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Household;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.HouseholdRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.YearMonth;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpStatus.CONFLICT;

@SpringBootTest
class FeeContributionServiceIntegrationTests {
    @Autowired private FeeContributionService contributions;
    @Autowired private FeeCampaignRepository campaigns;
    @Autowired private HouseholdRepository households;
    @Autowired private BillRepository bills;
    @Autowired private PaymentLedgerService ledger;
    @Autowired private FeeStatisticsService statistics;
    @Autowired private JdbcTemplate jdbc;

    private final String fixture = "FEE02-IT-" + UUID.randomUUID().toString().substring(0, 8);
    private final List<Long> apartmentIds = new ArrayList<>();
    private final List<Long> householdIds = new ArrayList<>();
    private final List<Long> residentIds = new ArrayList<>();
    private Long campaignId;
    private Long adminId;

    @BeforeEach
    void createOpenVoluntaryCampaignAndHouseholds() {
        YearMonth month = YearMonth.now().plusMonths(2);
        LocalDate startsOn = month.atDay(1);
        LocalDate endsOn = month.atEndOfMonth();

        for (int i = 1; i <= 2; i++) {
            String apartmentNumber = fixture + "-APT-" + i;
            jdbc.update("INSERT INTO apartments (apartment_number, room_number, area, status, type) "
                            + "VALUES (?, ?, 80.50, 'OCCUPIED', 'STANDARD')",
                    apartmentNumber, Integer.toString(i));
            Long apartmentId = jdbc.queryForObject(
                    "SELECT id FROM apartments WHERE apartment_number = ?", Long.class, apartmentNumber);
            apartmentIds.add(apartmentId);

            Household household = new Household();
            household.setApartmentId(apartmentId);
            household.setHouseholdCode(fixture + "-HH-" + i);
            household.setStartDate(startsOn);
            householdIds.add(households.saveAndFlush(household).getId());
        }

        FeeCampaign campaign = new FeeCampaign();
        campaign.setFeeTypeCode("CONTRIBUTION");
        campaign.setCampaignCode(fixture + "-CAMPAIGN");
        campaign.setName("Voluntary contribution integration test");
        campaign.setBillingMonth(month.atDay(1));
        campaign.setStartsOn(startsOn);
        campaign.setEndsOn(endsOn);
        campaign.setDueDate(null);
        campaign.setObligation(FeeObligation.VOLUNTARY);
        campaign.setCalculationBasis(CalculationBasis.OPEN_CONTRIBUTION);
        campaign.setUnitPrice(null);
        campaign.setTargetAmount(null);
        campaign.setStatus(FeeCampaignStatus.OPEN);
        campaignId = campaigns.saveAndFlush(campaign).getId();
    }

    @AfterEach
    void removeFixture() {
        if (campaignId != null) {
            jdbc.update("DELETE FROM payments WHERE bill_id IN (SELECT id FROM bills WHERE campaign_id = ?)", campaignId);
            jdbc.update("DELETE FROM notifications WHERE campaign_id = ?", campaignId);
            jdbc.update("DELETE FROM bills WHERE campaign_id = ?", campaignId);
            campaigns.deleteById(campaignId);
        }
        for (Long householdId : householdIds) {
            jdbc.update("DELETE FROM memberships WHERE household_id = ?", householdId);
            households.deleteById(householdId);
        }
        if (adminId != null) jdbc.update("DELETE FROM users WHERE id = ?", adminId);
        for (Long residentId : residentIds) jdbc.update("DELETE FROM residents WHERE id = ?", residentId);
        for (Long apartmentId : apartmentIds) jdbc.update("DELETE FROM apartments WHERE id = ?", apartmentId);
    }

    @Test
    void addsMultipleParticipantsAndRetryReturnsExistingWithoutCreatingDebt() {
        var request = new AddParticipantsRequest(householdIds);
        var created = contributions.addParticipants(campaignId, request);
        var retried = contributions.addParticipants(campaignId, request);

        assertThat(created.createdCount()).isEqualTo(2);
        assertThat(created.existingCount()).isZero();
        assertThat(retried.createdCount()).isZero();
        assertThat(retried.existingCount()).isEqualTo(2);
        assertThat(bills.countByCampaignId(campaignId)).isEqualTo(2);

        var issuedBills = bills.findByCampaignIdOrderByIdDesc(campaignId);
        assertThat(issuedBills).allSatisfy(bill -> {
            assertThat(bill.getObligation()).isEqualTo(FeeObligation.VOLUNTARY);
            assertThat(bill.getCalculationBasis()).isEqualTo(CalculationBasis.OPEN_CONTRIBUTION);
            assertThat(bill.getAmountDue()).isNull();
            assertThat(bill.getAmount()).isZero();
            assertThat(bill.getSourceKey()).isEqualTo(
                    "FEE02:" + campaignId + ":HOUSEHOLD:" + bill.getHouseholdId());
        });

        var overview = contributions.getOverview(campaignId);
        assertThat(overview.participantCount()).isEqualTo(2);
        assertThat(overview.totalContributed()).isZero();
        assertThat(overview.participants()).allSatisfy(participant -> {
            assertThat(participant.contributionStatus()).isEqualTo("NO_TRANSACTION");
            assertThat(participant.payments()).isEmpty();
        });
        var participantOptions = contributions.participantOptions(campaignId, null);
        assertThat(participantOptions).allSatisfy(option ->
                assertThat(householdIds).doesNotContain(option.householdId()));
    }

    @Test
    void recordsPositiveOpenContributionsOncePerKeyWithoutCreatingDebt() {
        long householdId = householdIds.get(0);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        LocalDate paidOn = today.withDayOfMonth(1).minusDays(1);
        jdbc.update("UPDATE households SET start_date = ? WHERE id = ?", paidOn, householdId);
        long payer = createResident("payer");
        long outsider = createResident("outsider");
        jdbc.update("""
                INSERT INTO memberships (household_id, resident_id, relationship_to_head, is_head, is_primary, start_date)
                VALUES (?, ?, 'Head', 1, 1, ?)
                """, householdId, payer, paidOn);
        jdbc.update("INSERT INTO users (name, password, role) VALUES (?, 'test-only-hash-not-used', 'ADMIN')", fixture);
        adminId = jdbc.queryForObject("SELECT id FROM users WHERE name = ?", Long.class, fixture);
        var actor = new AccountPrincipal(adminId, null, fixture, "ADMIN", true);
        long billId = contributions.addParticipant(campaignId, new AddParticipantRequest(householdId)).billId();

        assertThatThrownBy(() -> ledger.record(contribution(billId, outsider, "35000", "outsider"), actor))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(contributions.getOverview(campaignId).totalContributed()).isZero();

        var first = contribution(billId, payer, "35000", "first", paidOn);
        var attempt = CompletableFuture.supplyAsync(() -> ledger.record(first, actor).getId());
        var payment = ledger.record(first, actor);
        assertThat(payment.getId()).isEqualTo(attempt.join());
        assertThat(payment.getPaidAt()).isEqualTo(paidOn.atStartOfDay());
        assertThat(payment.getRecordedAt().toLocalDate()).isEqualTo(today);
        assertThatThrownBy(() -> ledger.record(contribution(billId, payer, "35000", "first", today), actor))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ledger.record(contribution(billId, payer, "15000", "future", today.plusDays(1)), actor))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ledger.record(contribution(billId, payer, "36000", "first"), actor))
                .isInstanceOf(IllegalStateException.class);
        ledger.record(contribution(billId, payer, "15000", "second"), actor);

        assertThat(bills.findById(billId).orElseThrow().getAmountDue()).isNull();
        var overview = contributions.getOverview(campaignId);
        assertThat(overview.successfulPaymentCount()).isEqualTo(2);
        assertThat(overview.totalContributed()).isEqualByComparingTo("50000");
        var report = statistics.report(null, null, campaignId, null, householdId);
        assertThat((BigDecimal) report.get("verifiedCollected")).isEqualByComparingTo("50000");
        assertThat((BigDecimal) report.get("mandatoryDebt")).isZero();
        var dayReport = statistics.report(null, null, paidOn, campaignId, null, householdId);
        assertThat((BigDecimal) dayReport.get("verifiedCollected")).isEqualByComparingTo("35000");
        var monthReport = statistics.report(null, YearMonth.from(paidOn).toString(), campaignId, null, householdId);
        assertThat((BigDecimal) monthReport.get("verifiedCollected")).isEqualByComparingTo("35000");
    }

    private long createResident(String suffix) {
        String email = fixture + "-" + suffix + "@example.invalid";
        jdbc.update("INSERT INTO residents (full_name, email) VALUES (?, ?)", suffix, email);
        long id = jdbc.queryForObject("SELECT id FROM residents WHERE email = ?", Long.class, email);
        residentIds.add(id);
        return id;
    }

    private RecordPaymentRequest contribution(long billId, long payer, String amount, String key) {
        return contribution(billId, payer, amount, key, null);
    }

    private RecordPaymentRequest contribution(long billId, long payer, String amount, String key, LocalDate paidOn) {
        return new RecordPaymentRequest(billId, null, payer, new BigDecimal(amount), PaymentMethod.CASH,
                PaymentChannel.CASH, fixture + "-" + key, null, null, paidOn);
    }

    @Test
    void batchRollsBackAllNewParticipantsIfOneHouseholdIsMissing() {
        assertThatThrownBy(() -> contributions.addParticipants(
                campaignId, new AddParticipantsRequest(List.of(householdIds.get(0), Long.MAX_VALUE))))
                .isInstanceOf(ResponseStatusException.class);

        assertThat(bills.countByCampaignId(campaignId)).isZero();
    }

    @Test
    void refusesNewParticipantWhenCampaignIsClosed() {
        FeeCampaign campaign = campaigns.findById(campaignId).orElseThrow();
        campaign.setStatus(FeeCampaignStatus.CLOSED);
        campaigns.saveAndFlush(campaign);

        assertThatThrownBy(() -> contributions.addParticipant(
                campaignId, new AddParticipantRequest(householdIds.get(0))))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode()).isEqualTo(CONFLICT));
        assertThat(bills.countByCampaignId(campaignId)).isZero();
    }
}

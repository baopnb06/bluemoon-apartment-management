package com.example.demo.service;

import com.example.demo.dto.FeeContributionDtos.AddParticipantRequest;
import com.example.demo.dto.FeeContributionDtos.AddParticipantsRequest;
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
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpStatus.CONFLICT;

@SpringBootTest
class FeeContributionServiceIntegrationTests {
    @Autowired private FeeContributionService contributions;
    @Autowired private FeeCampaignRepository campaigns;
    @Autowired private HouseholdRepository households;
    @Autowired private BillRepository bills;
    @Autowired private JdbcTemplate jdbc;

    private final String fixture = "FEE02-IT-" + UUID.randomUUID().toString().substring(0, 8);
    private final List<Long> apartmentIds = new ArrayList<>();
    private final List<Long> householdIds = new ArrayList<>();
    private Long campaignId;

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
            jdbc.update("DELETE FROM bills WHERE campaign_id = ?", campaignId);
            campaigns.deleteById(campaignId);
        }
        for (Long householdId : householdIds) households.deleteById(householdId);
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

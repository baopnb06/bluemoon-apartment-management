package com.example.demo.service;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.FeeCampaignDtos.IssueRequest;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Household;
import com.example.demo.enums.ApartmentStatus;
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
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;

@SpringBootTest
class FeeCampaignIssuanceRollbackTests {
    @Autowired private FeeCampaignIssuanceService campaignIssuance;
    @Autowired private FeeCampaignRepository campaigns;
    @SpyBean private HouseholdRepository households;
    @Autowired private BillRepository bills;
    @Autowired private JdbcTemplate jdbc;

    @SpyBean private BillIssuanceService billIssuance;

    private final String fixture = "FEE-ROLLBACK-" + UUID.randomUUID().toString().substring(0, 8);
    private final List<Long> apartmentIds = new ArrayList<>();
    private final List<Long> householdIds = new ArrayList<>();
    private Long campaignId;

    @BeforeEach
    void createCampaignWithTwoEligibleHouseholds() {
        YearMonth month = YearMonth.of(2100 + Math.floorMod(UUID.randomUUID().hashCode(), 900), 1);
        LocalDate startsOn = month.atDay(1);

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
        campaign.setFeeTypeCode("SERVICE");
        campaign.setCampaignCode(fixture + "-CAMPAIGN");
        campaign.setName("Rollback integration test");
        campaign.setBillingMonth(startsOn);
        campaign.setStartsOn(startsOn);
        campaign.setEndsOn(month.atEndOfMonth());
        campaign.setDueDate(month.plusMonths(1).atDay(1));
        campaign.setObligation(FeeObligation.MANDATORY);
        campaign.setCalculationBasis(CalculationBasis.AREA);
        campaign.setUnitPrice(new BigDecimal("13000"));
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
    void rollsBackFirstBillWhenSecondIssuanceFails() {
        doReturn(households.findAllById(householdIds)).when(households).findEffectiveOn(any(LocalDate.class));
        var preview = campaignIssuance.preview(campaignId);
        assertThat(preview.eligibleCount()).isEqualTo(2);
        AtomicInteger calls = new AtomicInteger();

        doAnswer(invocation -> {
            if (calls.incrementAndGet() == 2) {
                throw new IllegalStateException("Forced failure after the first bill was issued");
            }
            return invocation.callRealMethod();
        }).when(billIssuance).issueBill(any(IssueBillCommand.class));

        assertThatThrownBy(() -> campaignIssuance.issue(
                campaignId, new IssueRequest(preview.confirmationToken())))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Forced failure");

        assertThat(calls).hasValue(2);
        assertThat(bills.countByCampaignId(campaignId)).isZero();
    }
}

package com.example.demo.service;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.BillIssuanceDtos.IssueBillOutcome;
import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class BillIssuanceConcurrencyTests {
    @Autowired private BillIssuanceService issuance;
    @Autowired private FeeCampaignRepository campaigns;
    @Autowired private HouseholdRepository households;
    @Autowired private BillRepository bills;
    @Autowired private JdbcTemplate jdbc;

    private final String fixture = "FEE-RACE-" + UUID.randomUUID().toString().substring(0, 8);
    private Long campaignId;
    private Long householdId;
    private Long apartmentId;
    private YearMonth month;
    private IssueBillCommand command;

    @BeforeEach
    void createOpenCampaignAndHousehold() {
        int yearOffset = Math.floorMod(UUID.randomUUID().hashCode(), 900);
        int monthValue = Math.floorMod(UUID.randomUUID().hashCode(), 12) + 1;
        month = YearMonth.of(2100 + yearOffset, monthValue);
        LocalDate startsOn = month.atDay(1);
        String apartmentNumber = fixture + "-APT";
        jdbc.update("INSERT INTO apartments (apartment_number, room_number, area, status, type) VALUES (?, '1', 80.50, 'OCCUPIED', 'STANDARD')",
                apartmentNumber);
        apartmentId = jdbc.queryForObject("SELECT id FROM apartments WHERE apartment_number = ?", Long.class, apartmentNumber);

        Household household = new Household();
        household.setApartmentId(apartmentId);
        household.setHouseholdCode(fixture + "-HH");
        household.setStartDate(startsOn);
        householdId = households.saveAndFlush(household).getId();

        FeeCampaign campaign = new FeeCampaign();
        campaign.setFeeTypeCode("SERVICE");
        campaign.setCampaignCode(fixture + "-CAMPAIGN");
        campaign.setName("Concurrent issuance test");
        campaign.setBillingMonth(startsOn);
        campaign.setStartsOn(startsOn);
        campaign.setEndsOn(month.atEndOfMonth());
        campaign.setDueDate(month.plusMonths(1).atDay(1));
        campaign.setObligation(FeeObligation.MANDATORY);
        campaign.setCalculationBasis(CalculationBasis.AREA);
        campaign.setUnitPrice(new BigDecimal("13000"));
        campaign.setStatus(FeeCampaignStatus.OPEN);
        campaignId = campaigns.saveAndFlush(campaign).getId();

        command = new IssueBillCommand(
                campaignId, month, "SERVICE", householdId, apartmentId, apartmentNumber,
                null, new BigDecimal("80.50"), new BigDecimal("13000"), new BigDecimal("1046500"),
                campaign.getDueDate(), "Concurrent issuance integration test", fixture + ":SOURCE", null
        );
    }

    @AfterEach
    void removeFixture() {
        if (campaignId != null) {
            jdbc.update("DELETE FROM bills WHERE campaign_id = ?", campaignId);
            campaigns.deleteById(campaignId);
        }
        if (householdId != null) households.deleteById(householdId);
        if (apartmentId != null) jdbc.update("DELETE FROM apartments WHERE id = ?", apartmentId);
    }

    @Test
    void simultaneousRequestsForSameCampaignHouseholdCreateExactlyOneBill() throws Exception {
        var pool = Executors.newFixedThreadPool(2);
        var gate = new CyclicBarrier(2);
        try {
            var first = pool.submit(() -> issueTogether(gate));
            var second = pool.submit(() -> issueTogether(gate));
            List<IssueBillResult> results = List.of(
                    first.get(30, TimeUnit.SECONDS),
                    second.get(30, TimeUnit.SECONDS)
            );

            assertThat(results).extracting(IssueBillResult::outcome)
                    .containsExactlyInAnyOrder(IssueBillOutcome.CREATED, IssueBillOutcome.EXISTING);
            assertThat(bills.countByCampaignId(campaignId)).isEqualTo(1);
            assertThat(bills.findByCampaignIdOrderByIdDesc(campaignId)).singleElement()
                    .satisfies(bill -> {
                        assertThat(bill.getHouseholdId()).isEqualTo(householdId);
                        assertThat(bill.getAreaM2()).isEqualByComparingTo("80.50");
                        assertThat(bill.getUnitPriceSnapshot()).isEqualByComparingTo("13000");
                        assertThat(bill.getAmountDue()).isEqualByComparingTo("1046500");
                        assertThat(bill.getSourceKey()).isEqualTo(fixture + ":SOURCE");
                    });
        } finally {
            pool.shutdownNow();
        }
    }

    private IssueBillResult issueTogether(CyclicBarrier gate) throws Exception {
        gate.await(10, TimeUnit.SECONDS);
        return issuance.issueBill(command);
    }
}

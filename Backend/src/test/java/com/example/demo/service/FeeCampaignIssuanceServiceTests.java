package com.example.demo.service;

import com.example.demo.dto.FeeCampaignDtos.IssueRequest;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Household;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.HouseholdRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.CONFLICT;

class FeeCampaignIssuanceServiceTests {
    private FeeCampaignRepository campaigns;
    private HouseholdRepository households;
    private ApartmentRepository apartments;
    private BillIssuanceService billIssuance;
    private FeeCampaignIssuanceService service;
    private FeeCampaign campaign;
    private Household household;
    private Apartment apartment;

    @BeforeEach
    void setUp() {
        campaigns = mock(FeeCampaignRepository.class);
        households = mock(HouseholdRepository.class);
        apartments = mock(ApartmentRepository.class);
        billIssuance = mock(BillIssuanceService.class);
        service = new FeeCampaignIssuanceService(campaigns, households, apartments, mock(BillRepository.class), billIssuance);

        campaign = new FeeCampaign();
        campaign.setId(45L);
        campaign.setFeeTypeCode("SERVICE");
        campaign.setName("Service Dec");
        campaign.setBillingMonth(LocalDate.of(2026, 12, 1));
        campaign.setDueDate(LocalDate.of(2026, 12, 20));
        campaign.setUnitPrice(new BigDecimal("12500"));
        campaign.setCalculationBasis(CalculationBasis.AREA);
        campaign.setObligation(FeeObligation.MANDATORY);
        campaign.setStatus(FeeCampaignStatus.OPEN);

        household = new Household();
        household.setId(81L);
        household.setApartmentId(9L);
        household.setStartDate(LocalDate.of(2026, 3, 1));

        apartment = new Apartment();
        apartment.setId(9L);
        apartment.setApartmentNumber("A-901");
        apartment.setArea(80.55);
        apartment.setStatus(ApartmentStatus.OCCUPIED);

        when(campaigns.findById(45L)).thenReturn(Optional.of(campaign));
        when(campaigns.findLockedById(45L)).thenReturn(Optional.of(campaign));
        when(households.findEffectiveOn(LocalDate.of(2026, 12, 1))).thenReturn(List.of(household));
        when(apartments.findById(9L)).thenReturn(Optional.of(apartment));
    }

    @Test
    void previewsEffectiveHouseholdWithRoundedAmountAndStableSourceKey() {
        var preview = service.preview(45L);

        assertThat(preview.eligibleCount()).isEqualTo(1);
        assertThat(preview.totalAmountDue()).isEqualByComparingTo("1006875");
        assertThat(preview.items().get(0).amountDue()).isEqualByComparingTo("1006875");
        assertThat(preview.items().get(0).areaM2()).isEqualByComparingTo("80.55");
        assertThat(preview.items().get(0).sourceKey()).isEqualTo("FEE:45:HOUSEHOLD:81");
        verify(households).findEffectiveOn(LocalDate.of(2026, 12, 1));
    }

    @Test
    void previewsBothAreaChargesForEffectiveHouseholdEvenWhenApartmentIsMarkedVacant() {
        apartment.setStatus(ApartmentStatus.VACANT);
        apartment.setArea(80.0);
        campaign.setUnitPrice(new BigDecimal("8000"));
        var serviceFee = service.preview(45L);
        assertThat(serviceFee.eligibleCount()).isEqualTo(1);
        assertThat(serviceFee.totalAmountDue()).isEqualByComparingTo("640000");
        campaign.setFeeTypeCode("MANAGEMENT");
        campaign.setUnitPrice(new BigDecimal("7000"));
        var managementFee = service.preview(45L);
        assertThat(managementFee.totalAmountDue()).isEqualByComparingTo("560000");
        assertThat(serviceFee.totalAmountDue().add(managementFee.totalAmountDue()))
                .isEqualByComparingTo("1200000");

        assertThatThrownBy(() -> service.issue(45L, new IssueRequest("stale")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(CONFLICT));
        verify(billIssuance, never()).issueBill(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void excludesApartmentsWithoutAnEffectiveHousehold() {
        when(households.findEffectiveOn(LocalDate.of(2026, 12, 1))).thenReturn(List.of());
        assertThat(service.preview(45L).items()).isEmpty();
        verify(apartments, never()).findById(9L);
    }

    @Test
    void excludesAreaThatCannotBeStoredWithoutRoundingItSilently() {
        apartment.setArea(80.555);
        var preview = service.preview(45L);
        assertThat(preview.eligibleCount()).isZero();
        assertThat(preview.items().get(0).reason()).contains("2 chữ số thập phân");
    }
}

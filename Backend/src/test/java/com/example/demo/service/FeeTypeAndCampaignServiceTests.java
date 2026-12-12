package com.example.demo.service;

import com.example.demo.dto.FeeCampaignDtos.CreateRequest;
import com.example.demo.dto.FeeCampaignDtos.Summary;
import com.example.demo.dto.FeeCampaignDtos.UpdateRequest;
import com.example.demo.dto.FeeTypeDtos;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.FeeType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

class FeeTypeAndCampaignServiceTests {
    private FeeTypeRepository feeTypes;
    private FeeCampaignRepository campaigns;
    private BillRepository bills;
    private FeeTypeService feeTypeService;
    private FeeCampaignService campaignService;

    private FeeType serviceType;

    @BeforeEach
    void setUp() {
        feeTypes = mock(FeeTypeRepository.class);
        campaigns = mock(FeeCampaignRepository.class);
        bills = mock(BillRepository.class);
        feeTypeService = new FeeTypeService(feeTypes);
        campaignService = new FeeCampaignService(campaigns, feeTypes, bills);

        serviceType = new FeeType();
        serviceType.setCode("SERVICE");
        serviceType.setName("Service fee");
        serviceType.setObligation(FeeObligation.MANDATORY);
        serviceType.setCalculationBasis(CalculationBasis.AREA);
        serviceType.setActive(true);
    }

    @Test
    void feeTypeValidatesDefinitionAndRejectsDuplicates() {
        when(feeTypes.existsById("SERVICE_VIP")).thenReturn(false);
        when(feeTypes.saveAndFlush(any(FeeType.class))).thenAnswer(inv -> inv.getArgument(0));

        var created = feeTypeService.create(
                new FeeTypeDtos.CreateRequest(
                        "service_vip", "VIP Service", FeeObligation.MANDATORY, CalculationBasis.AREA, "Test", true
                ),
                1L
        );
        assertThat(created.code()).isEqualTo("SERVICE_VIP");
        assertThat(created.active()).isTrue();

        assertThatThrownBy(() -> feeTypeService.create(
                new FeeTypeDtos.CreateRequest("EXTRA_VEHICLE", "Phí xe khác", FeeObligation.MANDATORY,
                        CalculationBasis.VEHICLE_COUNT, null, true), 1L))
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> assertThat(ex.getStatusCode()).isEqualTo(BAD_REQUEST));

        assertThatThrownBy(() -> feeTypeService.create(
                new FeeTypeDtos.CreateRequest(
                        "BAD", "Invalid", FeeObligation.VOLUNTARY, CalculationBasis.AREA, null, true
                ),
                1L
        ))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(BAD_REQUEST));

        when(feeTypes.existsById("SERVICE")).thenReturn(true);
        assertThatThrownBy(() -> feeTypeService.create(
                new FeeTypeDtos.CreateRequest(
                        "SERVICE", "Dup", FeeObligation.MANDATORY, CalculationBasis.AREA, null, true
                ),
                1L
        ))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(CONFLICT));
    }

    @Test
    void createCampaignStoresFirstDayOfMonthAndRequiresExplicitPrice() {
        when(feeTypes.findById("SERVICE")).thenReturn(Optional.of(serviceType));
        when(campaigns.saveAndFlush(any(FeeCampaign.class))).thenAnswer(inv -> {
            FeeCampaign c = inv.getArgument(0);
            c.setId(15L);
            return c;
        });

        Summary summary = campaignService.create(
                new CreateRequest(
                        "service",
                        "SVC-2026-12",
                        "Service Dec 2026",
                        YearMonth.of(2026, 12),
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 31),
                        LocalDate.of(2026, 12, 15),
                        new BigDecimal("10000"),
                        null,
                        "Monthly fee"
                ),
                99L
        );

        assertThat(summary.id()).isEqualTo(15L);
        assertThat(summary.status()).isEqualTo(FeeCampaignStatus.DRAFT);
        assertThat(summary.billingMonth()).isEqualTo(YearMonth.of(2026, 12));
        assertThat(summary.unitPrice()).isEqualByComparingTo("10000");

        assertThatThrownBy(() -> campaignService.create(
                new CreateRequest(
                        "SERVICE",
                        "SVC-NO-PRICE",
                        "Missing price",
                        YearMonth.of(2026, 12),
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 31),
                        LocalDate.of(2026, 12, 15),
                        null,
                        null,
                        null
                ),
                99L
        ))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(BAD_REQUEST));
    }

    @Test
    void areaFeePricesFollowPublishedServiceAndManagementRanges() {
        when(feeTypes.findById("SERVICE")).thenReturn(Optional.of(serviceType));
        assertThatThrownBy(() -> campaignService.create(new CreateRequest(
                "SERVICE", "SVC-LOW", "Service low", YearMonth.of(2026, 12),
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 20),
                new BigDecimal("2499"), null, null), 1L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(BAD_REQUEST));

        assertThatThrownBy(() -> campaignService.create(new CreateRequest(
                "SERVICE", "SVC-HIGH", "Service high", YearMonth.of(2026, 12),
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 20),
                new BigDecimal("16501"), null, null), 1L))
                .isInstanceOf(ResponseStatusException.class);

        FeeType management = new FeeType();
        management.setCode("MANAGEMENT");
        management.setName("Management fee");
        management.setObligation(FeeObligation.MANDATORY);
        management.setCalculationBasis(CalculationBasis.AREA);
        management.setActive(true);
        when(feeTypes.findById("MANAGEMENT")).thenReturn(Optional.of(management));
        assertThatThrownBy(() -> campaignService.create(new CreateRequest(
                "MANAGEMENT", "MGT-LOW", "Management low", YearMonth.of(2026, 12),
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 20),
                new BigDecimal("6999"), null, null), 1L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(BAD_REQUEST));
    }

    @Test
    void openCampaignLocksPricingAndProtectsIssuedBillsOnTransition() {
        FeeCampaign openCampaign = new FeeCampaign();
        openCampaign.setId(20L);
        openCampaign.setFeeTypeCode("SERVICE");
        openCampaign.setCampaignCode("SVC-2026-12");
        openCampaign.setName("Service Dec");
        openCampaign.setBillingMonth(LocalDate.of(2026, 12, 1));
        openCampaign.setStartsOn(LocalDate.of(2026, 12, 1));
        openCampaign.setEndsOn(LocalDate.of(2026, 12, 31));
        openCampaign.setDueDate(LocalDate.of(2026, 12, 15));
        openCampaign.setObligation(FeeObligation.MANDATORY);
        openCampaign.setCalculationBasis(CalculationBasis.AREA);
        openCampaign.setUnitPrice(new BigDecimal("10000"));
        openCampaign.setStatus(FeeCampaignStatus.OPEN);

        when(campaigns.findLockedById(20L)).thenReturn(Optional.of(openCampaign));
        when(bills.countByCampaignId(20L)).thenReturn(3L);
        when(feeTypes.findById("SERVICE")).thenReturn(Optional.of(serviceType));
        when(bills.summarizeByCampaignIds(List.of(20L))).thenReturn(List.of());
        when(campaigns.saveAndFlush(any(FeeCampaign.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> campaignService.update(
                20L,
                new UpdateRequest(
                        "SERVICE",
                        "SVC-2026-12",
                        "Service Dec",
                        YearMonth.of(2026, 12),
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 31),
                        LocalDate.of(2026, 12, 15),
                        new BigDecimal("12000"),
                        null,
                        null
                )
        ))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(CONFLICT));

        assertThatThrownBy(() -> campaignService.transitionStatus(20L, FeeCampaignStatus.CANCELLED))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(CONFLICT));

        Summary closed = campaignService.transitionStatus(20L, FeeCampaignStatus.CLOSED);
        assertThat(closed.status()).isEqualTo(FeeCampaignStatus.CLOSED);
    }
}

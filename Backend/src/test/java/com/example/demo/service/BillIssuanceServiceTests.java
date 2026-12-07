package com.example.demo.service;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.BillIssuanceDtos.IssueBillOutcome;
import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Household;
import com.example.demo.entity.UtilityCharge;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.UtilityChargeRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

class BillIssuanceServiceTests {
    private static final YearMonth MONTH = YearMonth.of(2026, 12);
    private static final LocalDate MONTH_START = LocalDate.of(2026, 12, 1);
    private static final LocalDate DUE_DATE = LocalDate.of(2026, 12, 15);

    private FeeCampaignRepository campaigns;
    private BillRepository bills;
    private ApartmentRepository apartments;
    private UtilityChargeRepository utilityCharges;
    private NotificationService notificationService;
    private EntityManager entities;
    private BillIssuanceServiceImpl service;

    private FeeCampaign areaCampaign;
    private Household household;
    private Apartment apartment;

    @BeforeEach
    void setUp() {
        campaigns = mock(FeeCampaignRepository.class);
        bills = mock(BillRepository.class);
        apartments = mock(ApartmentRepository.class);
        utilityCharges = mock(UtilityChargeRepository.class);
        notificationService = mock(NotificationService.class);
        entities = mock(EntityManager.class);

        PlatformTransactionManager txManager = new PlatformTransactionManager() {
            @Override
            public org.springframework.transaction.TransactionStatus getTransaction(TransactionDefinition definition) {
                return new SimpleTransactionStatus();
            }

            @Override
            public void commit(org.springframework.transaction.TransactionStatus status) {}

            @Override
            public void rollback(org.springframework.transaction.TransactionStatus status) {}
        };

        service = new BillIssuanceServiceImpl(
                campaigns, bills, apartments, utilityCharges, notificationService, entities, txManager
        );

        areaCampaign = new FeeCampaign();
        areaCampaign.setId(10L);
        areaCampaign.setFeeTypeCode("SERVICE");
        areaCampaign.setCampaignCode("SVC-2026-12");
        areaCampaign.setName("Service Dec 2026");
        areaCampaign.setBillingMonth(MONTH_START);
        areaCampaign.setStartsOn(MONTH_START);
        areaCampaign.setEndsOn(LocalDate.of(2026, 12, 31));
        areaCampaign.setDueDate(DUE_DATE);
        areaCampaign.setObligation(FeeObligation.MANDATORY);
        areaCampaign.setCalculationBasis(CalculationBasis.AREA);
        areaCampaign.setUnitPrice(new BigDecimal("12500"));
        areaCampaign.setStatus(FeeCampaignStatus.OPEN);

        apartment = new Apartment();
        apartment.setId(100L);
        apartment.setApartmentNumber("A1201");
        apartment.setArea(80.55);

        household = new Household();
        household.setId(200L);
        household.setApartmentId(100L);
        household.setHouseholdCode("HH-A1201");
        household.setStartDate(LocalDate.of(2026, 1, 1));

        when(campaigns.findLockedById(10L)).thenReturn(Optional.of(areaCampaign));
        when(entities.find(Household.class, 200L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(household);
        when(apartments.findById(100L)).thenReturn(Optional.of(apartment));
    }

    @Test
    void issuesAreaBillWithHalfUpRoundingAndSnapshots() {
        when(bills.findLockedBySourceKey("FEE01:CAMPAIGN:10:HOUSEHOLD:200")).thenReturn(Optional.empty());
        when(bills.findLockedByCampaignIdAndHouseholdId(10L, 200L)).thenReturn(Optional.empty());
        AtomicLong seq = new AtomicLong(500L);
        when(bills.saveAndFlush(any(Bill.class))).thenAnswer(inv -> {
            Bill saved = inv.getArgument(0);
            saved.setId(seq.incrementAndGet());
            return saved;
        });

        // 80.55 * 12500 = 1006875.00
        IssueBillCommand cmd = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, 100L, "A1201",
                null, new BigDecimal("80.55"), new BigDecimal("12500"),
                new BigDecimal("1006875"), DUE_DATE, "Service fee Dec 2026",
                "FEE01:CAMPAIGN:10:HOUSEHOLD:200", null
        );

        IssueBillResult result = service.issueBill(cmd);

        assertThat(result.outcome()).isEqualTo(IssueBillOutcome.CREATED);
        assertThat(result.billId()).isEqualTo(501L);
        assertThat(result.amountDue()).isEqualByComparingTo("1006875");

        var captor = org.mockito.ArgumentCaptor.forClass(Bill.class);
        verify(bills).saveAndFlush(captor.capture());
        Bill persisted = captor.getValue();
        assertThat(persisted.getAreaM2()).isEqualByComparingTo("80.55");
        assertThat(persisted.getUnitPriceSnapshot()).isEqualByComparingTo("12500");
        assertThat(persisted.getAmountDue()).isEqualByComparingTo("1006875");
        assertThat(persisted.getAmount()).isEqualTo(1006875.0d);
        assertThat(persisted.getBillType()).isEqualTo(BillType.SERVICE_COST);
        assertThat(persisted.getStatus()).isEqualTo(BillStatus.UNPAID);
    }

    @Test
    void roundsHalfUpOnHalfVndBoundary() {
        areaCampaign.setUnitPrice(new BigDecimal("10001"));
        when(bills.findLockedBySourceKey("FEE01:HALF_UP")).thenReturn(Optional.empty());
        when(bills.findLockedByCampaignIdAndHouseholdId(10L, 200L)).thenReturn(Optional.empty());
        when(bills.saveAndFlush(any(Bill.class))).thenAnswer(inv -> {
            Bill saved = inv.getArgument(0);
            saved.setId(502L);
            return saved;
        });

        // 50.005 -> rejected because > 2 decimals; use 50.05 * 10001 = 500550.05 -> 500550;
        // 50.05 * 10010 = 501000.50 -> 501001 (HALF_UP)
        areaCampaign.setUnitPrice(new BigDecimal("10010"));
        IssueBillCommand cmd = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, null, null,
                null, new BigDecimal("50.05"), new BigDecimal("10010"),
                new BigDecimal("501001"), null, null,
                "FEE01:HALF_UP", null
        );

        IssueBillResult result = service.issueBill(cmd);
        assertThat(result.amountDue()).isEqualByComparingTo("501001");
    }

    @Test
    void returnsExistingOnIdempotentRetryWithIdenticalPayload() {
        Bill existing = existingAreaBill(501L, "FEE01:CAMPAIGN:10:HOUSEHOLD:200", new BigDecimal("1006875"));
        when(bills.findLockedBySourceKey("FEE01:CAMPAIGN:10:HOUSEHOLD:200")).thenReturn(Optional.of(existing));

        IssueBillCommand retry = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, 100L, "A1201",
                null, new BigDecimal("80.550"), new BigDecimal("12500"),
                new BigDecimal("1006875"), DUE_DATE, "Service fee Dec 2026",
                "FEE01:CAMPAIGN:10:HOUSEHOLD:200", null
        );

        IssueBillResult result = service.issueBill(retry);
        assertThat(result.outcome()).isEqualTo(IssueBillOutcome.EXISTING);
        assertThat(result.billId()).isEqualTo(501L);
        verify(bills, never()).saveAndFlush(any());
    }

    @Test
    void rejectsSameSourceKeyWithDifferentPayloadWithConflict() {
        Bill existing = existingAreaBill(501L, "FEE01:CAMPAIGN:10:HOUSEHOLD:200", new BigDecimal("1006875"));
        when(bills.findLockedBySourceKey("FEE01:CAMPAIGN:10:HOUSEHOLD:200")).thenReturn(Optional.of(existing));

        areaCampaign.setUnitPrice(new BigDecimal("13000"));
        IssueBillCommand modified = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, 100L, "A1201",
                null, new BigDecimal("80.55"), new BigDecimal("13000"),
                new BigDecimal("1047150"), DUE_DATE, "Service fee Dec 2026",
                "FEE01:CAMPAIGN:10:HOUSEHOLD:200", null
        );

        assertThatThrownBy(() -> service.issueBill(modified))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(CONFLICT));
        verify(bills, never()).saveAndFlush(any());
    }

    @Test
    void rejectsDuplicateCampaignHouseholdWithDifferentSourceKey() {
        Bill existing = existingAreaBill(501L, "FEE01:CAMPAIGN:10:HOUSEHOLD:200", new BigDecimal("1006875"));
        when(bills.findLockedBySourceKey("FEE01:ALT")).thenReturn(Optional.empty());
        when(bills.findLockedByCampaignIdAndHouseholdId(10L, 200L)).thenReturn(Optional.of(existing));

        IssueBillCommand cmd = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, 100L, "A1201",
                null, new BigDecimal("80.55"), new BigDecimal("12500"),
                new BigDecimal("1006875"), DUE_DATE, "Service fee Dec 2026",
                "FEE01:ALT", null
        );

        assertThatThrownBy(() -> service.issueBill(cmd))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(CONFLICT));
    }

    @Test
    void rejectsNonOpenCampaignForNewBill() {
        areaCampaign.setStatus(FeeCampaignStatus.DRAFT);
        when(bills.findLockedBySourceKey("FEE01:NEW")).thenReturn(Optional.empty());
        when(bills.findLockedByCampaignIdAndHouseholdId(10L, 200L)).thenReturn(Optional.empty());

        IssueBillCommand cmd = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, 100L, "A1201",
                null, new BigDecimal("80.55"), new BigDecimal("12500"),
                new BigDecimal("1006875"), DUE_DATE, null,
                "FEE01:NEW", null
        );

        assertThatThrownBy(() -> service.issueBill(cmd))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(CONFLICT));
    }

    @Test
    void rejectsMismatchedFormulaOrInvalidAreaScale() {
        IssueBillCommand wrongAmount = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, 100L, "A1201",
                null, new BigDecimal("80.55"), new BigDecimal("12500"),
                new BigDecimal("999999"), DUE_DATE, null,
                "FEE01:BAD", null
        );
        assertThatThrownBy(() -> service.issueBill(wrongAmount))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(BAD_REQUEST));

        IssueBillCommand tooManyDecimals = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, 100L, "A1201",
                null, new BigDecimal("80.555"), new BigDecimal("12500"),
                new BigDecimal("1006938"), DUE_DATE, null,
                "FEE01:BAD2", null
        );
        assertThatThrownBy(() -> service.issueBill(tooManyDecimals))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(BAD_REQUEST));
    }

    @Test
    void linksUtilityChargeAtomicallyOnProviderAmountBill() {
        FeeCampaign elecCampaign = new FeeCampaign();
        elecCampaign.setId(11L);
        elecCampaign.setFeeTypeCode("ELECTRICITY");
        elecCampaign.setBillingMonth(MONTH_START);
        elecCampaign.setStartsOn(MONTH_START);
        elecCampaign.setEndsOn(LocalDate.of(2026, 12, 31));
        elecCampaign.setDueDate(DUE_DATE);
        elecCampaign.setObligation(FeeObligation.MANDATORY);
        elecCampaign.setCalculationBasis(CalculationBasis.PROVIDER_AMOUNT);
        elecCampaign.setStatus(FeeCampaignStatus.OPEN);

        UtilityCharge charge = new UtilityCharge();
        charge.setId(300L);
        charge.setHouseholdId(200L);
        charge.setFeeTypeCode("ELECTRICITY");
        charge.setBillingMonth(MONTH_START);
        charge.setReportedAmount(new BigDecimal("450000"));

        when(campaigns.findLockedById(11L)).thenReturn(Optional.of(elecCampaign));
        when(utilityCharges.findLockedById(300L)).thenReturn(Optional.of(charge));
        when(bills.findLockedBySourceKey("UTL01:CHARGE:300")).thenReturn(Optional.empty());
        when(bills.findLockedByCampaignIdAndHouseholdId(11L, 200L)).thenReturn(Optional.empty());
        when(bills.saveAndFlush(any(Bill.class))).thenAnswer(inv -> {
            Bill saved = inv.getArgument(0);
            saved.setId(601L);
            return saved;
        });

        IssueBillCommand cmd = new IssueBillCommand(
                11L, MONTH, "ELECTRICITY", 200L, 100L, "A1201",
                null, null, null, new BigDecimal("450000"), DUE_DATE,
                "Electricity Dec 2026", "UTL01:CHARGE:300", 300L
        );

        IssueBillResult result = service.issueBill(cmd);
        assertThat(result.outcome()).isEqualTo(IssueBillOutcome.CREATED);
        assertThat(charge.getBillId()).isEqualTo(601L);
        verify(utilityCharges).saveAndFlush(charge);
    }

    @Test
    void resolvesUniqueConstraintRaceToExistingWhenPayloadMatches() {
        Bill winner = existingAreaBill(701L, "FEE01:RACE", new BigDecimal("1006875"));
        when(bills.findLockedBySourceKey("FEE01:RACE")).thenReturn(Optional.empty());
        when(bills.findLockedByCampaignIdAndHouseholdId(10L, 200L)).thenReturn(Optional.empty());
        when(bills.saveAndFlush(any(Bill.class)))
                .thenThrow(new DataIntegrityViolationException("dup", new SQLException("Duplicate", "23000", 1062)));

        when(campaigns.findById(10L)).thenReturn(Optional.of(areaCampaign));
        when(entities.find(Household.class, 200L)).thenReturn(household);
        when(bills.findBySourceKey("FEE01:RACE")).thenReturn(Optional.of(winner));

        IssueBillCommand cmd = new IssueBillCommand(
                10L, MONTH, "SERVICE", 200L, 100L, "A1201",
                null, new BigDecimal("80.55"), new BigDecimal("12500"),
                new BigDecimal("1006875"), DUE_DATE, "Service fee Dec 2026",
                "FEE01:RACE", null
        );

        IssueBillResult result = service.issueBill(cmd);
        assertThat(result.outcome()).isEqualTo(IssueBillOutcome.EXISTING);
        assertThat(result.billId()).isEqualTo(701L);
    }

    private Bill existingAreaBill(Long id, String sourceKey, BigDecimal amountDue) {
        Bill existing = new Bill();
        existing.setId(id);
        existing.setCampaignId(10L);
        existing.setHouseholdId(200L);
        existing.setApartmentNumber("A1201");
        existing.setObligation(FeeObligation.MANDATORY);
        existing.setCalculationBasis(CalculationBasis.AREA);
        existing.setAreaM2(new BigDecimal("80.55"));
        existing.setUnitPriceSnapshot(new BigDecimal("12500"));
        existing.setAmountDue(amountDue);
        existing.setDueDate(DUE_DATE);
        existing.setDescription("Service fee Dec 2026");
        existing.setSourceKey(sourceKey);
        return existing;
    }
}

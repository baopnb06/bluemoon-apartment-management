package com.example.demo.repository;

import com.example.demo.entity.FeeCampaign;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FeeCampaignRepository extends JpaRepository<FeeCampaign, Long> {
    List<FeeCampaign> findByBillingMonthAndFeeTypeCode(LocalDate billingMonth, String feeTypeCode);

    List<FeeCampaign> findByObligationAndStatusOrderByBillingMonthDescIdDesc(
            FeeObligation obligation,
            FeeCampaignStatus status
    );

    List<FeeCampaign> findByBillingMonthInAndFeeTypeCodeInAndObligation(
            Collection<LocalDate> months, Collection<String> feeTypeCodes, FeeObligation obligation);

    @Query("""
            select c.id from FeeCampaign c
            where c.billingMonth = :month and c.feeTypeCode = :code
              and c.obligation = :obligation and c.calculationBasis = :basis
            """)
    Optional<Long> findMonthlyCampaignId(@Param("month") LocalDate month, @Param("code") String code,
                                         @Param("obligation") FeeObligation obligation,
                                         @Param("basis") CalculationBasis basis);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM FeeCampaign c WHERE c.id = :id")
    Optional<FeeCampaign> findLockedById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select c from FeeCampaign c
            where c.billingMonth = :month and c.feeTypeCode in :codes and c.obligation = :obligation
            order by c.id
            """)
    List<FeeCampaign> lockMonthlyCampaigns(@Param("month") LocalDate month, @Param("codes") Collection<String> codes,
                                           @Param("obligation") FeeObligation obligation);

    boolean existsByCampaignCodeIgnoreCase(String campaignCode);

    boolean existsByCampaignCodeIgnoreCaseAndIdNot(String campaignCode, Long id);

    boolean existsByFeeTypeCodeAndBillingMonthAndObligation(
            String feeTypeCode,
            LocalDate billingMonth,
            FeeObligation obligation
    );

    boolean existsByFeeTypeCodeAndBillingMonthAndObligationAndIdNot(
            String feeTypeCode,
            LocalDate billingMonth,
            FeeObligation obligation,
            Long id
    );

    @Query("""
            SELECT c FROM FeeCampaign c
            WHERE (:billingMonth IS NULL OR c.billingMonth = :billingMonth)
              AND (:feeTypeCode IS NULL OR c.feeTypeCode = :feeTypeCode)
              AND (:status IS NULL OR c.status = :status)
              AND (:obligation IS NULL OR c.obligation = :obligation)
              AND (:internal IS NULL OR :internal = TRUE AND c.calculationBasis = 'PROVIDER_AMOUNT' AND c.feeTypeCode NOT IN :utilityCodes
                   OR :internal = FALSE AND (c.calculationBasis <> 'PROVIDER_AMOUNT' OR c.feeTypeCode IN :utilityCodes))
              AND (:keyword IS NULL OR LOWER(c.campaignCode) LIKE CONCAT('%', :keyword, '%')
                   OR LOWER(c.name) LIKE CONCAT('%', :keyword, '%'))
            ORDER BY c.billingMonth DESC, c.id DESC
            """)
    Page<FeeCampaign> search(
            @Param("billingMonth") LocalDate billingMonth,
            @Param("feeTypeCode") String feeTypeCode,
            @Param("status") FeeCampaignStatus status,
            @Param("obligation") FeeObligation obligation,
            @Param("keyword") String keyword,
            @Param("internal") Boolean internal,
            @Param("utilityCodes") Collection<String> utilityCodes,
            Pageable pageable
    );
}

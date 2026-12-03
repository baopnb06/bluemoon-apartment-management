package com.example.demo.repository;

import com.example.demo.entity.FeeCampaign;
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
import java.util.List;
import java.util.Optional;

public interface FeeCampaignRepository extends JpaRepository<FeeCampaign, Long> {
    List<FeeCampaign> findByBillingMonthAndFeeTypeCode(LocalDate billingMonth, String feeTypeCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM FeeCampaign c WHERE c.id = :id")
    Optional<FeeCampaign> findLockedById(@Param("id") Long id);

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
            Pageable pageable
    );
}

package com.example.demo.repository;

import com.example.demo.entity.UtilityCharge;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface UtilityChargeRepository extends JpaRepository<UtilityCharge, Long> {
    Optional<UtilityCharge> findByHouseholdIdAndFeeTypeCodeAndBillingMonth(Long householdId, String feeTypeCode, LocalDate billingMonth);

    interface Row {
        UtilityCharge getCharge();
        String getHouseholdCode();
        String getApartmentNumber();
    }

    interface HouseholdTypeTotal {
        Long getHouseholdId();
        String getHouseholdCode();
        String getApartmentNumber();
        String getFeeTypeCode();
        long getChargeCount();
        BigDecimal getAmount();
    }

    interface IssuanceSource {
        Long getHouseholdId();
        String getFeeTypeCode();
        LocalDate getBillingMonth();
        BigDecimal getReportedAmount();
    }

    String CHARGE_CONTEXT = """
            from UtilityCharge u join Household h on h.id = u.householdId
            join Apartment a on a.id = h.apartmentId
            """;

    String FILTERS = """
            where (:month is null or u.billingMonth = :month)
              and (:householdId is null or u.householdId = :householdId)
              and (:feeType is null or u.feeTypeCode = :feeType)
              and (:issued is null or (:issued = true and u.billId is not null)
                   or (:issued = false and u.billId is null))
              and (:query is null or locate(lower(:query), lower(h.householdCode)) > 0
                   or locate(lower(:query), lower(a.apartmentNumber)) > 0
                   or locate(lower(:query), lower(u.providerName)) > 0
                   or locate(lower(:query), lower(u.providerNoticeRef)) > 0)
            """;

    String ROW = "select u as charge, h.householdCode as householdCode, a.apartmentNumber as apartmentNumber ";

    @Query(value = ROW + CHARGE_CONTEXT + FILTERS + " order by u.billingMonth desc, u.id desc",
            countQuery = "select count(u) " + CHARGE_CONTEXT + FILTERS)
    Page<Row> search(@Param("month") LocalDate month, @Param("householdId") Long householdId,
                     @Param("feeType") String feeType, @Param("issued") Boolean issued,
                     @Param("query") String query, Pageable page);

    @Query(ROW + CHARGE_CONTEXT + " where u.id = :id")
    Optional<Row> detail(@Param("id") long id);

    @Query("""
            select h.id as householdId, h.householdCode as householdCode, a.apartmentNumber as apartmentNumber,
                u.feeTypeCode as feeTypeCode, count(u) as chargeCount, sum(u.reportedAmount) as amount
            """ + CHARGE_CONTEXT + FILTERS + """
            group by h.id, h.householdCode, a.apartmentNumber, u.feeTypeCode
            order by h.householdCode, h.id, u.feeTypeCode
            """)
    List<HouseholdTypeTotal> totals(@Param("month") LocalDate month, @Param("householdId") Long householdId,
                                    @Param("feeType") String feeType, @Param("issued") Boolean issued,
                                    @Param("query") String query);

    @Query("select count(u) " + CHARGE_CONTEXT + FILTERS + """
            and u.billId is null and exists (
                select 1 from FeeCampaign c where c.billingMonth = u.billingMonth and c.feeTypeCode = u.feeTypeCode
                    and c.obligation = com.example.demo.enums.FeeObligation.MANDATORY
                    and c.calculationBasis = com.example.demo.enums.CalculationBasis.PROVIDER_AMOUNT
                    and c.status = com.example.demo.enums.FeeCampaignStatus.OPEN
            )
            """)
    long countReadyToIssue(@Param("month") LocalDate month, @Param("householdId") Long householdId,
                           @Param("feeType") String feeType, @Param("issued") Boolean issued,
                           @Param("query") String query);

    @Query("""
            select u.householdId as householdId, u.feeTypeCode as feeTypeCode,
                u.billingMonth as billingMonth, u.reportedAmount as reportedAmount
            from UtilityCharge u where u.id = :id
            """)
    Optional<IssuanceSource> findIssuanceSource(@Param("id") long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UtilityCharge u where u.id = :id")
    Optional<UtilityCharge> findLockedById(@Param("id") Long id);

    @Query(value = """
            SELECT id FROM utility_charges
            WHERE household_id = :householdId
              AND (LAST_DAY(billing_month) < :newStart
                   OR (:newEnd IS NOT NULL AND billing_month >= :newEnd))
            ORDER BY id LIMIT 1 FOR UPDATE
            """, nativeQuery = true)
    List<Long> lockConflictingForHousehold(long householdId, LocalDate newStart, LocalDate newEnd);
}

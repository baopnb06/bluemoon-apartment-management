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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from UtilityCharge u where u.id = :id")
    Optional<UtilityCharge> findLockedById(@Param("id") Long id);
}

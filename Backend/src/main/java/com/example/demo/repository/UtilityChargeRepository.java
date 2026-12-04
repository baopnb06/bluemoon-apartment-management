package com.example.demo.repository;

import com.example.demo.entity.UtilityCharge;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface UtilityChargeRepository extends JpaRepository<UtilityCharge, Long> {
    Optional<UtilityCharge> findByHouseholdIdAndFeeTypeCodeAndBillingMonth(Long householdId, String feeTypeCode, LocalDate billingMonth);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM UtilityCharge u WHERE u.id = :id")
    Optional<UtilityCharge> findLockedById(@Param("id") Long id);
}

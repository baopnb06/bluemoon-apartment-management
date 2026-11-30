package com.example.demo.repository;

import com.example.demo.entity.UtilityCharge;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface UtilityChargeRepository extends JpaRepository<UtilityCharge, Long> {
    Optional<UtilityCharge> findByHouseholdIdAndFeeTypeCodeAndBillingMonth(Long householdId, String feeTypeCode, LocalDate billingMonth);
}

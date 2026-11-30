package com.example.demo.repository;

import com.example.demo.entity.FeeCampaign;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface FeeCampaignRepository extends JpaRepository<FeeCampaign, Long> {
    List<FeeCampaign> findByBillingMonthAndFeeTypeCode(LocalDate billingMonth, String feeTypeCode);
}

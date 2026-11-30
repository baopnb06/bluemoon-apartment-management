package com.example.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "utility_charges")
@Getter
@Setter
public class UtilityCharge {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "household_id", nullable = false)
    private Long householdId;

    @Column(name = "fee_type_code", nullable = false, length = 32)
    private String feeTypeCode;

    @Column(name = "billing_month", nullable = false)
    private LocalDate billingMonth;

    @Column(name = "provider_name", length = 120)
    private String providerName;

    @Column(name = "provider_notice_ref", length = 120)
    private String providerNoticeRef;

    @Column(name = "reported_amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal reportedAmount;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    @Column(name = "bill_id")
    private Long billId;
}

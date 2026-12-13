package com.example.demo.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

public final class UtilityDtos {
    private UtilityDtos() {}

    public enum FeeType { ELECTRICITY, WATER, INTERNET }

    public record CreateCharge(String householdId, String billingMonth, String feeTypeCode,
                               String providerName, String providerNoticeRef, BigDecimal reportedAmount,
                               String receivedAt) {}

    public record Notice(String providerName, String providerNoticeRef, BigDecimal reportedAmount, String receivedAt) {}

    public record Filters(String month, Long householdId, String feeTypeCode, Boolean issued, String q) {}

    public record Charge(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String householdCode, String apartmentNumber, YearMonth billingMonth, String feeTypeCode,
            String providerName, String providerNoticeRef,
            @JsonSerialize(using = ToStringSerializer.class) BigDecimal reportedAmount,
            LocalDateTime receivedAt,
            @JsonSerialize(using = ToStringSerializer.class) Long billId,
            boolean issued,
            @JsonSerialize(using = ToStringSerializer.class) Long issuanceCampaignId
    ) {}

    public record Listing(List<Charge> items, int page, int totalPages, long totalElements) {}

    public record HouseholdOption(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String householdCode, String apartmentNumber, LocalDate startDate, LocalDate endDate
    ) {}

    public record TypeTotal(FeeType feeTypeCode, long chargeCount,
                            @JsonSerialize(using = ToStringSerializer.class) BigDecimal amount) {}

    public record HouseholdTotal(
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String householdCode, String apartmentNumber, long chargeCount,
            @JsonSerialize(using = ToStringSerializer.class) BigDecimal amount
    ) {}

    public record Issuance(boolean enabled, String reason) {}

    public record IssueRequest(String campaignId, BigDecimal expectedAmount) {}

    public record BatchIssueRequest(@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Size(min = 1, max = 100)
                                    List<@jakarta.validation.constraints.NotNull @jakarta.validation.Valid IssueItem> items) {}

    public record IssueItem(@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long id,
                            @jakarta.validation.constraints.NotBlank String campaignId,
                            @jakarta.validation.constraints.NotNull BigDecimal expectedAmount) {}

    public record IssueItemResult(@JsonSerialize(using = ToStringSerializer.class) Long id, String outcome,
                                  @JsonSerialize(using = ToStringSerializer.class) Long billId, String message) {}

    public record Summary(long householdCount, long chargeCount,
                          @JsonSerialize(using = ToStringSerializer.class) BigDecimal totalAmount,
                          List<TypeTotal> byType, List<HouseholdTotal> byHousehold, Issuance issuance) {}
}

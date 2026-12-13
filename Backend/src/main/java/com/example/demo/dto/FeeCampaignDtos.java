package com.example.demo.dto;

import com.example.demo.enums.BillStatus;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

public final class FeeCampaignDtos {
    private FeeCampaignDtos() {}

    public record CreateRequest(
            @NotBlank @Size(max = 32) String feeTypeCode,
            @Size(max = 48) String campaignCode,
            @Size(max = 160) String name,
            @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth billingMonth,
            @NotNull LocalDate startsOn,
            @NotNull LocalDate endsOn,
            LocalDate dueDate,
            BigDecimal unitPrice,
            BigDecimal targetAmount,
            @Size(max = 500) String description
    ) {}

    public record BatchCreateRequest(@NotNull @Size(min = 1, max = 100) List<@NotNull @jakarta.validation.Valid CreateRequest> items) {}

    public record UpdateRequest(
            @NotBlank @Size(max = 32) String feeTypeCode,
            @NotBlank @Size(max = 48) String campaignCode,
            @NotBlank @Size(max = 160) String name,
            @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth billingMonth,
            @NotNull LocalDate startsOn,
            @NotNull LocalDate endsOn,
            LocalDate dueDate,
            BigDecimal unitPrice,
            BigDecimal targetAmount,
            @Size(max = 500) String description
    ) {}

    public record StatusTransitionRequest(@NotNull FeeCampaignStatus status) {}

    public record Summary(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String feeTypeCode,
            String feeTypeName,
            String campaignCode,
            String name,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth billingMonth,
            LocalDate startsOn,
            LocalDate endsOn,
            LocalDate dueDate,
            FeeObligation obligation,
            CalculationBasis calculationBasis,
            BigDecimal unitPrice,
            BigDecimal targetAmount,
            FeeCampaignStatus status,
            String description,
            long billCount,
            BigDecimal totalAmountDue,
            @JsonSerialize(using = ToStringSerializer.class) Long createdByUserId,
            LocalDateTime createdAt
    ) {}

    public record IssuedBillItem(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String apartmentNumber,
            Integer quantity,
            BigDecimal areaM2,
            BigDecimal unitPriceSnapshot,
            BigDecimal amountDue,
            LocalDate dueDate,
            BillStatus status,
            String description,
            String sourceKey,
            LocalDateTime createdAt
    ) {}

    public record Detail(
            Summary campaign,
            List<IssuedBillItem> bills
    ) {}

    public record PreviewItem(
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            @JsonSerialize(using = ToStringSerializer.class) Long apartmentId,
            String apartmentNumber,
            BigDecimal areaM2,
            BigDecimal unitPrice,
            BigDecimal amountDue,
            boolean eligible,
            String reason,
            String sourceKey
    ) {}

    public record Preview(
            @JsonSerialize(using = ToStringSerializer.class) Long campaignId,
            String billingMonth,
            String policy,
            List<PreviewItem> items,
            long eligibleCount,
            BigDecimal totalAmountDue,
            String confirmationToken
    ) {}

    public record IssueRequest(@NotBlank String confirmationToken) {}

    public record IssueResult(
            @JsonSerialize(using = ToStringSerializer.class) Long campaignId,
            int createdCount,
            int existingCount,
            BigDecimal totalAmountDue,
            List<com.example.demo.dto.BillIssuanceDtos.IssueBillResult> results
    ) {}

    public record Listing(
            List<Summary> items,
            int page,
            int totalPages,
            long totalElements
    ) {}
}

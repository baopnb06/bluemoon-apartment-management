package com.example.demo.dto;

import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentStatus;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class FeeContributionDtos {
    private FeeContributionDtos() {}

    public record AddParticipantRequest(@NotNull @Positive Long householdId) {}

    public record AddParticipantsRequest(
            @NotEmpty @Size(max = 100) List<@NotNull @Positive Long> householdIds
    ) {}

    public record AddParticipantsResult(
            int createdCount,
            int existingCount,
            List<com.example.demo.dto.BillIssuanceDtos.IssueBillResult> results
    ) {}

    public record ParticipantOption(
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String householdCode,
            String apartmentNumber,
            LocalDate householdStartDate,
            LocalDate householdEndDate
    ) {}

    public record ContributionPayment(
            @JsonSerialize(using = ToStringSerializer.class) Long paymentId,
            @JsonSerialize(using = ToStringSerializer.class) Long payerResidentId,
            String receiptNumber,
            PaymentMethod method,
            PaymentChannel channel,
            BigDecimal amount,
            PaymentStatus status,
            LocalDateTime paidAt,
            LocalDateTime recordedAt,
            String externalReference
    ) {}

    public record Participant(
            @JsonSerialize(using = ToStringSerializer.class) Long billId,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String householdCode,
            String apartmentNumber,
            String contributionStatus,
            List<ContributionPayment> payments
    ) {}

    public record Overview(
            @JsonSerialize(using = ToStringSerializer.class) Long campaignId,
            String campaignCode,
            BigDecimal targetAmount,
            BigDecimal totalContributed,
            long participantCount,
            long successfulPaymentCount,
            long failedPaymentCount,
            long refundedPaymentCount,
            List<Participant> participants
    ) {}
}

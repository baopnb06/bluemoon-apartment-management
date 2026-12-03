package com.example.demo.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

public final class BillIssuanceDtos {
    private BillIssuanceDtos() {}

    public enum IssueBillOutcome {
        CREATED,
        EXISTING
    }

    public record IssueBillCommand(
            @NotNull @Positive Long campaignId,
            @NotNull @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth billingMonth,
            @NotBlank @Size(max = 32) String feeTypeCode,
            @NotNull @Positive Long householdId,
            @Positive Long apartmentId,
            @Size(max = 255) String apartmentNumber,
            Integer quantity,
            BigDecimal areaM2,
            BigDecimal unitPriceSnapshot,
            BigDecimal amountDue,
            LocalDate dueDate,
            @Size(max = 255) String description,
            @NotBlank @Size(max = 128) String sourceKey,
            @Positive Long utilityChargeId
    ) {}

    public record IssueBillResult(
            @JsonSerialize(using = ToStringSerializer.class) Long billId,
            @JsonSerialize(using = ToStringSerializer.class) Long campaignId,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String apartmentNumber,
            BigDecimal amountDue,
            String sourceKey,
            IssueBillOutcome outcome
    ) {}
}

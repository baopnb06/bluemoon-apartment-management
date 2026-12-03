package com.example.demo.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public final class ParkingFeeDtos {
    private ParkingFeeDtos() {}

    public record Rate(
            String feeTypeCode,
            @JsonSerialize(using = ToStringSerializer.class) BigDecimal unitPrice
    ) {}

    public record HouseholdFee(
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String householdCode,
            @JsonSerialize(using = ToStringSerializer.class) Long apartmentId,
            String apartmentNumber,
            long motorbikeCount,
            long carCount,
            @JsonSerialize(using = ToStringSerializer.class) BigDecimal motorbikeAmount,
            @JsonSerialize(using = ToStringSerializer.class) BigDecimal carAmount,
            @JsonSerialize(using = ToStringSerializer.class) BigDecimal totalAmount
    ) {}

    public record Summary(
            long householdCount,
            long vehicleCount,
            long motorbikeCount,
            long carCount,
            @JsonSerialize(using = ToStringSerializer.class) BigDecimal totalAmount
    ) {}

    public record Issuance(boolean enabled, String reason) {}

    public record Preview(
            YearMonth month, LocalDate cutoffDate, String businessZone,
            Rate motorbikeRate, Rate carRate,
            Summary summary, List<HouseholdFee> households, Issuance issuance
    ) {}
}

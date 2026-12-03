package com.example.demo.dto;

import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeObligation;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class FeeTypeDtos {
    private FeeTypeDtos() {}

    public record CreateRequest(
            @NotBlank @Pattern(regexp = "^[A-Za-z0-9_]{2,32}$") String code,
            @NotBlank @Size(max = 120) String name,
            @NotNull FeeObligation obligation,
            @NotNull CalculationBasis calculationBasis,
            @Size(max = 500) String description,
            Boolean active
    ) {}

    public record UpdateRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 500) String description,
            Boolean active
    ) {}

    public record Detail(
            String code,
            String name,
            FeeObligation obligation,
            CalculationBasis calculationBasis,
            String description,
            boolean active,
            @JsonSerialize(using = ToStringSerializer.class) Long createdByUserId,
            LocalDateTime createdAt
    ) {}
}

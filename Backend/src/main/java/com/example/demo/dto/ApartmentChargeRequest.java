package com.example.demo.dto;

import com.example.demo.enums.ApartmentChargeType;
import com.example.demo.validation.BusinessInput;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ApartmentChargeRequest(
        @NotNull @Pattern(regexp = BusinessInput.APARTMENT_CODE, message = "Mã căn hộ không đúng định dạng.")
        String apartmentNumber,
        @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long householdId,
        @NotBlank(message = "Cần nhập mô tả khoản thu.") @Size(max = 255) String description,
        ApartmentChargeType billType,
        @Pattern(regexp = "[A-Za-z0-9_]{2,32}", message = "Mã loại khoản thu không hợp lệ.") String feeTypeCode,
        @NotNull @Pattern(regexp = "[1-9][0-9]{0,14}", message = "Số tiền phải là VND nguyên dương, tối đa 15 chữ số.")
        String amount,
        @NotNull(message = "Cần nhập hạn nộp.") LocalDate dueDate,
        @NotNull UUID idempotencyKey
) {
    public record HouseholdOption(String householdId, String apartmentNumber, String householdCode) {}
    public record ChargeTypeOption(String code, String name) {}
}

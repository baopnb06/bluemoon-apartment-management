package com.example.demo.dto;

import com.example.demo.enums.ParkingLotStatus;
import com.example.demo.enums.ParkingRentalStatus;
import com.example.demo.enums.VehicleType;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.util.List;

public final class ParkingDtos {
    private ParkingDtos() {}

    public record PageResult<T>(List<T> items, int page, int totalPages, long totalElements) {}

    public record LotRequest(
            @NotBlank @Pattern(regexp = "^(?!-[0-9]+$).+$", message = "Mã vị trí không được là số âm") String lotCode,
            @NotBlank @Pattern(regexp = "MOTORBIKE|CAR") String vehicleType,
            @NotBlank @Pattern(regexp = "AVAILABLE|OUT_OF_SERVICE") String status,
            String location
    ) {}

    public record Lot(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String lotCode, VehicleType vehicleType, ParkingLotStatus status, String location, Boolean freeForPeriod
    ) {}

    public record RentalRequest(
            @NotNull @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long parkingLotId,
            @NotNull @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long vehicleId,
            @NotNull @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long householdId,
            @NotNull LocalDate startsOn, LocalDate endsOn
    ) {}

    public record EndRental(@NotNull LocalDate endsOn) {}

    public record VehicleOption(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String licensePlate, VehicleType vehicleType, LocalDate registeredFrom, LocalDate registeredUntil
    ) {}

    public record Rental(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            @JsonSerialize(using = ToStringSerializer.class) Long parkingLotId,
            @JsonSerialize(using = ToStringSerializer.class) Long vehicleId,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String lotCode, String licensePlate, String householdCode, VehicleType vehicleType,
            LocalDate startsOn, LocalDate endsOn, ParkingRentalStatus status,
            boolean effective, boolean canActivate, boolean canEnd, boolean canCancel
    ) {}
}

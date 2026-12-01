package com.example.demo.dto;

import com.example.demo.enums.VehicleType;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

public final class VehicleDtos {
    private VehicleDtos() {}

    public enum Status { SCHEDULED, ACTIVE, ENDED }

    public record Registration(
            @NotNull @Positive @JsonDeserialize(using = IdDeserializer.class) Long householdId,
            @Positive @JsonDeserialize(using = IdDeserializer.class) Long registeredByMembershipId,
            @NotBlank String licensePlate,
            @NotBlank @Pattern(regexp = "MOTORBIKE|CAR") String vehicleType,
            @NotNull LocalDate registeredFrom,
            LocalDate registeredUntil
    ) {}

    public record EndRegistration(@NotNull LocalDate registeredUntil) {}

    public record Detail(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            @JsonSerialize(using = ToStringSerializer.class) Long registeredByMembershipId,
            String licensePlate,
            VehicleType vehicleType, LocalDate registeredFrom, LocalDate registeredUntil, Status status
    ) {}

    public record Listing(List<Detail> items, int page, int totalPages, long totalElements) {}

    public record HouseholdOption(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String householdCode, String apartmentNumber, LocalDate startDate, LocalDate endDate
    ) {}

    public record MembershipOption(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String fullName, LocalDate startDate, LocalDate endDate
    ) {}

    public static final class IdDeserializer extends JsonDeserializer<Long> {
        @Override
        public Long deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return parser.getLongValue();
            }
            if (parser.hasToken(JsonToken.VALUE_STRING) && parser.getText().matches("[0-9]{1,19}")) {
                try {
                    return Long.valueOf(parser.getText());
                } catch (NumberFormatException ignored) {
                    // Report out-of-range strings as invalid input.
                }
            }
            return context.reportInputMismatch(Long.class, "Expected a positive BIGINT identifier.");
        }
    }
}

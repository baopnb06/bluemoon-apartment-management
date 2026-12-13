package com.example.demo.dto;

import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ResidentStatus;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.util.List;

public final class HouseholdDtos {
    private HouseholdDtos() {}

    public enum LifecycleStatus { SCHEDULED, ACTIVE, ENDED }

    public record ApartmentOption(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String apartmentNumber,
            String roomNumber,
            Integer floor,
            Double area,
            ApartmentStatus status
    ) {}

    public record ResidentOption(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String fullName,
            String phone,
            String email,
            ResidentStatus status
    ) {}

    public record HouseholdSummary(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            @JsonSerialize(using = ToStringSerializer.class) Long apartmentId,
            String apartmentNumber,
            String householdCode,
            String contactPhone,
            LocalDate startDate,
            LocalDate endDate,
            LifecycleStatus status,
            @JsonSerialize(using = ToStringSerializer.class) Long headResidentId,
            String headFullName,
            int activeMemberCount,
            int totalMemberCount
    ) {}

    public record MembershipDetail(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            @JsonSerialize(using = ToStringSerializer.class) Long residentId,
            String fullName,
            String phone,
            String email,
            String relationshipToHead,
            boolean head,
            boolean primaryResidence,
            LocalDate startDate,
            LocalDate endDate,
            LifecycleStatus status,
            boolean systemProfile
    ) {}

    public record HouseholdDetail(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            @JsonSerialize(using = ToStringSerializer.class) Long apartmentId,
            String apartmentNumber,
            Integer apartmentFloor,
            Double apartmentArea,
            String householdCode,
            String contactPhone,
            LocalDate startDate,
            LocalDate endDate,
            LifecycleStatus status,
            List<MembershipDetail> memberships
    ) {}

    public record PageResult<T>(List<T> items, int page, int totalPages, long totalElements) {}

    public record CreateHouseholdRequest(
            @NotNull @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long apartmentId,
            @NotBlank String householdCode,
            String contactPhone,
            @NotNull LocalDate startDate,
            LocalDate endDate,
            @NotNull @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long headResidentId,
            String headRelationshipToHead,
            Boolean headPrimaryResidence
    ) {}

    public record UpdateHouseholdRequest(
            @NotNull @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long apartmentId,
            @NotBlank String householdCode,
            String contactPhone,
            @NotNull LocalDate startDate,
            LocalDate endDate,
            @Valid PeriodConfirmation periodConfirmation
    ) {}

    public record PeriodConfirmation(@NotBlank String revision, @NotNull List<String> extendMemberIds) {}

    public record PeriodPreview(
            LocalDate currentEndDate,
            LocalDate proposedEndDate,
            boolean shortening,
            String revision,
            List<MembershipDetail> requiredMembers,
            List<MembershipDetail> optionalMembers
    ) {}

    public record EndDateRequest(@NotNull LocalDate endDate) {}

    public record AddMemberRequest(
            @NotNull @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long residentId,
            @NotBlank String relationshipToHead,
            boolean head,
            boolean primaryResidence,
            @NotNull LocalDate startDate,
            LocalDate endDate
    ) {}

    public record UpdateMemberRequest(
            @NotBlank String relationshipToHead,
            boolean primaryResidence,
            @NotNull LocalDate startDate,
            LocalDate endDate
    ) {}

    public record TransferHeadRequest(
            @NotNull @Positive @JsonDeserialize(using = VehicleDtos.IdDeserializer.class) Long newHeadMembershipId,
            @NotNull LocalDate effectiveDate,
            String newHeadRelationship,
            Boolean keepPreviousHeadAsMember,
            String previousHeadRelationship
    ) {}
}

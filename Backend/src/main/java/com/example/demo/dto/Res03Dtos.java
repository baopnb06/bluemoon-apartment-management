package com.example.demo.dto;

import com.example.demo.enums.ResidenceEventType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Res03Dtos {
    private Res03Dtos() {}

    public record PageResult<T>(List<T> items, int page, int totalPages, long totalElements) {}

    public record ResidenceEventDetail(
            Long id,
            Long membershipId,
            Long householdId,
            String householdCode,
            Long residentId,
            String residentName,
            ResidenceEventType eventType,
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            String note,
            String reason,
            String destination,
            Long recordedByUserId,
            LocalDateTime recordedAt
    ) {}

    public record RecordResidenceEventRequest(
            @NotNull(message = "membershipId không được để trống")
            Long membershipId,
            @NotNull(message = "Loại biến động không được để trống")
            ResidenceEventType eventType,
            @NotNull(message = "Ngày hiệu lực không được để trống")
            LocalDate effectiveFrom,
            LocalDate effectiveTo,
            @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
            String note,
            String reason,
            @Size(max = 255, message = "Nơi đến tối đa 255 ký tự")
            String destination,
            @Size(max = 80, message = "Quan hệ mới tối đa 80 ký tự")
            String newRelationshipToHead
    ) {}
}

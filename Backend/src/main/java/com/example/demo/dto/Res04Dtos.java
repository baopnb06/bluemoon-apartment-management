package com.example.demo.dto;

import com.example.demo.enums.ResidentRequestStatus;
import com.example.demo.enums.ResidentRequestType;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

public final class Res04Dtos {
    private Res04Dtos() {}

    public record PageResult<T>(List<T> items, int page, int totalPages, long totalElements) {}

    public record CreateResidentRequestDto(
            @NotNull(message = "Loại yêu cầu không được để trống")
            ResidentRequestType requestType,
            @NotBlank(message = "Tiêu đề không được để trống")
            @Size(max = 255, message = "Tiêu đề tối đa 255 ký tự")
            String subject,
            @NotBlank(message = "Nội dung không được để trống")
            String content,
            JsonNode proposedChange
    ) {}

    public record ReviewResidentRequestDto(
            @NotNull(message = "Trạng thái xử lý không được để trống")
            ResidentRequestStatus status,
            String response
    ) {}

    public record ResidentRequestDetail(
            Long id,
            String requestKey,
            Long residentId,
            String residentName,
            Long householdId,
            Long apartmentId,
            ResidentRequestType requestType,
            String subject,
            String content,
            JsonNode proposedChange,
            ResidentRequestStatus status,
            LocalDateTime createdAt,
            Long reviewedByUserId,
            LocalDateTime reviewedAt,
            String response
    ) {}
}

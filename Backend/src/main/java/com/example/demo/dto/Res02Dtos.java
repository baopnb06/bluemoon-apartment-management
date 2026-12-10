package com.example.demo.dto;

import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.enums.ResidentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class Res02Dtos {
    private Res02Dtos() {}

    public record PageResult<T>(List<T> items, int page, int totalPages, long totalElements) {}

    public record RoomDetail(Long id, Long apartmentId, String roomCode, String kind, BigDecimal areaM2) {}

    public record RoomRequest(
            @NotBlank(message = "Mã phòng không được để trống")
            @Size(max = 32, message = "Mã phòng tối đa 32 ký tự")
            String roomCode,
            @NotBlank(message = "Loại phòng không được để trống")
            @Size(max = 40, message = "Loại phòng tối đa 40 ký tự")
            String kind,
            @DecimalMin(value = "0.1", message = "Diện tích phòng phải lớn hơn 0")
            BigDecimal areaM2
    ) {}

    public record ActiveResidentSummary(
            Long residentId,
            String fullName,
            Long householdId,
            String householdCode,
            String relationshipToHead,
            boolean head
    ) {}

    public record ApartmentSummary(
            Long id,
            String apartmentNumber,
            String roomNumber,
            Integer floor,
            Double area,
            ApartmentStatus status,
            ApartmentType type,
            long roomCount,
            long activeResidentCount
    ) {}

    public record ApartmentDetail(
            Long id,
            String apartmentNumber,
            String roomNumber,
            Integer floor,
            Double area,
            ApartmentStatus status,
            ApartmentType type,
            List<RoomDetail> rooms,
            List<ActiveResidentSummary> activeResidents
    ) {}

    public record ApartmentRequest(
            @NotBlank(message = "Mã căn hộ không được để trống")
            @Size(max = 50, message = "Mã căn hộ tối đa 50 ký tự")
            String apartmentNumber,
            @NotBlank(message = "Số phòng hiển thị không được để trống")
            @Size(max = 50, message = "Số phòng hiển thị tối đa 50 ký tự")
            @Pattern(regexp = "^(?!-[0-9]+(\\.[0-9]+)?$).+$", message = "Số phòng không được là số âm")
            String roomNumber,
            @NotNull(message = "Tầng không được để trống")
            @Min(value = 1, message = "Tầng phải >= 1")
            Integer floor,
            @NotNull(message = "Diện tích không được để trống")
            @DecimalMin(value = "1.0", message = "Diện tích phải >= 1.0 m2")
            Double area,
            @NotNull(message = "Trạng thái căn hộ không được để trống")
            ApartmentStatus status,
            ApartmentType type
    ) {}

    public record ResidentMembershipSummary(
            Long membershipId,
            Long householdId,
            String householdCode,
            Long apartmentId,
            String apartmentNumber,
            String relationshipToHead,
            boolean head,
            LocalDate startDate,
            LocalDate endDate
    ) {}

    public record ResidentSummary(
            Long id,
            String fullName,
            String email,
            String phone,
            LocalDate birthDate,
            Short birthYear,
            String gender,
            ResidentStatus status,
            String currentApartmentNumber,
            String currentHouseholdCode
    ) {}

    public record ResidentDetail(
            Long id,
            String fullName,
            String email,
            String phone,
            Long age,
            LocalDate birthDate,
            Short birthYear,
            String gender,
            ResidentStatus status,
            List<ResidentMembershipSummary> activeMemberships
    ) {}

    public record ResidentRequest(
            @NotBlank(message = "Họ tên không được để trống")
            @Size(max = 120, message = "Họ tên tối đa 120 ký tự")
            String fullName,
            @Email(message = "Email không đúng định dạng")
            @Size(max = 120, message = "Email tối đa 120 ký tự")
            String email,
            @Size(max = 30, message = "Số điện thoại tối đa 30 ký tự")
            String phone,
            LocalDate birthDate,
            @Min(value = 1900, message = "Năm sinh không hợp lệ")
            @Max(value = 2100, message = "Năm sinh không hợp lệ")
            Short birthYear,
            @Size(max = 20, message = "Giới tính tối đa 20 ký tự")
            String gender,
            ResidentStatus status
    ) {}
}

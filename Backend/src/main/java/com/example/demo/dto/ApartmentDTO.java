package com.example.demo.dto;

import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.validation.UniqueNumber;
import jakarta.validation.constraints.*;
import lombok.*;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class ApartmentDTO {
    @NotBlank(message = "Số căn hộ là cần thiết")
    @UniqueNumber(message = "Số căn hộ đã tồn tại")
    private String apartmentNumber;

    @NotBlank(message = "Số phòng là cần thiết")
    @Pattern(regexp = "^[1-9][0-9]*$", message = "Số phòng phải là số nguyên lớn hơn 0")
    private String roomNumber;

    @NotNull(message = "Số tầng là cần thiết")
    @Min(value = 1, message = "vui lòng nhập vào số tầng hợp lệ")
    private Integer floor;

    @NotNull(message = "Diện tích là cần thiết")
    @DecimalMin(value = "10.0", message = "Diện tích phải từ 10 m² trở lên")
    private Double area;

    @NotNull(message = "Trạng thái là cần thiết")
    private ApartmentStatus status;

    private ApartmentType type;
}

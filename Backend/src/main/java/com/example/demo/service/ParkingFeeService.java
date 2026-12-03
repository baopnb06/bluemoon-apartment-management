package com.example.demo.service;

import com.example.demo.dto.ParkingFeeDtos.HouseholdFee;
import com.example.demo.dto.ParkingFeeDtos.Issuance;
import com.example.demo.dto.ParkingFeeDtos.Preview;
import com.example.demo.dto.ParkingFeeDtos.Rate;
import com.example.demo.dto.ParkingFeeDtos.Summary;
import com.example.demo.enums.VehicleType;
import com.example.demo.repository.ParkingRentalRepository;
import com.example.demo.repository.ParkingRentalRepository.FeeVehicleCount;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ParkingFeeService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal MAX_UNIT_PRICE = new BigDecimal("999999999999999");
    private static final Issuance ISSUANCE = new Issuance(false,
            "Chưa thể phát hành vì dịch vụ phát hành khoản thu FEE-01 chưa có trên phiên bản này.");

    private final ParkingRentalRepository rentals;
    private final Rate motorbikeRate;
    private final Rate carRate;

    public ParkingFeeService(ParkingRentalRepository rentals,
                             @Value("${app.parking-fees.motorbike-unit-price}") BigDecimal motorbikePrice,
                             @Value("${app.parking-fees.car-unit-price}") BigDecimal carPrice) {
        this.rentals = rentals;
        motorbikeRate = rate("MOTORBIKE_PARKING", motorbikePrice);
        carRate = rate("CAR_PARKING", carPrice);
    }

    @Transactional(readOnly = true)
    public Preview preview(YearMonth month) {
        var cutoff = month.atDay(1);
        Map<Long, HouseholdCounts> grouped = new LinkedHashMap<>();
        for (FeeVehicleCount row : rentals.countFeeVehiclesByHousehold(cutoff)) {
            grouped.computeIfAbsent(row.getHouseholdId(), id -> new HouseholdCounts(row))
                    .quantities.put(row.getVehicleType(), row.getQuantity());
        }
        List<HouseholdFee> households = grouped.values().stream().map(this::calculate).toList();
        long motorbikes = households.stream().mapToLong(HouseholdFee::motorbikeCount).sum();
        long cars = households.stream().mapToLong(HouseholdFee::carCount).sum();
        BigDecimal total = households.stream().map(HouseholdFee::totalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        var summary = new Summary(households.size(), motorbikes + cars, motorbikes, cars, total);
        return new Preview(month, cutoff, BUSINESS_ZONE.getId(), motorbikeRate, carRate, summary, households, ISSUANCE);
    }

    private HouseholdFee calculate(HouseholdCounts household) {
        long motorbikes = household.quantities.getOrDefault(VehicleType.MOTORBIKE, 0L);
        long cars = household.quantities.getOrDefault(VehicleType.CAR, 0L);
        BigDecimal motorbikeAmount = motorbikeRate.unitPrice().multiply(BigDecimal.valueOf(motorbikes));
        BigDecimal carAmount = carRate.unitPrice().multiply(BigDecimal.valueOf(cars));
        FeeVehicleCount row = household.context;
        return new HouseholdFee(row.getHouseholdId(), row.getHouseholdCode(), row.getApartmentId(),
                row.getApartmentNumber(), motorbikes, cars, motorbikeAmount, carAmount,
                motorbikeAmount.add(carAmount));
    }

    private static Rate rate(String code, BigDecimal unitPrice) {
        if (unitPrice.signum() < 0 || unitPrice.compareTo(MAX_UNIT_PRICE) > 0
                || unitPrice.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("Đơn giá " + code + " phải là số nguyên VND trong phạm vi DECIMAL(15,0).");
        }
        return new Rate(code, unitPrice.setScale(0));
    }

    private static final class HouseholdCounts {
        private final FeeVehicleCount context;
        private final Map<VehicleType, Long> quantities = new EnumMap<>(VehicleType.class);

        private HouseholdCounts(FeeVehicleCount context) {
            this.context = context;
        }
    }
}

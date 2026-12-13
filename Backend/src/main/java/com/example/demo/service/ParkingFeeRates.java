package com.example.demo.service;

import java.math.BigDecimal;
import java.util.Map;

public final class ParkingFeeRates {
    public static final String MOTORBIKE = "MOTORBIKE_PARKING";
    public static final String CAR = "CAR_PARKING";

    private static final Map<String, BigDecimal> FIXED_RATES = Map.of(
            MOTORBIKE, BigDecimal.valueOf(70_000),
            CAR, BigDecimal.valueOf(1_200_000));

    private ParkingFeeRates() {}

    public static BigDecimal unitPrice(String feeTypeCode) {
        return FIXED_RATES.get(feeTypeCode);
    }
}

package com.example.demo.enums;

public enum ApartmentChargeType {
    FIXED_COST("Phí cố định riêng"),
    SERVICE_COST("Phí dịch vụ riêng");

    private final String label;

    ApartmentChargeType(String label) {
        this.label = label;
    }

    public String feeCode() {
        return "UC004_" + name();
    }

    public String label() {
        return label;
    }

    public static boolean owns(String feeCode) {
        return FIXED_COST.feeCode().equals(feeCode) || SERVICE_COST.feeCode().equals(feeCode);
    }
}

package com.example.demo.service;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.BillIssuanceDtos.IssueBillOutcome;
import com.example.demo.dto.ParkingFeeDtos.BillState;
import com.example.demo.dto.ParkingFeeDtos.HouseholdFee;
import com.example.demo.dto.ParkingFeeDtos.Issuance;
import com.example.demo.dto.ParkingFeeDtos.IssueResult;
import com.example.demo.dto.ParkingFeeDtos.Preview;
import com.example.demo.dto.ParkingFeeDtos.Rate;
import com.example.demo.dto.ParkingFeeDtos.Rejection;
import com.example.demo.dto.ParkingFeeDtos.Summary;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.VehicleType;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.ParkingRentalRepository;
import com.example.demo.repository.ParkingRentalRepository.FeeVehicleCount;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.CONFLICT;

@Service
public class ParkingFeeService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal MAX_UNIT_PRICE = new BigDecimal("999999999999999");
    private static final String MOTORBIKE = "MOTORBIKE_PARKING";
    private static final String CAR = "CAR_PARKING";
    private static final List<String> FEE_CODES = List.of(MOTORBIKE, CAR);

    private final ParkingRentalRepository rentals;
    private final FeeCampaignRepository campaigns;
    private final BillRepository bills;
    private final BillIssuanceService issuance;
    private final BigDecimal motorbikePrice;
    private final BigDecimal carPrice;

    public ParkingFeeService(ParkingRentalRepository rentals, FeeCampaignRepository campaigns,
                             BillRepository bills, BillIssuanceService issuance,
                             @Value("${app.parking-fees.motorbike-unit-price}") BigDecimal motorbikePrice,
                             @Value("${app.parking-fees.car-unit-price}") BigDecimal carPrice) {
        this.rentals = rentals;
        this.campaigns = campaigns;
        this.bills = bills;
        this.issuance = issuance;
        this.motorbikePrice = validatedPrice(MOTORBIKE, motorbikePrice);
        this.carPrice = validatedPrice(CAR, carPrice);
    }

    @Transactional(readOnly = true)
    public Preview preview(YearMonth month) {
        return calculate(month, campaigns.findByBillingMonthInAndFeeTypeCodeInAndObligation(
                List.of(month.atDay(1)), FEE_CODES, FeeObligation.MANDATORY));
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public IssueResult issue(YearMonth month, String confirmationToken) {
        // Serialize requests for these campaigns and hold source reads through the batch on InnoDB.
        var monthlyCampaigns = campaigns.lockMonthlyCampaigns(month.atDay(1), FEE_CODES, FeeObligation.MANDATORY);
        Preview preview = calculate(month, monthlyCampaigns);
        if (!preview.confirmationToken().equals(confirmationToken)) {
            throw new ResponseStatusException(CONFLICT, "Dữ liệu tính phí đã thay đổi. Hãy tính lại và xác nhận.");
        }

        List<Rejection> rejections = new ArrayList<>();
        int created = 0;
        int existing = 0;
        for (HouseholdFee row : preview.households()) {
            for (Rate rate : List.of(preview.motorbikeRate(), preview.carRate())) {
                boolean motorbike = rate.feeTypeCode().equals(MOTORBIKE);
                long quantity = motorbike ? row.motorbikeCount() : row.carCount();
                if (quantity == 0) continue;
                try {
                    if (rate.campaignId() == null) {
                        throw new ResponseStatusException(CONFLICT, "Chưa có đợt thu theo số xe cho loại phí và kỳ này.");
                    }
                    if (quantity > Integer.MAX_VALUE) {
                        throw new ResponseStatusException(CONFLICT, "Số xe vượt giới hạn của khoản thu.");
                    }
                    IssueBillOutcome outcome = issuance.issueBill(new IssueBillCommand(rate.campaignId(), month,
                            rate.feeTypeCode(), row.householdId(), row.apartmentId(), row.apartmentNumber(),
                            (int) quantity, null, rate.unitPrice(), motorbike ? row.motorbikeAmount() : row.carAmount(),
                            null, motorbike ? "Phí gửi xe máy" : "Phí gửi ô tô",
                            "VEH:" + rate.campaignId() + ":HOUSEHOLD:" + row.householdId(), null)).outcome();
                    if (outcome == IssueBillOutcome.CREATED) created++;
                    else existing++;
                } catch (ResponseStatusException error) {
                    rejections.add(new Rejection(row.householdCode(), rate.feeTypeCode(), error.getReason()));
                }
            }
        }
        return new IssueResult(created, existing, rejections.size(), rejections);
    }

    private Preview calculate(YearMonth month, List<FeeCampaign> monthlyCampaigns) {
        var vehicleCampaigns = monthlyCampaigns.stream()
                .filter(campaign -> campaign.getCalculationBasis() == CalculationBasis.VEHICLE_COUNT)
                .collect(Collectors.toMap(FeeCampaign::getFeeTypeCode, Function.identity()));
        Rate motorbikeRate = rate(MOTORBIKE, motorbikePrice, vehicleCampaigns.get(MOTORBIKE));
        Rate carRate = rate(CAR, carPrice, vehicleCampaigns.get(CAR));
        Map<Long, BillState> motorbikeBills = billStates(motorbikeRate);
        Map<Long, BillState> carBills = billStates(carRate);
        var cutoff = month.atDay(1);
        Map<Long, HouseholdCounts> grouped = new LinkedHashMap<>();
        for (FeeVehicleCount row : rentals.countFeeVehiclesByHousehold(cutoff)) {
            grouped.computeIfAbsent(row.getHouseholdId(), id -> new HouseholdCounts(row))
                    .quantities.put(row.getVehicleType(), row.getQuantity());
        }
        List<HouseholdFee> households = grouped.values().stream().map(household -> calculate(household,
                motorbikeRate, carRate, motorbikeBills.get(household.context.getHouseholdId()),
                carBills.get(household.context.getHouseholdId()))).toList();
        long motorbikes = households.stream().mapToLong(HouseholdFee::motorbikeCount).sum();
        long cars = households.stream().mapToLong(HouseholdFee::carCount).sum();
        BigDecimal total = households.stream().map(HouseholdFee::totalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        var summary = new Summary(households.size(), motorbikes + cars, motorbikes, cars, total);
        boolean enabled = households.stream().anyMatch(row ->
                (row.motorbikeCount() > 0 && (motorbikeRate.campaignStatus() == FeeCampaignStatus.OPEN || row.motorbikeBill() != null))
                || (row.carCount() > 0 && (carRate.campaignStatus() == FeeCampaignStatus.OPEN || row.carBill() != null)));
        var availability = new Issuance(enabled, enabled ? null : households.isEmpty()
                ? "Không có xe đủ điều kiện trong kỳ này." : "Cần đợt thu OPEN của FEE-01 cho loại xe đủ điều kiện.");
        return new Preview(month, cutoff, BUSINESS_ZONE.getId(), motorbikeRate, carRate, summary, households,
                availability, confirmationToken(month, motorbikeRate, carRate, vehicleCampaigns, households));
    }

    private Map<Long, BillState> billStates(Rate rate) {
        if (rate.campaignId() == null) return Map.of();
        return bills.findByCampaignIdOrderByIdDesc(rate.campaignId()).stream()
                .collect(Collectors.toMap(Bill::getHouseholdId,
                        bill -> new BillState(bill.getId(), bill.getStatus(), bill.getAmountDue())));
    }

    private HouseholdFee calculate(HouseholdCounts household, Rate motorbikeRate, Rate carRate,
                                   BillState motorbikeBill, BillState carBill) {
        long motorbikes = household.quantities.getOrDefault(VehicleType.MOTORBIKE, 0L);
        long cars = household.quantities.getOrDefault(VehicleType.CAR, 0L);
        BigDecimal motorbikeAmount = motorbikeRate.unitPrice().multiply(BigDecimal.valueOf(motorbikes));
        BigDecimal carAmount = carRate.unitPrice().multiply(BigDecimal.valueOf(cars));
        FeeVehicleCount row = household.context;
        return new HouseholdFee(row.getHouseholdId(), row.getHouseholdCode(), row.getApartmentId(),
                row.getApartmentNumber(), motorbikes, cars, motorbikeAmount, carAmount,
                motorbikeAmount.add(carAmount), motorbikeBill, carBill);
    }

    private static Rate rate(String code, BigDecimal fallback, FeeCampaign campaign) {
        return campaign == null ? new Rate(code, fallback, null, null)
                : new Rate(code, campaign.getUnitPrice(), campaign.getId(), campaign.getStatus());
    }

    private static BigDecimal validatedPrice(String code, BigDecimal unitPrice) {
        if (unitPrice.signum() < 0 || unitPrice.compareTo(MAX_UNIT_PRICE) > 0
                || unitPrice.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("Đơn giá " + code + " phải là số nguyên VND trong phạm vi DECIMAL(15,0).");
        }
        return unitPrice.setScale(0);
    }

    private static String confirmationToken(YearMonth month, Rate motorbike, Rate car,
                                            Map<String, FeeCampaign> campaigns, List<HouseholdFee> rows) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            digest.update(month.toString().getBytes(StandardCharsets.UTF_8));
            for (Rate rate : List.of(motorbike, car)) {
                FeeCampaign campaign = campaigns.get(rate.feeTypeCode());
                digest.update((rate + "|" + (campaign == null ? "" : campaign.getDueDate()) + "\n")
                        .getBytes(StandardCharsets.UTF_8));
            }
            for (HouseholdFee row : rows) {
                digest.update((row.householdId() + "|" + row.apartmentId() + "|" + row.apartmentNumber() + "|"
                        + row.motorbikeCount() + "|" + row.carCount() + "\n").getBytes(StandardCharsets.UTF_8));
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private static final class HouseholdCounts {
        private final FeeVehicleCount context;
        private final Map<VehicleType, Long> quantities = new EnumMap<>(VehicleType.class);

        private HouseholdCounts(FeeVehicleCount context) {
            this.context = context;
        }
    }
}

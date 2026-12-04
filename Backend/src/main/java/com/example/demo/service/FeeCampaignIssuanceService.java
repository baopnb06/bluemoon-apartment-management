package com.example.demo.service;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.FeeCampaignDtos.IssueRequest;
import com.example.demo.dto.FeeCampaignDtos.IssueResult;
import com.example.demo.dto.FeeCampaignDtos.Preview;
import com.example.demo.dto.FeeCampaignDtos.PreviewItem;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Household;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.HouseholdRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

@Service
public class FeeCampaignIssuanceService {
    private final FeeCampaignRepository campaigns;
    private final HouseholdRepository households;
    private final ApartmentRepository apartments;
    private final BillRepository bills;
    private final BillIssuanceService issuance;

    public FeeCampaignIssuanceService(FeeCampaignRepository campaigns, HouseholdRepository households,
            ApartmentRepository apartments, BillRepository bills, BillIssuanceService issuance) {
        this.campaigns = campaigns;
        this.households = households;
        this.apartments = apartments;
        this.bills = bills;
        this.issuance = issuance;
    }

    @Transactional(readOnly = true)
    public Preview preview(long campaignId) {
        FeeCampaign campaign = campaigns.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đợt thu."));
        if (campaign.getCalculationBasis() != CalculationBasis.AREA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Preview theo diện tích chỉ áp dụng cho đợt thu AREA.");
        }
        LocalDate effectiveDate = YearMonth.from(campaign.getBillingMonth()).atDay(1);
        List<PreviewItem> items = new ArrayList<>();
        for (Household household : households.findEffectiveOn(effectiveDate)) {
            Apartment apartment = apartments.findById(household.getApartmentId()).orElse(null);
            String reason = null;
            BigDecimal area = null;
            if (apartment == null) reason = "Không tìm thấy căn hộ.";
            else if (apartment.getStatus() == null || apartment.getStatus().name().equals("VACANT")) reason = "Căn hộ trống tại ngày đầu kỳ.";
            else if (apartment.getArea() == null || !Double.isFinite(apartment.getArea()) || apartment.getArea() <= 0) reason = "Diện tích căn hộ thiếu hoặc không hợp lệ.";
            else {
                BigDecimal areaValue = BigDecimal.valueOf(apartment.getArea());
                if (areaValue.stripTrailingZeros().scale() > 2) reason = "Diện tích vượt quá 2 chữ số thập phân được bill hỗ trợ.";
                else area = areaValue.setScale(2, RoundingMode.UNNECESSARY);
            }

            boolean eligible = reason == null;
            BigDecimal amount = eligible ? area.multiply(campaign.getUnitPrice()).setScale(0, RoundingMode.HALF_UP) : null;
            items.add(new PreviewItem(household.getId(), household.getApartmentId(),
                    apartment == null ? null : apartment.getApartmentNumber(), area, campaign.getUnitPrice(),
                    amount, eligible, reason,
                    "FEE:" + campaignId + ":HOUSEHOLD:" + household.getId()));
        }
        String token = fingerprint(campaign, items);
        BigDecimal total = items.stream().filter(PreviewItem::eligible).map(PreviewItem::amountDue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Preview(campaignId, YearMonth.from(campaign.getBillingMonth()).toString(),
                "Hộ hiệu lực ngày đầu tháng; không prorate; căn trống bị loại.", items,
                items.stream().filter(PreviewItem::eligible).count(), total, token);
    }

    @Transactional
    public IssueResult issue(long campaignId, IssueRequest request) {
        FeeCampaign campaign = campaigns.findLockedById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đợt thu."));
        if (campaign.getStatus() != FeeCampaignStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ phát hành được khi đợt thu ở trạng thái OPEN.");
        }
        Preview preview = preview(campaignId);
        if (!MessageDigest.isEqual(preview.confirmationToken().getBytes(StandardCharsets.UTF_8),
                request.confirmationToken().getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dữ liệu preview đã thay đổi; hãy tải preview mới và xác nhận lại.");
        }
        List<com.example.demo.dto.BillIssuanceDtos.IssueBillResult> results = new ArrayList<>();
        for (PreviewItem item : preview.items()) {
            if (!item.eligible()) continue;
            results.add(issuance.issueBill(new IssueBillCommand(campaignId,
                    YearMonth.parse(preview.billingMonth()), campaign.getFeeTypeCode(), item.householdId(),
                    item.apartmentId(), item.apartmentNumber(), null, item.areaM2(), item.unitPrice(),
                    item.amountDue(), campaign.getDueDate(), campaign.getName(), item.sourceKey(), null)));
        }
        int created = (int) results.stream().filter(r -> r.outcome().name().equals("CREATED")).count();
        int existing = results.size() - created;
        return new IssueResult(campaignId, created, existing, preview.totalAmountDue(), results);
    }

    private static String fingerprint(FeeCampaign campaign, List<PreviewItem> items) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update((campaign.getId() + "|" + campaign.getStatus() + "|" + campaign.getFeeTypeCode() + "|"
                    + campaign.getBillingMonth() + "|" + campaign.getDueDate() + "|" + campaign.getName() + "|"
                    + campaign.getUnitPrice() + "|")
                    .getBytes(StandardCharsets.UTF_8));
            for (PreviewItem item : items) digest.update(item.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (Exception e) {
            throw new IllegalStateException("Không tạo được mã xác nhận preview.", e);
        }
    }
}

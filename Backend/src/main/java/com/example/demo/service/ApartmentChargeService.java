package com.example.demo.service;

import com.example.demo.dto.ApartmentChargeRequest;
import com.example.demo.dto.ApartmentChargeRequest.HouseholdOption;
import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.BillIssuanceDtos.IssueBillOutcome;
import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.MembershipRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class ApartmentChargeService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ApartmentRepository apartments;
    private final HouseholdRepository households;
    private final MembershipRepository memberships;
    private final FeeTypeRepository feeTypes;
    private final FeeCampaignRepository campaigns;
    private final BillRepository bills;
    private final BillIssuanceService issuance;

    public ApartmentChargeService(ApartmentRepository apartments, HouseholdRepository households,
                                  MembershipRepository memberships, FeeTypeRepository feeTypes,
                                  FeeCampaignRepository campaigns, BillRepository bills, BillIssuanceService issuance) {
        this.apartments = apartments;
        this.households = households;
        this.memberships = memberships;
        this.feeTypes = feeTypes;
        this.campaigns = campaigns;
        this.bills = bills;
        this.issuance = issuance;
    }

    @Transactional(readOnly = true)
    public List<HouseholdOption> eligibleHouseholds() {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        return households.utilityOptions(today, today).stream()
                .filter(option -> option.getApartmentNumber().matches("[A-Za-z0-9]{1,50}"))
                .map(option -> new HouseholdOption(option.getId().toString(), option.getApartmentNumber(), option.getHouseholdCode()))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public IssueBillResult issue(ApartmentChargeRequest request, Long actorId) {
        String sourceKey = "UC004:" + request.idempotencyKey();
        String feeCode = request.billType().feeCode();
        BigDecimal amount = new BigDecimal(request.amount());
        String description = request.description().trim();

        // The catalog row serializes requests for the same category, including first use in a month.
        feeTypes.ensureApartmentChargeType(feeCode, request.billType().label(), actorId);
        var type = feeTypes.findById(feeCode).orElseThrow();
        if (type.getObligation() != FeeObligation.MANDATORY || type.getCalculationBasis() != CalculationBasis.PROVIDER_AMOUNT
                || !type.isActive()) {
            throw new ResponseStatusException(CONFLICT, "Danh mục khoản thu riêng không hợp lệ.");
        }

        var existing = bills.findBySourceKey(sourceKey).orElse(null);
        if (existing != null) {
            FeeCampaign originalCampaign = campaigns.findById(existing.getCampaignId()).orElseThrow();
            if (!feeCode.equals(originalCampaign.getFeeTypeCode())
                    || !request.apartmentNumber().equalsIgnoreCase(existing.getApartmentNumber())
                    || (request.householdId() != null && !request.householdId().equals(existing.getHouseholdId()))
                    || !description.equals(existing.getDescription())
                    || !request.dueDate().equals(existing.getDueDate())
                    || amount.compareTo(existing.getAmountDue()) != 0) {
                throw new ResponseStatusException(CONFLICT, "Khóa yêu cầu đã dùng cho khoản thu có nội dung khác.");
            }
            return new IssueBillResult(existing.getId(), existing.getCampaignId(), existing.getHouseholdId(),
                    existing.getApartmentNumber(), existing.getAmountDue(), sourceKey, IssueBillOutcome.EXISTING);
        }

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        if (!request.dueDate().isAfter(today) || request.dueDate().getYear() > 9999) {
            throw new ResponseStatusException(BAD_REQUEST, "Hạn nộp phải là ngày hợp lệ sau ngày hiện tại tại Việt Nam.");
        }
        var apartment = apartments.findByApartmentNumber(request.apartmentNumber());
        if (apartment == null) {
            throw new ResponseStatusException(NOT_FOUND, "Mã căn hộ không tồn tại.");
        }
        YearMonth month = YearMonth.from(today);
        Long campaignId = campaigns.findMonthlyCampaignId(month.atDay(1), feeCode, FeeObligation.MANDATORY,
                        CalculationBasis.PROVIDER_AMOUNT)
                .orElseGet(() -> createMonthlyCampaign(feeCode, type.getName(), month, actorId));
        campaigns.findLockedById(campaignId).orElseThrow();

        var matches = households.findEffectiveForApartment(apartment.getId(), today);
        if (matches.size() != 1 || (request.householdId() != null && !request.householdId().equals(matches.get(0).getId()))) {
            throw new ResponseStatusException(CONFLICT, "Căn hộ phải có đúng một hộ hiệu lực và khớp hộ đã chọn.");
        }
        var household = matches.get(0);
        if (memberships.findCurrentResidentsByHouseholdId(household.getId(), today).isEmpty()) {
            throw new ResponseStatusException(CONFLICT, "Hộ đã chọn chưa có cư dân hiệu lực để nhận khoản thu.");
        }
        return issuance.issueBill(new IssueBillCommand(campaignId, month, feeCode, household.getId(),
                apartment.getId(), apartment.getApartmentNumber(), null, null, null, amount, request.dueDate(),
                description, sourceKey, null));
    }

    private Long createMonthlyCampaign(String feeCode, String label, YearMonth month, Long actorId) {
        FeeCampaign campaign = new FeeCampaign();
        campaign.setFeeTypeCode(feeCode);
        campaign.setCampaignCode(feeCode + "-" + month);
        campaign.setName(label);
        campaign.setBillingMonth(month.atDay(1));
        campaign.setStartsOn(month.atDay(1));
        campaign.setEndsOn(month.atEndOfMonth());
        campaign.setDueDate(month.atEndOfMonth());
        campaign.setObligation(FeeObligation.MANDATORY);
        campaign.setCalculationBasis(CalculationBasis.PROVIDER_AMOUNT);
        campaign.setStatus(FeeCampaignStatus.OPEN);
        campaign.setCreatedByUserId(actorId);
        return campaigns.saveAndFlush(campaign).getId();
    }
}

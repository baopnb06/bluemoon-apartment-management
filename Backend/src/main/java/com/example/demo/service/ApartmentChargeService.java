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
import com.example.demo.validation.BusinessInput;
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
    static final java.util.Set<String> UTILITY_CODES = java.util.Set.of("ELECTRICITY", "WATER", "INTERNET");
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final ApartmentRepository apartments;
    private final HouseholdRepository households;
    private final MembershipRepository memberships;
    private final FeeTypeRepository feeTypes;
    private final FeeCampaignRepository campaigns;
    private final BillRepository bills;
    private final BillIssuanceService issuance;
    private final SystemResident systemResident;

    public ApartmentChargeService(ApartmentRepository apartments, HouseholdRepository households,
                                  MembershipRepository memberships, FeeTypeRepository feeTypes,
                                  FeeCampaignRepository campaigns, BillRepository bills, BillIssuanceService issuance,
                                  SystemResident systemResident) {
        this.apartments = apartments;
        this.households = households;
        this.memberships = memberships;
        this.feeTypes = feeTypes;
        this.campaigns = campaigns;
        this.bills = bills;
        this.issuance = issuance;
        this.systemResident = systemResident;
    }

    @Transactional(readOnly = true)
    public List<HouseholdOption> eligibleHouseholds() {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        return households.utilityOptions(today, today).stream()
                .filter(option -> option.getApartmentNumber().matches(BusinessInput.APARTMENT_CODE))
                .map(option -> new HouseholdOption(option.getId().toString(), option.getApartmentNumber(), option.getHouseholdCode()))
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public IssueBillResult issue(ApartmentChargeRequest request, Long actorId) {
        return issuePrepared(request, prepare(request), actorId);
    }

    public record BulkChargePreview(Long householdId, String apartmentNumber, BigDecimal amount) {}

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<BulkChargePreview> issueMany(List<ApartmentChargeRequest> rows, Long actorId, boolean preview) {
        var prepared = BulkRows.prepare(rows, this::prepare);
        if (!preview) BulkRows.persist(prepared, input -> issuePrepared(input.request(), input, actorId));
        return prepared.stream().map(input -> input.original() == null
                ? new BulkChargePreview(input.householdId(), input.apartment().getApartmentNumber(), input.amount())
                : new BulkChargePreview(input.original().householdId(), input.original().apartmentNumber(), input.amount())).toList();
    }

    private ChargePlan prepare(ApartmentChargeRequest request) {
        String sourceKey = "UC004:" + request.idempotencyKey();
        if ((request.billType() == null) == (request.feeTypeCode() == null)) {
            throw new ResponseStatusException(BAD_REQUEST, "Cần chọn đúng một loại khoản thu.");
        }
        String feeCode = request.billType() != null ? request.billType().feeCode()
                : request.feeTypeCode().toUpperCase(java.util.Locale.ROOT);
        if (isUtility(feeCode)) {
            throw new ResponseStatusException(BAD_REQUEST, "Tiền điện, nước và Internet phải tạo từ chứng từ nhà cung cấp.");
        }
        BigDecimal amount = new BigDecimal(request.amount());
        String description = request.description().trim();

        // The catalog row serializes requests for the same category, including first use in a month.
        var type = feeTypes.findLockedByCode(feeCode)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy loại khoản thu."));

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
            return new ChargePlan(request, feeCode, null, null, null, amount, description, sourceKey,
                    new IssueBillResult(existing.getId(), existing.getCampaignId(), existing.getHouseholdId(),
                            existing.getApartmentNumber(), existing.getAmountDue(), sourceKey, IssueBillOutcome.EXISTING));
        }
        if (type.getObligation() != FeeObligation.MANDATORY || type.getCalculationBasis() != CalculationBasis.PROVIDER_AMOUNT
                || !type.isActive()) {
            throw new ResponseStatusException(CONFLICT, "Danh mục khoản thu riêng không hợp lệ.");
        }

        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        if (!request.dueDate().isAfter(today) || request.dueDate().getYear() > 9999) {
            throw new ResponseStatusException(BAD_REQUEST, "Hạn nộp phải là ngày hợp lệ sau ngày hiện tại tại Việt Nam.");
        }
        var apartment = apartments.findByApartmentNumber(request.apartmentNumber());
        if (apartment == null) {
            throw new ResponseStatusException(NOT_FOUND, "Mã căn hộ không tồn tại.");
        }
        var matches = households.findEffectiveForApartment(apartment.getId(), today);
        if (matches.size() != 1 || (request.householdId() != null && !request.householdId().equals(matches.get(0).getId()))) {
            throw new ResponseStatusException(CONFLICT, "Căn hộ phải có đúng một hộ hiệu lực và khớp hộ đã chọn.");
        }
        var household = matches.get(0);
        long systemId = systemResident.idOrZero();
        if (memberships.findCurrentResidentsByHouseholdId(household.getId(), today).stream()
                .noneMatch(member -> member.getId() != systemId)) {
            throw new ResponseStatusException(CONFLICT, "Hộ đã chọn chưa có cư dân hiệu lực để nhận khoản thu.");
        }
        return new ChargePlan(request, feeCode, type.getName(), apartment, household.getId(), amount, description, sourceKey, null);
    }

    private IssueBillResult issuePrepared(ApartmentChargeRequest request, ChargePlan input, Long actorId) {
        if (input.original() != null) return input.original();
        YearMonth month = YearMonth.now(BUSINESS_ZONE);
        Long campaignId = campaigns.findMonthlyCampaignId(month.atDay(1), input.feeCode(), FeeObligation.MANDATORY,
                        CalculationBasis.PROVIDER_AMOUNT)
                .orElseGet(() -> createMonthlyCampaign(input.feeCode(), input.label(), month, actorId));
        return issuance.issueBill(new IssueBillCommand(campaignId, month, input.feeCode(), input.householdId(),
                input.apartment().getId(), input.apartment().getApartmentNumber(), null, null, null, input.amount(),
                request.dueDate(), input.description(), input.sourceKey(), null));
    }

    private record ChargePlan(ApartmentChargeRequest request, String feeCode, String label,
                              com.example.demo.entity.Apartment apartment, Long householdId, BigDecimal amount,
                              String description, String sourceKey, IssueBillResult original) {}

    @Transactional(readOnly = true)
    public List<ApartmentChargeRequest.ChargeTypeOption> eligibleTypes() {
        return feeTypes.search(true, FeeObligation.MANDATORY, CalculationBasis.PROVIDER_AMOUNT).stream()
                .filter(type -> !isUtility(type.getCode()))
                .map(type -> new ApartmentChargeRequest.ChargeTypeOption(type.getCode(), type.getName())).toList();
    }

    static boolean isUtility(String code) {
        return UTILITY_CODES.contains(code);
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

package com.example.demo.service;

import com.example.demo.dto.FeeCampaignDtos.CreateRequest;
import com.example.demo.dto.FeeCampaignDtos.Detail;
import com.example.demo.dto.FeeCampaignDtos.IssuedBillItem;
import com.example.demo.dto.FeeCampaignDtos.Listing;
import com.example.demo.dto.FeeCampaignDtos.Summary;
import com.example.demo.dto.FeeCampaignDtos.UpdateRequest;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.FeeType;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.BillRepository.CampaignBillStats;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class FeeCampaignService {
    private static final BigDecimal MAX_VND = new BigDecimal("999999999999999");

    private final FeeCampaignRepository campaigns;
    private final FeeTypeRepository feeTypes;
    private final BillRepository bills;

    public FeeCampaignService(
            FeeCampaignRepository campaigns,
            FeeTypeRepository feeTypes,
            BillRepository bills
    ) {
        this.campaigns = campaigns;
        this.feeTypes = feeTypes;
        this.bills = bills;
    }

    @Transactional(readOnly = true)
    public Listing list(
            YearMonth billingMonth,
            String feeTypeCode,
            FeeCampaignStatus status,
            FeeObligation obligation,
            String q,
            Boolean internal,
            int page,
            int size
    ) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(BAD_REQUEST, "Thông số phân trang không hợp lệ.");
        }
        LocalDate monthDate = billingMonth == null ? null : billingMonth.atDay(1);
        String normalizedType = normalizeOptionalCode(feeTypeCode);
        String keyword = q == null || q.isBlank() ? null : q.trim().toLowerCase(Locale.ROOT);

        Page<FeeCampaign> result = campaigns.search(
                monthDate,
                normalizedType,
                status,
                obligation,
                keyword,
                internal,
                ApartmentChargeService.UTILITY_CODES,
                PageRequest.of(page, size)
        );

        List<FeeCampaign> rows = result.getContent();
        if (rows.isEmpty()) {
            return new Listing(List.of(), page, result.getTotalPages(), result.getTotalElements());
        }

        List<Long> ids = rows.stream().map(FeeCampaign::getId).toList();
        Map<Long, CampaignBillStats> statsByCampaign = bills.summarizeByCampaignIds(ids).stream()
                .collect(Collectors.toMap(CampaignBillStats::getCampaignId, Function.identity()));

        Set<String> typeCodes = rows.stream().map(FeeCampaign::getFeeTypeCode).collect(Collectors.toSet());
        Map<String, String> typeNames = feeTypes.findAllById(typeCodes).stream()
                .collect(Collectors.toMap(FeeType::getCode, FeeType::getName));

        List<Summary> items = rows.stream()
                .map(campaign -> toSummary(
                        campaign,
                        typeNames.getOrDefault(campaign.getFeeTypeCode(), campaign.getFeeTypeCode()),
                        statsByCampaign.get(campaign.getId())
                ))
                .toList();

        return new Listing(items, page, result.getTotalPages(), result.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Detail get(long id) {
        FeeCampaign campaign = campaigns.findById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy đợt thu."));
        FeeType feeType = feeTypes.findById(campaign.getFeeTypeCode()).orElse(null);
        List<Bill> issuedBills = bills.findByCampaignIdOrderByIdDesc(id);
        BigDecimal totalAmountDue = issuedBills.stream()
                .filter(bill -> bill.getStatus() != BillStatus.CANCELLED)
                .map(Bill::getAmountDue)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Summary summary = toSummary(
                campaign,
                feeType != null ? feeType.getName() : campaign.getFeeTypeCode(),
                issuedBills.size(),
                totalAmountDue
        );
        List<IssuedBillItem> billItems = issuedBills.stream()
                .map(FeeCampaignService::toIssuedBillItem)
                .toList();
        return new Detail(summary, billItems);
    }

    @Transactional(readOnly = true)
    public List<FeeType> manualTypes() {
        return feeTypes.search(true, null, null).stream()
                .filter(type -> !isInternal(type.getCode(), type.getCalculationBasis())).toList();
    }

    @Transactional
    public List<Summary> createMany(List<CreateRequest> requests, Long actorUserId) {
        return BulkRows.persist(requests, request -> create(request, actorUserId));
    }

    @Transactional
    public Summary create(CreateRequest request, Long actorUserId) {
        String feeTypeCode = normalizeRequiredCode(request.feeTypeCode(), "Mã loại phí");
        FeeType feeType = feeTypes.findById(feeTypeCode)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy loại phí."));
        checkManualType(feeType.getCode(), feeType.getCalculationBasis());
        if (!feeType.isActive()) {
            throw new ResponseStatusException(CONFLICT, "Loại phí đang tạm ngưng, không thể tạo đợt thu mới.");
        }

        validateBillingMonth(request.billingMonth());
        String defaultCode = feeType.getCode() + "-" + request.billingMonth();
        String campaignCode = normalizeRequiredText(request.campaignCode() == null ? defaultCode : request.campaignCode(), "Mã đợt thu", 48);
        String name = request.name() == null ? feeType.getName() : normalizeRequiredText(request.name(), "Tên đợt thu", 160);
        String description = normalizeOptionalText(request.description(), 500);
        LocalDate billingMonth = request.billingMonth().atDay(1);

        validateDates(request.startsOn(), request.endsOn(), request.dueDate(), feeType.getObligation());
        BigDecimal unitPrice = validateUnitPrice(request.unitPrice(), feeType.getCalculationBasis(), feeType.getCode());
        BigDecimal targetAmount = validateTargetAmount(request.targetAmount(), feeType.getObligation());

        if (campaigns.existsByCampaignCodeIgnoreCase(campaignCode)) {
            throw new ResponseStatusException(CONFLICT, "Mã đợt thu đã tồn tại.");
        }
        if (feeType.getObligation() == FeeObligation.MANDATORY
                && campaigns.existsByFeeTypeCodeAndBillingMonthAndObligation(
                feeType.getCode(), billingMonth, FeeObligation.MANDATORY)) {
            throw new ResponseStatusException(
                    CONFLICT,
                    "Mỗi loại phí bắt buộc chỉ được có một đợt thu trong cùng tháng."
            );
        }

        FeeCampaign campaign = new FeeCampaign();
        campaign.setFeeTypeCode(feeType.getCode());
        campaign.setCampaignCode(campaignCode);
        campaign.setName(name);
        campaign.setBillingMonth(billingMonth);
        campaign.setStartsOn(request.startsOn());
        campaign.setEndsOn(request.endsOn());
        campaign.setDueDate(request.dueDate());
        campaign.setObligation(feeType.getObligation());
        campaign.setCalculationBasis(feeType.getCalculationBasis());
        campaign.setUnitPrice(unitPrice);
        campaign.setTargetAmount(targetAmount);
        campaign.setStatus(FeeCampaignStatus.DRAFT);
        campaign.setDescription(description);
        campaign.setCreatedByUserId(actorUserId);

        FeeCampaign saved = campaigns.saveAndFlush(campaign);
        return transitionStatus(saved, FeeCampaignStatus.OPEN);
    }

    @Transactional
    public Summary update(long id, UpdateRequest request) {
        FeeCampaign campaign = campaigns.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy đợt thu."));
        checkManualType(campaign.getFeeTypeCode(), campaign.getCalculationBasis());

        if (campaign.getStatus() == FeeCampaignStatus.CLOSED || campaign.getStatus() == FeeCampaignStatus.CANCELLED) {
            throw new ResponseStatusException(CONFLICT, "Đợt thu đã đóng hoặc hủy, không thể chỉnh sửa.");
        }

        long billCount = bills.countByCampaignId(id);
        String requestedFeeTypeCode = normalizeRequiredCode(request.feeTypeCode(), "Mã loại phí");
        String requestedCampaignCode = normalizeRequiredText(request.campaignCode(), "Mã đợt thu", 48);
        String requestedName = normalizeRequiredText(request.name(), "Tên đợt thu", 160);
        String requestedDescription = normalizeOptionalText(request.description(), 500);
        validateBillingMonth(request.billingMonth());
        LocalDate requestedMonth = request.billingMonth().atDay(1);

        if (campaign.getStatus() == FeeCampaignStatus.DRAFT && billCount == 0) {
            FeeType feeType = feeTypes.findById(requestedFeeTypeCode)
                    .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy loại phí."));
            checkManualType(feeType.getCode(), feeType.getCalculationBasis());
            if (!feeType.getCode().equals(campaign.getFeeTypeCode()) && !feeType.isActive()) {
                throw new ResponseStatusException(CONFLICT, "Loại phí mới đang tạm ngưng, không thể chọn.");
            }

            validateDates(request.startsOn(), request.endsOn(), request.dueDate(), feeType.getObligation());
            BigDecimal unitPrice = validateUnitPrice(request.unitPrice(), feeType.getCalculationBasis(), feeType.getCode());
            BigDecimal targetAmount = validateTargetAmount(request.targetAmount(), feeType.getObligation());

            if (campaigns.existsByCampaignCodeIgnoreCaseAndIdNot(requestedCampaignCode, id)) {
                throw new ResponseStatusException(CONFLICT, "Mã đợt thu đã tồn tại.");
            }
            if (feeType.getObligation() == FeeObligation.MANDATORY
                    && campaigns.existsByFeeTypeCodeAndBillingMonthAndObligationAndIdNot(
                    feeType.getCode(), requestedMonth, FeeObligation.MANDATORY, id)) {
                throw new ResponseStatusException(
                        CONFLICT,
                        "Mỗi loại phí bắt buộc chỉ được có một đợt thu trong cùng tháng."
                );
            }

            campaign.setFeeTypeCode(feeType.getCode());
            campaign.setCampaignCode(requestedCampaignCode);
            campaign.setName(requestedName);
            campaign.setBillingMonth(requestedMonth);
            campaign.setStartsOn(request.startsOn());
            campaign.setEndsOn(request.endsOn());
            campaign.setDueDate(request.dueDate());
            campaign.setObligation(feeType.getObligation());
            campaign.setCalculationBasis(feeType.getCalculationBasis());
            campaign.setUnitPrice(unitPrice);
            campaign.setTargetAmount(targetAmount);
            campaign.setDescription(requestedDescription);

            FeeCampaign saved = campaigns.saveAndFlush(campaign);
            return toSummary(saved, feeType.getName(), 0L, BigDecimal.ZERO);
        }

        // OPEN or already has issued bills: keep type, code, billing month, start date, and unit price immutable.
        boolean immutableChanged = !Objects.equals(campaign.getFeeTypeCode(), requestedFeeTypeCode)
                || !campaign.getCampaignCode().equalsIgnoreCase(requestedCampaignCode)
                || !Objects.equals(campaign.getBillingMonth(), requestedMonth)
                || !Objects.equals(campaign.getStartsOn(), request.startsOn())
                || !sameDecimal(campaign.getUnitPrice(), request.unitPrice());
        if (immutableChanged) {
            throw new ResponseStatusException(
                    CONFLICT,
                    "Đợt thu đã mở hoặc đã phát hành khoản thu; không được sửa loại phí, mã đợt, kỳ thu, ngày bắt đầu hoặc đơn giá."
            );
        }

        if (billCount > 0 && (!Objects.equals(campaign.getEndsOn(), request.endsOn())
                || !Objects.equals(campaign.getDueDate(), request.dueDate()))) {
            throw new ResponseStatusException(
                    CONFLICT,
                    "Đợt thu đã phát hành khoản thu; không được sửa hạn thu hoặc ngày kết thúc."
            );
        }

        validateDates(campaign.getStartsOn(), request.endsOn(), request.dueDate(), campaign.getObligation());
        BigDecimal targetAmount = validateTargetAmount(request.targetAmount(), campaign.getObligation());
        if (billCount > 0 && !sameDecimal(campaign.getTargetAmount(), targetAmount)) {
            throw new ResponseStatusException(CONFLICT, "Đợt thu đã phát hành khoản thu; không được sửa mục tiêu.");
        }

        campaign.setName(requestedName);
        campaign.setDescription(requestedDescription);
        if (billCount == 0) {
            campaign.setEndsOn(request.endsOn());
            campaign.setDueDate(request.dueDate());
            campaign.setTargetAmount(targetAmount);
        }

        FeeCampaign saved = campaigns.saveAndFlush(campaign);
        return buildSummary(saved);
    }

    @Transactional
    public Summary transitionStatus(long id, FeeCampaignStatus targetStatus) {
        if (targetStatus == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Trạng thái đích không được để trống.");
        }
        FeeCampaign campaign = campaigns.findLockedById(id)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy đợt thu."));
        return transitionStatus(campaign, targetStatus);
    }

    private Summary transitionStatus(FeeCampaign campaign, FeeCampaignStatus targetStatus) {
        checkManualType(campaign.getFeeTypeCode(), campaign.getCalculationBasis());

        FeeCampaignStatus current = campaign.getStatus();
        if (current == targetStatus) {
            return buildSummary(campaign);
        }

        long billCount = bills.countByCampaignId(campaign.getId());

        if (current == FeeCampaignStatus.DRAFT) {
            if (targetStatus == FeeCampaignStatus.OPEN) {
                FeeType feeType = feeTypes.findById(campaign.getFeeTypeCode())
                        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy loại phí."));
                if (!feeType.isActive()) {
                    throw new ResponseStatusException(CONFLICT, "Loại phí đang tạm ngưng, không thể mở đợt thu.");
                }
                campaign.setStatus(FeeCampaignStatus.OPEN);
            } else if (targetStatus == FeeCampaignStatus.CANCELLED) {
                campaign.setStatus(FeeCampaignStatus.CANCELLED);
            } else {
                throw new ResponseStatusException(CONFLICT, "Đợt thu DRAFT chỉ có thể chuyển sang OPEN hoặc CANCELLED.");
            }
        } else if (current == FeeCampaignStatus.OPEN) {
            if (targetStatus == FeeCampaignStatus.CLOSED) {
                campaign.setStatus(FeeCampaignStatus.CLOSED);
            } else if (targetStatus == FeeCampaignStatus.CANCELLED) {
                if (billCount > 0) {
                    throw new ResponseStatusException(
                            CONFLICT,
                            "Đợt thu đã phát hành khoản thu, không thể chuyển sang CANCELLED; hãy đóng đợt thu (CLOSED)."
                    );
                }
                campaign.setStatus(FeeCampaignStatus.CANCELLED);
            } else {
                throw new ResponseStatusException(CONFLICT, "Đợt thu OPEN không thể chuyển về DRAFT.");
            }
        } else {
            throw new ResponseStatusException(
                    CONFLICT,
                    "Đợt thu ở trạng thái " + current + " không thể chuyển trạng thái."
            );
        }

        FeeCampaign saved = campaigns.saveAndFlush(campaign);
        return buildSummary(saved);
    }

    private Summary buildSummary(FeeCampaign campaign) {
        FeeType feeType = feeTypes.findById(campaign.getFeeTypeCode()).orElse(null);
        List<CampaignBillStats> statsList = bills.summarizeByCampaignIds(List.of(campaign.getId()));
        CampaignBillStats stats = statsList.isEmpty() ? null : statsList.get(0);
        return toSummary(
                campaign,
                feeType != null ? feeType.getName() : campaign.getFeeTypeCode(),
                stats
        );
    }

    private static void validateDates(
            LocalDate startsOn,
            LocalDate endsOn,
            LocalDate dueDate,
            FeeObligation obligation
    ) {
        if (startsOn == null || endsOn == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày bắt đầu và ngày kết thúc không được để trống.");
        }
        if (endsOn.isBefore(startsOn)) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu.");
        }
        if (startsOn.getYear() < 1000 || startsOn.getYear() > 9999 || endsOn.getYear() > 9999
                || (dueDate != null && (dueDate.getYear() < 1000 || dueDate.getYear() > 9999))) {
            throw new ResponseStatusException(BAD_REQUEST, "Ngày phải nằm trong khoảng năm 1000 đến 9999.");
        }
        if (obligation == FeeObligation.MANDATORY && dueDate == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Đợt thu bắt buộc phải có hạn thu.");
        }
        if (dueDate != null && dueDate.isBefore(startsOn)) {
            throw new ResponseStatusException(BAD_REQUEST, "Hạn thu phải lớn hơn hoặc bằng ngày bắt đầu.");
        }
    }

    private static void validateBillingMonth(YearMonth month) {
        if (month == null || month.getYear() < 1000 || month.getYear() > 9999) {
            throw new ResponseStatusException(BAD_REQUEST, "Kỳ thu phải nằm trong khoảng 1000-01 đến 9999-12.");
        }
    }

    private static boolean isInternal(String code, CalculationBasis basis) {
        return basis == CalculationBasis.PROVIDER_AMOUNT && !ApartmentChargeService.isUtility(code);
    }

    private static void checkManualType(String code, CalculationBasis basis) {
        if (isInternal(code, basis)) {
            throw new ResponseStatusException(CONFLICT, "Đợt này do chức năng khoản thu riêng quản lý.");
        }
    }

    private static BigDecimal validateUnitPrice(BigDecimal raw, CalculationBasis basis, String feeTypeCode) {
        BigDecimal fixedPrice = ParkingFeeRates.unitPrice(feeTypeCode);
        if (basis == CalculationBasis.VEHICLE_COUNT && fixedPrice != null) {
            if (raw != null && raw.compareTo(fixedPrice) != 0) {
                throw new ResponseStatusException(BAD_REQUEST,
                        "Đơn giá phí gửi xe do hệ thống quy định là " + fixedPrice.toPlainString() + " VND/xe/tháng.");
            }
            return fixedPrice;
        }
        if (basis == CalculationBasis.AREA || basis == CalculationBasis.VEHICLE_COUNT) {
            if (raw == null) {
                throw new ResponseStatusException(
                        BAD_REQUEST,
                        "Đợt thu theo diện tích hoặc số xe phải khai báo đơn giá (unitPrice) rõ ràng."
                );
            }
            BigDecimal price = normalizeVnd(raw, "unitPrice", false);
            if (basis == CalculationBasis.AREA && "SERVICE".equalsIgnoreCase(feeTypeCode)
                    && (price.compareTo(new BigDecimal("2500")) < 0 || price.compareTo(new BigDecimal("16500")) > 0)) {
                throw new ResponseStatusException(BAD_REQUEST, "Phí dịch vụ phải từ 2.500 đến 16.500 VND/m²/tháng.");
            }
            if (basis == CalculationBasis.AREA && "MANAGEMENT".equalsIgnoreCase(feeTypeCode)
                    && price.compareTo(new BigDecimal("7000")) < 0) {
                throw new ResponseStatusException(BAD_REQUEST, "Phí quản lý tối thiểu 7.000 VND/m²/tháng.");
            }
            return price;
        }
        if (raw != null) {
            throw new ResponseStatusException(
                    BAD_REQUEST,
                    "Đợt thu " + basis + " không dùng đơn giá unitPrice."
            );
        }
        return null;
    }

    private static BigDecimal validateTargetAmount(BigDecimal raw, FeeObligation obligation) {
        if (raw == null) {
            return null;
        }
        if (obligation != FeeObligation.VOLUNTARY) {
            throw new ResponseStatusException(BAD_REQUEST, "Chỉ đợt đóng góp tự nguyện mới được đặt targetAmount.");
        }
        return normalizeVnd(raw, "targetAmount", true);
    }

    private static BigDecimal normalizeVnd(BigDecimal raw, String field, boolean strictlyPositive) {
        boolean invalidSign = strictlyPositive
                ? raw.compareTo(BigDecimal.ZERO) <= 0
                : raw.compareTo(BigDecimal.ZERO) < 0;
        if (invalidSign || raw.compareTo(MAX_VND) > 0) {
            throw new ResponseStatusException(
                    BAD_REQUEST,
                    field + (strictlyPositive ? " phải lớn hơn 0" : " phải lớn hơn hoặc bằng 0") + " và trong giới hạn VND."
            );
        }
        if (raw.stripTrailingZeros().scale() > 0) {
            throw new ResponseStatusException(BAD_REQUEST, field + " phải là số nguyên VND.");
        }
        return raw.setScale(0, RoundingMode.UNNECESSARY);
    }

    private static boolean sameDecimal(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    private static String normalizeOptionalCode(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeRequiredCode(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, label + " không được để trống.");
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String normalizeRequiredText(String raw, String label, int maxLen) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, label + " không được để trống.");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new ResponseStatusException(BAD_REQUEST, label + " tối đa " + maxLen + " ký tự.");
        }
        if (!hasMeaningfulSafeText(trimmed)) {
            throw new ResponseStatusException(BAD_REQUEST, "Text must contain letters or numbers and cannot contain angle brackets.");
        }
        return trimmed;
    }

    private static String normalizeOptionalText(String raw, int maxLen) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new ResponseStatusException(BAD_REQUEST, "Mô tả tối đa " + maxLen + " ký tự.");
        }
        if (!hasMeaningfulSafeText(trimmed)) {
            throw new ResponseStatusException(BAD_REQUEST, "Description must contain letters or numbers and cannot contain angle brackets.");
        }
        return trimmed;
    }

    private static boolean hasMeaningfulSafeText(String value) {
        return value.codePoints().anyMatch(Character::isLetterOrDigit)
                && value.codePoints().noneMatch(cp -> Character.isISOControl(cp) || cp == '<' || cp == '>');
    }

    private static Summary toSummary(FeeCampaign campaign, String feeTypeName, CampaignBillStats stats) {
        long count = stats == null ? 0L : stats.getBillCount();
        BigDecimal total = stats == null || stats.getTotalAmountDue() == null
                ? BigDecimal.ZERO
                : stats.getTotalAmountDue();
        return toSummary(campaign, feeTypeName, count, total);
    }

    private static Summary toSummary(
            FeeCampaign campaign,
            String feeTypeName,
            long billCount,
            BigDecimal totalAmountDue
    ) {
        return new Summary(
                campaign.getId(),
                campaign.getFeeTypeCode(),
                feeTypeName,
                campaign.getCampaignCode(),
                campaign.getName(),
                YearMonth.from(campaign.getBillingMonth()),
                campaign.getStartsOn(),
                campaign.getEndsOn(),
                campaign.getDueDate(),
                campaign.getObligation(),
                campaign.getCalculationBasis(),
                campaign.getUnitPrice(),
                campaign.getTargetAmount(),
                campaign.getStatus(),
                campaign.getDescription(),
                billCount,
                totalAmountDue,
                campaign.getCreatedByUserId(),
                campaign.getCreatedAt()
        );
    }

    private static IssuedBillItem toIssuedBillItem(Bill bill) {
        return new IssuedBillItem(
                bill.getId(),
                bill.getHouseholdId(),
                bill.getApartmentNumber(),
                bill.getQuantity(),
                bill.getAreaM2(),
                bill.getUnitPriceSnapshot(),
                bill.getAmountDue(),
                bill.getDueDate(),
                bill.getStatus(),
                bill.getDescription(),
                bill.getSourceKey(),
                bill.getCreatedAt()
        );
    }
}

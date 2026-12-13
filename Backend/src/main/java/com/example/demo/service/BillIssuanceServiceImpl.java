package com.example.demo.service;

import com.example.demo.dto.BillIssuanceDtos.IssueBillCommand;
import com.example.demo.dto.BillIssuanceDtos.IssueBillOutcome;
import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Household;
import com.example.demo.entity.UtilityCharge;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.UtilityChargeRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Objects;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class BillIssuanceServiceImpl implements BillIssuanceService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal MAX_VND = new BigDecimal("999999999999999");
    private static final int MAX_LOCK_ATTEMPTS = 3;

    private final FeeCampaignRepository campaigns;
    private final BillRepository bills;
    private final ApartmentRepository apartments;
    private final UtilityChargeRepository utilityCharges;
    private final NotificationService notificationService;
    private final EntityManager entities;
    private final TransactionTemplate writeTemplate;
    private final TransactionTemplate readTemplate;

    public BillIssuanceServiceImpl(
            FeeCampaignRepository campaigns,
            BillRepository bills,
            ApartmentRepository apartments,
            UtilityChargeRepository utilityCharges,
            NotificationService notificationService,
            EntityManager entities,
            PlatformTransactionManager transactionManager
    ) {
        this.campaigns = campaigns;
        this.bills = bills;
        this.apartments = apartments;
        this.utilityCharges = utilityCharges;
        this.notificationService = notificationService;
        this.entities = entities;

        this.writeTemplate = new TransactionTemplate(transactionManager);
        this.writeTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        this.readTemplate = new TransactionTemplate(transactionManager);
        this.readTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.readTemplate.setReadOnly(true);
    }

    @Override
    public IssueBillResult issueBill(IssueBillCommand command) {
        NormalizedCommand normalized = validateAndNormalize(command);

        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            try {
                return executeIssue(normalized);
            } catch (DataIntegrityViolationException ex) {
                throw translateDuplicateConstraint(ex);
            }
        }

        for (int attempt = 1; ; attempt++) {
            try {
                return writeTemplate.execute(status -> executeIssue(normalized));
            } catch (PessimisticLockingFailureException ex) {
                if (attempt == MAX_LOCK_ATTEMPTS) {
                    throw ex;
                }
            } catch (DataIntegrityViolationException ex) {
                IssueBillResult existing = resolveConcurrentConflict(normalized, ex);
                if (existing != null) {
                    return existing;
                }
                throw translateDuplicateConstraint(ex);
            }
        }
    }

    private IssueBillResult executeIssue(NormalizedCommand cmd) {
        FeeCampaign campaign = campaigns.findLockedById(cmd.campaignId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy đợt thu."));

        Household household = entities.find(Household.class, cmd.householdId(), LockModeType.PESSIMISTIC_WRITE);
        if (household == null) {
            throw new ResponseStatusException(NOT_FOUND, "Không tìm thấy hộ gia đình.");
        }

        Apartment apartment = apartments.findById(household.getApartmentId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy căn hộ của hộ gia đình."));

        validateCampaignAndContext(cmd, campaign, household, apartment);

        UtilityCharge utilityCharge = null;
        if (cmd.utilityChargeId() != null) {
            utilityCharge = utilityCharges.findLockedById(cmd.utilityChargeId())
                    .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy chứng từ tiện ích."));
            validateUtilityChargeContext(cmd, campaign, utilityCharge);
        }

        LocalDate resolvedDueDate = resolveDueDate(cmd, campaign);
        Bill existingBySource = bills.findLockedBySourceKey(cmd.sourceKey()).orElse(null);
        ValidatedAmounts amounts = validateAmounts(cmd, campaign, utilityCharge, existingBySource);

        if (existingBySource != null) {
            assertPayloadMatches(existingBySource, cmd, campaign, apartment, resolvedDueDate, amounts, utilityCharge);
            return toResult(existingBySource, IssueBillOutcome.EXISTING);
        }

        boolean adHoc = campaign.getObligation() == FeeObligation.MANDATORY
                && campaign.getCalculationBasis() == CalculationBasis.PROVIDER_AMOUNT && cmd.utilityChargeId() == null
                && !ApartmentChargeService.isUtility(campaign.getFeeTypeCode())
                && cmd.sourceKey().matches("UC004:[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
        Bill existingByCampaignHousehold = adHoc ? null : bills
                .findLockedByCampaignIdAndHouseholdId(cmd.campaignId(), cmd.householdId())
                .orElse(null);
        if (existingByCampaignHousehold != null) {
            throw new ResponseStatusException(
                    CONFLICT,
                    "Hộ gia đình đã có khoản thu trong đợt này với source_key khác."
            );
        }

        if (campaign.getCalculationBasis() == CalculationBasis.AREA) {
            LocalDate cutoff = cmd.billingMonth().atDay(1);
            if (household.getStartDate().isAfter(cutoff)
                    || (household.getEndDate() != null && !household.getEndDate().isAfter(cutoff))) {
                throw new ResponseStatusException(CONFLICT, "Hộ không còn thuộc danh sách hiệu lực tại ngày chốt kỳ.");
            }
        }

        if (campaign.getStatus() != FeeCampaignStatus.OPEN) {
            throw new ResponseStatusException(
                    CONFLICT,
                    "Đợt thu phải ở trạng thái OPEN mới được phát hành khoản thu mới."
            );
        }

        if (utilityCharge != null && utilityCharge.getBillId() != null) {
            throw new ResponseStatusException(CONFLICT, "Chứng từ tiện ích đã được gắn vào khoản thu khác.");
        }

        Bill bill = new Bill();
        bill.setApartmentNumber(apartment.getApartmentNumber());
        bill.setBillType(mapLegacyBillType(campaign.getFeeTypeCode(), campaign.getObligation()));
        bill.setAmount(amounts.amountDue() != null ? amounts.amountDue().doubleValue() : 0.0d);
        bill.setDueDate(resolvedDueDate);
        bill.setDescription(cmd.description());
        bill.setStatus(BillStatus.UNPAID);
        bill.setCreatedAt(LocalDateTime.now(BUSINESS_ZONE));

        bill.setHouseholdId(household.getId());
        bill.setCampaignId(campaign.getId());
        bill.setObligation(campaign.getObligation());
        bill.setCalculationBasis(campaign.getCalculationBasis());
        bill.setQuantity(cmd.quantity());
        bill.setAreaM2(amounts.areaM2());
        bill.setUnitPriceSnapshot(amounts.unitPriceSnapshot());
        bill.setAmountDue(amounts.amountDue());
        bill.setSourceKey(cmd.sourceKey());
        bill.setAdHoc(adHoc);

        Bill saved = bills.saveAndFlush(bill);
        if (utilityCharge != null) {
            utilityCharge.setBillId(saved.getId());
            utilityCharges.saveAndFlush(utilityCharge);
        }
        if (notificationService != null) {
            notificationService.notifyBillIssued(saved, campaign);
        }

        return toResult(saved, IssueBillOutcome.CREATED);
    }

    private IssueBillResult resolveConcurrentConflict(NormalizedCommand cmd, DataIntegrityViolationException ex) {
        if (!isDuplicateKeyViolation(ex)) {
            return null;
        }
        return readTemplate.execute(status -> {
            Bill existing = bills.findBySourceKey(cmd.sourceKey()).orElse(null);
            if (existing == null) {
                return null;
            }
            FeeCampaign campaign = campaigns.findById(cmd.campaignId()).orElse(null);
            Household household = entities.find(Household.class, cmd.householdId());
            Apartment apartment = household == null ? null : apartments.findById(household.getApartmentId()).orElse(null);
            if (campaign == null || apartment == null) {
                return null;
            }
            UtilityCharge utilityCharge = cmd.utilityChargeId() == null
                    ? null
                    : utilityCharges.findById(cmd.utilityChargeId()).orElse(null);
            LocalDate resolvedDueDate = resolveDueDate(cmd, campaign);
            ValidatedAmounts amounts = validateAmounts(cmd, campaign, utilityCharge, existing);
            assertPayloadMatches(existing, cmd, campaign, apartment, resolvedDueDate, amounts, utilityCharge);
            return toResult(existing, IssueBillOutcome.EXISTING);
        });
    }

    private NormalizedCommand validateAndNormalize(IssueBillCommand command) {
        if (command == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Thiếu dữ liệu phát hành khoản thu.");
        }
        if (command.campaignId() == null || command.campaignId() <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "campaignId phải là số dương.");
        }
        if (command.householdId() == null || command.householdId() <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "householdId phải là số dương.");
        }
        if (command.billingMonth() == null) {
            throw new ResponseStatusException(BAD_REQUEST, "billingMonth không được để trống.");
        }
        if (command.feeTypeCode() == null || command.feeTypeCode().isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "feeTypeCode không được để trống.");
        }
        if (command.sourceKey() == null || command.sourceKey().isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "sourceKey không được để trống.");
        }
        String sourceKey = command.sourceKey().trim();
        if (sourceKey.length() > 128) {
            throw new ResponseStatusException(BAD_REQUEST, "sourceKey tối đa 128 ký tự.");
        }
        String feeTypeCode = command.feeTypeCode().trim().toUpperCase(Locale.ROOT);
        String apartmentNumber = command.apartmentNumber() == null || command.apartmentNumber().isBlank()
                ? null
                : command.apartmentNumber().trim();
        String description = command.description() == null || command.description().isBlank()
                ? null
                : command.description().trim();
        if (description != null && description.length() > 255) {
            throw new ResponseStatusException(BAD_REQUEST, "description tối đa 255 ký tự.");
        }
        if (command.apartmentId() != null && command.apartmentId() <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "apartmentId phải là số dương.");
        }
        if (command.utilityChargeId() != null && command.utilityChargeId() <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "utilityChargeId phải là số dương.");
        }
        return new NormalizedCommand(
                command.campaignId(),
                command.billingMonth(),
                feeTypeCode,
                command.householdId(),
                command.apartmentId(),
                apartmentNumber,
                command.quantity(),
                command.areaM2(),
                command.unitPriceSnapshot(),
                command.amountDue(),
                command.dueDate(),
                description,
                sourceKey,
                command.utilityChargeId()
        );
    }

    private void validateCampaignAndContext(
            NormalizedCommand cmd,
            FeeCampaign campaign,
            Household household,
            Apartment apartment
    ) {
        if (!campaign.getFeeTypeCode().equals(cmd.feeTypeCode())) {
            throw new ResponseStatusException(BAD_REQUEST, "feeTypeCode không khớp với đợt thu.");
        }
        YearMonth campaignMonth = YearMonth.from(campaign.getBillingMonth());
        if (!campaignMonth.equals(cmd.billingMonth())) {
            throw new ResponseStatusException(BAD_REQUEST, "billingMonth không khớp với đợt thu.");
        }
        if (cmd.apartmentId() != null && !Objects.equals(household.getApartmentId(), cmd.apartmentId())) {
            throw new ResponseStatusException(BAD_REQUEST, "apartmentId không khớp với hộ gia đình.");
        }
        if (cmd.apartmentNumber() != null && !Objects.equals(apartment.getApartmentNumber(), cmd.apartmentNumber())) {
            throw new ResponseStatusException(BAD_REQUEST, "apartmentNumber không khớp với căn hộ của hộ gia đình.");
        }
    }

    private void validateUtilityChargeContext(
            NormalizedCommand cmd,
            FeeCampaign campaign,
            UtilityCharge utilityCharge
    ) {
        if (campaign.getCalculationBasis() != CalculationBasis.PROVIDER_AMOUNT) {
            throw new ResponseStatusException(BAD_REQUEST, "Chỉ đợt thu PROVIDER_AMOUNT mới được gắn utilityChargeId.");
        }
        if (!Objects.equals(utilityCharge.getHouseholdId(), cmd.householdId())) {
            throw new ResponseStatusException(CONFLICT, "Chứng từ tiện ích không thuộc hộ gia đình được chỉ định.");
        }
        if (!Objects.equals(utilityCharge.getFeeTypeCode(), campaign.getFeeTypeCode())) {
            throw new ResponseStatusException(CONFLICT, "Loại phí chứng từ tiện ích không khớp đợt thu.");
        }
        if (!Objects.equals(utilityCharge.getBillingMonth(), campaign.getBillingMonth())) {
            throw new ResponseStatusException(CONFLICT, "Kỳ chứng từ tiện ích không khớp đợt thu.");
        }
    }

    private LocalDate resolveDueDate(NormalizedCommand cmd, FeeCampaign campaign) {
        LocalDate resolved = cmd.dueDate() != null ? cmd.dueDate() : campaign.getDueDate();
        if (campaign.getObligation() == FeeObligation.MANDATORY && resolved == null) {
            throw new ResponseStatusException(BAD_REQUEST, "Khoản thu bắt buộc phải có dueDate.");
        }
        return resolved;
    }

    private ValidatedAmounts validateAmounts(
            NormalizedCommand cmd,
            FeeCampaign campaign,
            UtilityCharge utilityCharge,
            Bill existing
    ) {
        CalculationBasis basis = campaign.getCalculationBasis();
        FeeObligation obligation = campaign.getObligation();

        if (basis == CalculationBasis.AREA) {
            if (cmd.quantity() != null) {
                throw new ResponseStatusException(BAD_REQUEST, "Khoản thu theo diện tích không dùng quantity.");
            }
            if (cmd.utilityChargeId() != null) {
                throw new ResponseStatusException(BAD_REQUEST, "Khoản thu theo diện tích không dùng utilityChargeId.");
            }
            BigDecimal area = normalizeArea(cmd.areaM2());
            BigDecimal unitPrice = normalizeVnd(cmd.unitPriceSnapshot(), "unitPriceSnapshot");
            assertMatchesCampaignPrice(unitPrice, campaign.getUnitPrice());
            BigDecimal expected = area.multiply(unitPrice).setScale(0, RoundingMode.HALF_UP);
            BigDecimal amountDue = normalizeVnd(cmd.amountDue(), "amountDue");
            if (amountDue.compareTo(expected) != 0) {
                throw new ResponseStatusException(BAD_REQUEST, "amountDue không khớp ROUND(areaM2 * unitPriceSnapshot, 0).");
            }
            return new ValidatedAmounts(area, unitPrice, amountDue);
        }

        if (basis == CalculationBasis.VEHICLE_COUNT) {
            if (cmd.areaM2() != null) {
                throw new ResponseStatusException(BAD_REQUEST, "Khoản thu theo số xe không dùng areaM2.");
            }
            if (cmd.utilityChargeId() != null) {
                throw new ResponseStatusException(BAD_REQUEST, "Khoản thu theo số xe không dùng utilityChargeId.");
            }
            if (cmd.quantity() == null || cmd.quantity() <= 0) {
                throw new ResponseStatusException(BAD_REQUEST, "quantity phải lớn hơn 0.");
            }
            BigDecimal unitPrice = normalizeVnd(cmd.unitPriceSnapshot(), "unitPriceSnapshot");
            BigDecimal fixedPrice = ParkingFeeRates.unitPrice(campaign.getFeeTypeCode());
            // Existing requests are checked against their original issued snapshot below.
            BigDecimal expectedPrice = fixedPrice == null ? campaign.getUnitPrice()
                    : existing == null ? fixedPrice : existing.getUnitPriceSnapshot();
            assertMatchesCampaignPrice(unitPrice, expectedPrice);
            BigDecimal expected = unitPrice.multiply(BigDecimal.valueOf(cmd.quantity()));
            BigDecimal amountDue = normalizeVnd(cmd.amountDue(), "amountDue");
            if (amountDue.compareTo(expected) != 0) {
                throw new ResponseStatusException(BAD_REQUEST, "amountDue không khớp quantity * unitPriceSnapshot.");
            }
            return new ValidatedAmounts(null, unitPrice, amountDue);
        }

        if (cmd.areaM2() != null || cmd.quantity() != null || cmd.unitPriceSnapshot() != null) {
            throw new ResponseStatusException(BAD_REQUEST, "Khoản thu này không dùng areaM2, quantity hay unitPriceSnapshot.");
        }

        if (basis == CalculationBasis.PROVIDER_AMOUNT) {
            BigDecimal amountDue = normalizeVnd(cmd.amountDue(), "amountDue");
            if (utilityCharge != null) {
                BigDecimal reported = normalizeVnd(utilityCharge.getReportedAmount(), "reportedAmount");
                if (amountDue.compareTo(reported) != 0) {
                    throw new ResponseStatusException(CONFLICT, "amountDue không khớp số tiền thông báo của nhà cung cấp.");
                }
            }
            return new ValidatedAmounts(null, null, amountDue);
        }

        if (obligation == FeeObligation.VOLUNTARY) {
            if (cmd.amountDue() != null) {
                throw new ResponseStatusException(BAD_REQUEST, "Khoản đóng góp tự nguyện phải để amountDue = null.");
            }
            return new ValidatedAmounts(null, null, null);
        }

        throw new ResponseStatusException(BAD_REQUEST, "Cấu hình loại phí không hợp lệ.");
    }

    private void assertPayloadMatches(
            Bill existing,
            NormalizedCommand cmd,
            FeeCampaign campaign,
            Apartment apartment,
            LocalDate resolvedDueDate,
            ValidatedAmounts amounts,
            UtilityCharge utilityCharge
    ) {
        boolean matches = Objects.equals(existing.getCampaignId(), cmd.campaignId())
                && Objects.equals(existing.getHouseholdId(), cmd.householdId())
                && Objects.equals(existing.getApartmentNumber(), apartment.getApartmentNumber())
                && existing.getObligation() == campaign.getObligation()
                && existing.getCalculationBasis() == campaign.getCalculationBasis()
                && Objects.equals(existing.getQuantity(), cmd.quantity())
                && compareNullableDecimal(existing.getAreaM2(), amounts.areaM2())
                && compareNullableDecimal(existing.getUnitPriceSnapshot(), amounts.unitPriceSnapshot())
                && compareNullableDecimal(existing.getAmountDue(), amounts.amountDue())
                && Objects.equals(existing.getDueDate(), resolvedDueDate)
                && Objects.equals(normalizeText(existing.getDescription()), cmd.description());

        if (!matches) {
            throw new ResponseStatusException(
                    CONFLICT,
                    "source_key đã tồn tại với nội dung khác; không được ghi đè khoản thu đã phát hành."
            );
        }
        if (utilityCharge != null && utilityCharge.getBillId() != null
                && !Objects.equals(utilityCharge.getBillId(), existing.getId())) {
            throw new ResponseStatusException(
                    CONFLICT,
                    "Chứng từ tiện ích đã gắn với một khoản thu khác."
            );
        }
    }

    private static BigDecimal normalizeArea(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(BAD_REQUEST, "areaM2 phải lớn hơn 0.");
        }
        try {
            return raw.stripTrailingZeros().scale() > 2
                    ? rejectScale("areaM2 tối đa 2 chữ số thập phân.")
                    : raw.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new ResponseStatusException(BAD_REQUEST, "areaM2 tối đa 2 chữ số thập phân.");
        }
    }

    private static BigDecimal normalizeVnd(BigDecimal raw, String fieldName) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) < 0 || raw.compareTo(MAX_VND) > 0) {
            throw new ResponseStatusException(BAD_REQUEST, fieldName + " phải là số nguyên không âm trong giới hạn VND.");
        }
        if (raw.stripTrailingZeros().scale() > 0) {
            throw new ResponseStatusException(BAD_REQUEST, fieldName + " phải là số nguyên VND (không có phần thập phân).");
        }
        return raw.setScale(0, RoundingMode.UNNECESSARY);
    }

    private static BigDecimal rejectScale(String message) {
        throw new ResponseStatusException(BAD_REQUEST, message);
    }

    private static void assertMatchesCampaignPrice(BigDecimal snapshot, BigDecimal campaignPrice) {
        if (campaignPrice != null && snapshot.compareTo(campaignPrice.setScale(0, RoundingMode.UNNECESSARY)) != 0) {
            throw new ResponseStatusException(BAD_REQUEST, "unitPriceSnapshot không khớp đơn giá của đợt thu.");
        }
    }

    private static boolean compareNullableDecimal(BigDecimal left, BigDecimal right) {
        if (left == null && right == null) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return left.compareTo(right) == 0;
    }

    private static String normalizeText(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static BillType mapLegacyBillType(String feeTypeCode, FeeObligation obligation) {
        if (obligation == FeeObligation.VOLUNTARY || "CONTRIBUTION".equals(feeTypeCode)) {
            return BillType.CONTRIBUTION;
        }
        return switch (feeTypeCode) {
            case "UC004_FIXED_COST" -> BillType.FIXED_COST;
            case "UC004_SERVICE_COST" -> BillType.SERVICE_COST;
            case "SERVICE", "MANAGEMENT" -> BillType.SERVICE_COST;
            case "ELECTRICITY" -> BillType.ELECTRICITY;
            case "WATER" -> BillType.WATER;
            case "MOTORBIKE_PARKING", "CAR_PARKING" -> BillType.FIXED_COST;
            default -> BillType.OTHER;
        };
    }

    private static IssueBillResult toResult(Bill bill, IssueBillOutcome outcome) {
        return new IssueBillResult(
                bill.getId(),
                bill.getCampaignId(),
                bill.getHouseholdId(),
                bill.getApartmentNumber(),
                bill.getAmountDue(),
                bill.getSourceKey(),
                outcome
        );
    }

    private static ResponseStatusException translateDuplicateConstraint(DataIntegrityViolationException ex) {
        if (isDuplicateKeyViolation(ex)) {
            return new ResponseStatusException(CONFLICT, "Khoản thu đã tồn tại hoặc xung đột khóa trùng.");
        }
        return new ResponseStatusException(BAD_REQUEST, "Dữ liệu khoản thu không hợp lệ.");
    }

    private static boolean isDuplicateKeyViolation(DataIntegrityViolationException ex) {
        Throwable cause = ex.getMostSpecificCause();
        return cause instanceof SQLException sql && sql.getErrorCode() == 1062;
    }

    private record NormalizedCommand(
            Long campaignId,
            YearMonth billingMonth,
            String feeTypeCode,
            Long householdId,
            Long apartmentId,
            String apartmentNumber,
            Integer quantity,
            BigDecimal areaM2,
            BigDecimal unitPriceSnapshot,
            BigDecimal amountDue,
            LocalDate dueDate,
            String description,
            String sourceKey,
            Long utilityChargeId
    ) {}

    private record ValidatedAmounts(
            BigDecimal areaM2,
            BigDecimal unitPriceSnapshot,
            BigDecimal amountDue
    ) {}
}

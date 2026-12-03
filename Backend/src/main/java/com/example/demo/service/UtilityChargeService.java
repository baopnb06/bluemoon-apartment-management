package com.example.demo.service;

import com.example.demo.dto.UtilityDtos.Charge;
import com.example.demo.dto.UtilityDtos.CreateCharge;
import com.example.demo.dto.UtilityDtos.FeeType;
import com.example.demo.dto.UtilityDtos.Filters;
import com.example.demo.dto.UtilityDtos.HouseholdOption;
import com.example.demo.dto.UtilityDtos.HouseholdTotal;
import com.example.demo.dto.UtilityDtos.Issuance;
import com.example.demo.dto.UtilityDtos.Listing;
import com.example.demo.dto.UtilityDtos.Notice;
import com.example.demo.dto.UtilityDtos.Summary;
import com.example.demo.dto.UtilityDtos.TypeTotal;
import com.example.demo.entity.UtilityCharge;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.UtilityChargeRepository;
import com.example.demo.repository.UtilityChargeRepository.HouseholdTypeTotal;
import com.example.demo.repository.UtilityChargeRepository.Row;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class UtilityChargeService {
    private static final Pattern BILLING_MONTH = Pattern.compile("[1-9][0-9]{3}-(0[1-9]|1[0-2])");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999999");
    private static final Issuance ISSUANCE = new Issuance(false,
            "Chưa thể phát hành vì dịch vụ phát hành khoản thu FEE-01 chưa có trên phiên bản này.");

    private final UtilityChargeRepository charges;
    private final HouseholdRepository households;

    public UtilityChargeService(UtilityChargeRepository charges, HouseholdRepository households) {
        this.charges = charges;
        this.households = households;
    }

    @Transactional(readOnly = true)
    public Listing list(Filters filters, int page, int size) {
        var criteria = criteria(filters);
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw bad("Trang hoặc kích thước trang không hợp lệ.");
        }
        var rows = charges.search(criteria.month(), criteria.householdId(), criteria.feeType(), criteria.issued(),
                criteria.query(), PageRequest.of(page, size));
        return new Listing(rows.map(UtilityChargeService::describe).getContent(), page,
                rows.getTotalPages(), rows.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Summary summary(Filters filters) {
        var criteria = criteria(filters);
        var groups = charges.totals(criteria.month(), criteria.householdId(), criteria.feeType(), criteria.issued(),
                criteria.query());
        Map<FeeType, Totals> byType = new EnumMap<>(FeeType.class);
        Map<Long, Totals> byHousehold = new LinkedHashMap<>();
        Totals overall = new Totals(null);
        for (HouseholdTypeTotal group : groups) {
            byType.computeIfAbsent(FeeType.valueOf(group.getFeeTypeCode()), key -> new Totals(null)).add(group);
            byHousehold.computeIfAbsent(group.getHouseholdId(), key -> new Totals(group)).add(group);
            overall.add(group);
        }
        List<TypeTotal> types = Arrays.stream(FeeType.values()).map(type -> {
            Totals total = byType.get(type);
            return total == null ? new TypeTotal(type, 0, BigDecimal.ZERO) : new TypeTotal(type, total.count, total.amount);
        }).toList();
        List<HouseholdTotal> households = byHousehold.values().stream().map(total -> new HouseholdTotal(
                total.household.getHouseholdId(), total.household.getHouseholdCode(),
                total.household.getApartmentNumber(), total.count, total.amount)).toList();
        return new Summary(households.size(), overall.count, overall.amount, types, households, ISSUANCE);
    }

    @Transactional(readOnly = true)
    public List<HouseholdOption> householdOptions(String monthValue) {
        YearMonth month = monthValue == null ? null : parseMonth(monthValue);
        LocalDate first = month == null ? null : month.atDay(1);
        LocalDate last = month == null ? null : month.atEndOfMonth();
        return households.utilityOptions(first, last).stream().map(row -> new HouseholdOption(
                row.getId(), row.getHouseholdCode(), row.getApartmentNumber(), row.getStartDate(), row.getEndDate())).toList();
    }

    @Transactional(readOnly = true)
    public Charge detail(long id) {
        checkId(id);
        return charges.detail(id).map(UtilityChargeService::describe).orElseThrow(UtilityChargeService::missing);
    }

    @Transactional
    public Charge create(CreateCharge request) {
        long householdId = parseId(request.householdId());
        YearMonth month = parseMonth(request.billingMonth());
        FeeType type = parseFeeType(request.feeTypeCode());
        var charge = new UtilityCharge();
        applyNotice(charge, new Notice(request.providerName(), request.providerNoticeRef(),
                request.reportedAmount(), request.receivedAt()));
        var household = households.findForUtilityEntry(householdId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy hộ gia đình."));
        LocalDate first = month.atDay(1);
        if (household.getStartDate().isAfter(month.atEndOfMonth())
                || (household.getEndDate() != null && !household.getEndDate().isAfter(first))) {
            throw new ResponseStatusException(CONFLICT, "Hộ gia đình không có hiệu lực trong tháng đã chọn.");
        }
        charge.setHouseholdId(householdId);
        charge.setBillingMonth(first);
        charge.setFeeTypeCode(type.name());
        // The V3 unique key arbitrates concurrent inserts for the same household, type and month.
        return detail(charges.saveAndFlush(charge).getId());
    }

    @Transactional
    public Charge update(long id, Notice notice) {
        UtilityCharge charge = lockDraft(id);
        applyNotice(charge, notice);
        charges.flush();
        return detail(id);
    }

    @Transactional
    public void delete(long id) {
        charges.delete(lockDraft(id));
        charges.flush();
    }

    private UtilityCharge lockDraft(long id) {
        checkId(id);
        UtilityCharge charge = charges.findLockedById(id).orElseThrow(UtilityChargeService::missing);
        if (charge.getBillId() != null) {
            throw new ResponseStatusException(CONFLICT, "Khoản chi đã phát hành và được khóa chỉnh sửa.");
        }
        return charge;
    }

    private static void applyNotice(UtilityCharge charge, Notice notice) {
        String provider = requiredText(notice.providerName(), "Tên nhà cung cấp");
        String reference = requiredText(notice.providerNoticeRef(), "Mã thông báo");
        BigDecimal amount = notice.reportedAmount();
        if (amount == null || amount.signum() < 0 || amount.compareTo(MAX_AMOUNT) > 0
                || amount.stripTrailingZeros().scale() > 0) {
            throw bad("Số tiền phải là số nguyên VND từ 0 đến 999999999999999.");
        }
        LocalDateTime received = parseReceivedAt(notice.receivedAt());
        charge.setProviderName(provider);
        charge.setProviderNoticeRef(reference);
        charge.setReportedAmount(amount.setScale(0));
        charge.setReceivedAt(received);
    }

    private static Charge describe(Row row) {
        UtilityCharge charge = row.getCharge();
        return new Charge(charge.getId(), charge.getHouseholdId(), row.getHouseholdCode(),
                row.getApartmentNumber(), YearMonth.from(charge.getBillingMonth()), charge.getFeeTypeCode(),
                charge.getProviderName(), charge.getProviderNoticeRef(), charge.getReportedAmount(),
                charge.getReceivedAt(), charge.getBillId(), charge.getBillId() != null);
    }

    private static Criteria criteria(Filters filters) {
        if (filters.householdId() != null) checkId(filters.householdId());
        String query = filters.q() == null || filters.q().isBlank() ? null : filters.q().strip();
        if (query != null && query.length() > 120) throw bad("Từ khóa tối đa 120 ký tự.");
        return new Criteria(filters.month() == null ? null : parseMonth(filters.month()).atDay(1),
                filters.householdId(), filters.feeTypeCode() == null ? null : parseFeeType(filters.feeTypeCode()).name(),
                filters.issued(), query);
    }

    private static YearMonth parseMonth(String value) {
        if (value == null || !BILLING_MONTH.matcher(value).matches()) {
            throw bad("Tháng phải theo định dạng YYYY-MM, từ 1000-01 đến 9999-12.");
        }
        return YearMonth.parse(value);
    }

    private static FeeType parseFeeType(String value) {
        if (value != null) {
            for (FeeType type : FeeType.values()) {
                if (type.name().equals(value)) return type;
            }
        }
        throw bad("Loại phí phải là ELECTRICITY, WATER hoặc INTERNET.");
    }

    private static LocalDateTime parseReceivedAt(String value) {
        if (value != null && !value.isBlank()) {
            try {
                LocalDateTime date = LocalDateTime.parse(value);
                if (date.getYear() >= 1000 && date.getYear() <= 9999 && date.getNano() % 1000 == 0) return date;
            } catch (DateTimeParseException ignored) {
                // A V3 DATETIME(6) represents local civil time, without an offset.
            }
        }
        throw bad("Ngày giờ tiếp nhận phải là giờ Việt Nam, tối đa 6 chữ số phần giây.");
    }

    private static String requiredText(String value, String label) {
        String normalized = value == null ? "" : value.strip();
        if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length()) > 120) {
            throw bad(label + " phải có từ 1 đến 120 ký tự.");
        }
        return normalized;
    }

    private static long parseId(String value) {
        if (value != null && value.matches("[0-9]{1,19}")) {
            try {
                long id = Long.parseLong(value);
                checkId(id);
                return id;
            } catch (NumberFormatException ignored) {
                // Reject values outside the positive BIGINT range.
            }
        }
        throw bad("ID phải là số nguyên dương trong phạm vi BIGINT.");
    }

    private static void checkId(long id) {
        if (id <= 0) throw bad("ID phải là số nguyên dương trong phạm vi BIGINT.");
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(BAD_REQUEST, message);
    }

    private static ResponseStatusException missing() {
        return new ResponseStatusException(NOT_FOUND, "Không tìm thấy khoản chi tiện ích.");
    }

    private record Criteria(LocalDate month, Long householdId, String feeType, Boolean issued, String query) {}

    private static final class Totals {
        private final HouseholdTypeTotal household;
        private long count;
        private BigDecimal amount = BigDecimal.ZERO;

        private Totals(HouseholdTypeTotal household) {
            this.household = household;
        }

        private void add(HouseholdTypeTotal group) {
            count += group.getChargeCount();
            amount = amount.add(group.getAmount());
        }
    }
}

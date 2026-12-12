package com.example.demo.service;

import com.example.demo.dto.FeeTypeDtos.CreateRequest;
import com.example.demo.dto.FeeTypeDtos.Detail;
import com.example.demo.dto.FeeTypeDtos.UpdateRequest;
import com.example.demo.entity.FeeType;
import com.example.demo.enums.ApartmentChargeType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeObligation;
import com.example.demo.repository.FeeTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class FeeTypeService {
    private final FeeTypeRepository feeTypes;

    public FeeTypeService(FeeTypeRepository feeTypes) {
        this.feeTypes = feeTypes;
    }

    @Transactional(readOnly = true)
    public List<Detail> list(Boolean active, FeeObligation obligation, CalculationBasis calculationBasis) {
        return feeTypes.search(active, obligation, calculationBasis).stream()
                .map(FeeTypeService::toDetail)
                .toList();
    }

    @Transactional(readOnly = true)
    public Detail get(String code) {
        String normalizedCode = normalizeCode(code);
        return feeTypes.findById(normalizedCode)
                .map(FeeTypeService::toDetail)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy loại phí."));
    }

    @Transactional
    public Detail create(CreateRequest request, Long actorUserId) {
        String code = normalizeCode(request.code());
        checkApartmentChargeCode(code);
        validateDefinition(request.obligation(), request.calculationBasis());
        if (feeTypes.existsById(code)) {
            throw new ResponseStatusException(CONFLICT, "Mã loại phí đã tồn tại.");
        }
        if (request.calculationBasis() == CalculationBasis.VEHICLE_COUNT) {
            throw new ResponseStatusException(BAD_REQUEST, "Hãy dùng loại phí gửi xe máy hoặc ô tô đã có để tính theo số xe.");
        }

        FeeType feeType = new FeeType();
        feeType.setCode(code);
        feeType.setName(normalizeRequiredText(request.name(), "Tên loại phí"));
        feeType.setObligation(request.obligation());
        feeType.setCalculationBasis(request.calculationBasis());
        feeType.setDescription(normalizeOptionalText(request.description()));
        feeType.setActive(request.active() == null || request.active());
        feeType.setCreatedByUserId(actorUserId);

        return toDetail(feeTypes.saveAndFlush(feeType));
    }

    @Transactional
    public Detail update(String code, UpdateRequest request) {
        String normalizedCode = normalizeCode(code);
        FeeType feeType = feeTypes.findById(normalizedCode)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Không tìm thấy loại phí."));

        feeType.setName(normalizeRequiredText(request.name(), "Tên loại phí"));
        feeType.setDescription(normalizeOptionalText(request.description()));
        if (request.active() != null) {
            feeType.setActive(request.active());
        }

        return toDetail(feeTypes.saveAndFlush(feeType));
    }

    private static void validateDefinition(FeeObligation obligation, CalculationBasis basis) {
        boolean valid = (obligation == FeeObligation.MANDATORY
                && (basis == CalculationBasis.AREA
                || basis == CalculationBasis.VEHICLE_COUNT
                || basis == CalculationBasis.PROVIDER_AMOUNT))
                || (obligation == FeeObligation.VOLUNTARY && basis == CalculationBasis.OPEN_CONTRIBUTION);

        if (!valid) {
            throw new ResponseStatusException(
                    BAD_REQUEST,
                    "Phương thức tính không phù hợp với hình thức khoản thu."
            );
        }
    }

    private static void checkApartmentChargeCode(String code) {
        if (ApartmentChargeType.owns(code)) {
            throw new ResponseStatusException(CONFLICT, "Danh mục này do chức năng khoản thu riêng quản lý.");
        }
    }

    private static String normalizeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "Mã loại phí không được để trống.");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("^[A-Z0-9_]{2,32}$")) {
            throw new ResponseStatusException(
                    BAD_REQUEST,
                    "Mã loại phí chỉ gồm chữ in hoa, số và dấu gạch dưới (2-32 ký tự)."
            );
        }
        return normalized;
    }

    private static String normalizeRequiredText(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, label + " không được để trống.");
        }
        String normalized = raw.trim();
        if (!isMeaningfulSafeText(normalized)) {
            throw new ResponseStatusException(BAD_REQUEST, "Text must contain letters or numbers and cannot contain angle brackets.");
        }
        return normalized;
    }

    private static String normalizeOptionalText(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String normalized = raw.trim();
        if (!isMeaningfulSafeText(normalized)) {
            throw new ResponseStatusException(BAD_REQUEST, "Description must contain letters or numbers and cannot contain angle brackets.");
        }
        return normalized;
    }

    private static boolean isMeaningfulSafeText(String value) {
        return value.codePoints().anyMatch(Character::isLetterOrDigit)
                && value.codePoints().noneMatch(cp -> Character.isISOControl(cp) || cp == '<' || cp == '>');
    }

    private static Detail toDetail(FeeType feeType) {
        return new Detail(
                feeType.getCode(),
                feeType.getName(),
                feeType.getObligation(),
                feeType.getCalculationBasis(),
                feeType.getDescription(),
                feeType.isActive(),
                feeType.getCreatedByUserId(),
                feeType.getCreatedAt()
        );
    }
}

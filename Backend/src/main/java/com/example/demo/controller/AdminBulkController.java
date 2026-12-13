package com.example.demo.controller;

import com.example.demo.dto.ApartmentChargeRequest;
import com.example.demo.dto.InvoiceDtos.CreateRequest;
import com.example.demo.dto.InvoiceDtos.BillItem;
import com.example.demo.dto.ParkingDtos.LotRequest;
import com.example.demo.dto.Res02Dtos.ApartmentRequest;
import com.example.demo.dto.Res02Dtos.ResidentRequest;
import com.example.demo.dto.Res02Dtos.RoomRequest;
import com.example.demo.dto.VehicleDtos.Registration;
import com.example.demo.entity.Apartment;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/bulk")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminBulkController {
    private static final int MAX = 100;
    private final AdminApartmentRoomService apartments;
    private final AdminResidentService residents;
    private final VehicleService vehicles;
    private final ParkingService parking;
    private final ApartmentChargeService charges;
    private final InvoiceService invoices;
    private final HouseholdRepository households;
    private final ApartmentRepository apartmentRepository;
    private final ObjectMapper mapper;
    private final Validator validator;

    public AdminBulkController(AdminApartmentRoomService apartments, AdminResidentService residents,
            VehicleService vehicles, ParkingService parking, ApartmentChargeService charges, InvoiceService invoices,
            HouseholdRepository households, ApartmentRepository apartmentRepository, ObjectMapper mapper, Validator validator) {
        this.apartments = apartments;
        this.residents = residents;
        this.vehicles = vehicles;
        this.parking = parking;
        this.charges = charges;
        this.invoices = invoices;
        this.households = households;
        this.apartmentRepository = apartmentRepository;
        this.mapper = mapper;
        this.validator = validator;
    }

    @PostMapping("/apartments")
    public Count apartments(@Valid @RequestBody Rows body, @RequestParam(defaultValue = "false") boolean preview) {
        return new Count(apartments.createMany(readRows(body, ApartmentRequest.class), preview));
    }

    @PostMapping("/apartments/{id}/rooms")
    public Count rooms(@PathVariable long id, @Valid @RequestBody Rows body,
                       @RequestParam(defaultValue = "false") boolean preview) {
        return new Count(apartments.addRooms(id, readRows(body, RoomRequest.class), preview));
    }

    @PostMapping("/residents")
    public Count residents(@Valid @RequestBody Rows body, @RequestParam(defaultValue = "false") boolean preview) {
        return new Count(residents.createMany(readRows(body, ResidentRequest.class), preview));
    }

    @PostMapping("/vehicles")
    public Count vehicles(@Valid @RequestBody Rows body, @RequestParam(defaultValue = "false") boolean preview) {
        return new Count(vehicles.createMany(readRows(body, Registration.class), preview));
    }

    @PostMapping("/parking-lots")
    public Count lots(@Valid @RequestBody Rows body, @RequestParam(defaultValue = "false") boolean preview) {
        return new Count(parking.createLots(readRows(body, LotRequest.class), preview));
    }

    @PostMapping("/apartment-charges")
    public FinancePreview<ApartmentChargeService.BulkChargePreview> charges(@Valid @RequestBody ChargeBatch body,
            @RequestParam(defaultValue = "false") boolean preview, @AuthenticationPrincipal AccountPrincipal actor) {
        var seen = new HashSet<Long>();
        var requests = BulkRows.prepare(body.householdIds(), id -> {
            if (!seen.add(id)) throw BulkRows.invalid("householdId", "Hộ gia đình bị trùng trong lô.");
            String number = households.findById(id).flatMap(h -> apartmentRepository.findById(h.getApartmentId()))
                    .map(Apartment::getApartmentNumber)
                    .orElseThrow(() -> BulkRows.invalid("householdId", "Không tìm thấy hộ gia đình hoặc căn hộ."));
            return new ApartmentChargeRequest(number, id, body.description(), null, body.feeTypeCode(),
                    body.amount(), body.dueDate(), rowKey(body.batchKey(), "charge", id));
        });
        var result = charges.issueMany(requests, actor.userId(), preview);
        return new FinancePreview<>(result.size(), result.size(),
                result.stream().map(ApartmentChargeService.BulkChargePreview::amount).reduce(BigDecimal.ZERO, BigDecimal::add), result);
    }

    @PostMapping("/invoices")
    public FinancePreview<InvoiceService.BulkInvoicePreview> invoices(@Valid @RequestBody InvoiceBatch body,
            @RequestParam(defaultValue = "false") boolean preview) {
        var seen = new HashSet<Long>();
        var selected = new HashSet<Long>();
        var requests = BulkRows.prepare(body.groups(), group -> {
            if (!seen.add(group.householdId())) throw BulkRows.invalid("householdId", "Chỉ lập một hóa đơn cho mỗi hộ trong lô.");
            for (long id : group.billIds()) {
                if (!selected.add(id)) throw BulkRows.invalid("billIds", "Khoản thu bị chọn trùng trong lô.");
            }
            return new CreateRequest(group.householdId(), group.apartmentId(), group.billIds(),
                    rowKey(body.batchKey(), body.issue() ? "issue" : "draft", group.householdId()).toString(), null, null);
        });
        if (selected.size() > MAX)
            throw BulkRows.invalid("billIds", "Mỗi lô tối đa 100 khoản thu.");
        var result = invoices.createMany(requests, preview, body.issue());
        return new FinancePreview<>(result.size(), selected.size(),
                result.stream().map(InvoiceService.BulkInvoicePreview::total).reduce(BigDecimal.ZERO, BigDecimal::add), result);
    }

    @GetMapping("/invoices/available")
    public List<EligibleBills> available(
            @RequestParam List<Long> householdIds,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth billingMonth) {
        if (householdIds.isEmpty() || householdIds.size() > MAX)
            throw BulkRows.invalid("householdIds", "Chọn từ 1 đến 100 hộ.");
        return householdIds.stream().distinct()
                .map(id -> new EligibleBills(id.toString(), invoices.availableBills(id, billingMonth))).toList();
    }

    @ExceptionHandler(BulkRows.Invalid.class)
    ProblemDetail rowErrors(BulkRows.Invalid failure) {
        var detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, failure.getMessage());
        detail.setProperty("errors", failure.errors());
        return detail;
    }

    private <T> List<T> readRows(Rows body, Class<T> type) {
        List<T> requests = new ArrayList<>();
        List<BulkRows.Error> errors = new ArrayList<>();
        for (int i = 0; i < body.rows().size(); i++) {
            int row = i + 1;
            var node = body.rows().get(i);
            if (node == null || !node.isObject()) {
                errors.add(new BulkRows.Error(row, "", "Dòng dữ liệu không hợp lệ."));
                continue;
            }
            try {
                T request = mapper.treeToValue(node, type);
                validator.validate(request).forEach(error ->
                        errors.add(new BulkRows.Error(row, error.getPropertyPath().toString(), error.getMessage())));
                requests.add(request);
            } catch (JsonProcessingException failure) {
                String field = failure instanceof JsonMappingException mapping && !mapping.getPath().isEmpty()
                        ? mapping.getPath().get(0).getFieldName() : "";
                errors.add(new BulkRows.Error(row, field, "Giá trị sai kiểu hoặc định dạng."));
            }
        }
        if (!errors.isEmpty()) throw new BulkRows.Invalid(errors);
        return requests;
    }

    private static UUID rowKey(UUID batchKey, String operation, Long id) {
        return UUID.nameUUIDFromBytes(("bluemoon:bulk:" + operation + ":" + batchKey + ":" + id)
                .getBytes(StandardCharsets.UTF_8));
    }

    public record Rows(@NotEmpty @Size(max = MAX) List<JsonNode> rows) {}
    public record Count(int count) {}
    public record FinancePreview<T>(int count, int billCount,
            @JsonSerialize(using = ToStringSerializer.class) BigDecimal total, List<T> items) {}
    public record EligibleBills(String householdId, List<BillItem> bills) {}
    public record ChargeBatch(@NotNull UUID batchKey, @NotEmpty @Size(max = MAX) List<@NotNull @Positive Long> householdIds,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{2,32}") String feeTypeCode,
            @NotBlank @Size(max = 255) String description, @NotBlank @Pattern(regexp = "[1-9][0-9]{0,14}") String amount,
            @NotNull LocalDate dueDate) {}
    public record InvoiceBatch(@NotNull UUID batchKey, boolean issue, @NotEmpty @Size(max = MAX) List<@NotNull @Valid InvoiceGroup> groups) {}
    public record InvoiceGroup(@NotNull @Positive Long householdId, @NotNull @Positive Long apartmentId,
            @NotEmpty @Size(max = MAX) List<@NotNull @Positive Long> billIds) {}
}

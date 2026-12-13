package com.example.demo.controller;

import com.example.demo.dto.HouseholdDtos.AddMemberRequest;
import com.example.demo.dto.HouseholdDtos.ApartmentOption;
import com.example.demo.dto.HouseholdDtos.CreateHouseholdRequest;
import com.example.demo.dto.HouseholdDtos.EndDateRequest;
import com.example.demo.dto.HouseholdDtos.HouseholdDetail;
import com.example.demo.dto.HouseholdDtos.HouseholdSummary;
import com.example.demo.dto.HouseholdDtos.LifecycleStatus;
import com.example.demo.dto.HouseholdDtos.PageResult;
import com.example.demo.dto.HouseholdDtos.PeriodPreview;
import com.example.demo.dto.HouseholdDtos.ResidentOption;
import com.example.demo.dto.HouseholdDtos.TransferHeadRequest;
import com.example.demo.dto.HouseholdDtos.UpdateHouseholdRequest;
import com.example.demo.dto.HouseholdDtos.UpdateMemberRequest;
import com.example.demo.service.HouseholdService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.sql.SQLException;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;

@RestController
@RequestMapping("/api/admin/households")
public class AdminHouseholdController {
    private final HouseholdService households;

    public AdminHouseholdController(HouseholdService households) {
        this.households = households;
    }

    @GetMapping
    public PageResult<HouseholdSummary> list(@RequestParam(required = false) String query,
                                             @RequestParam(required = false) Long apartmentId,
                                             @RequestParam(required = false) LifecycleStatus status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return households.list(query, apartmentId, status, page, size);
    }

    @GetMapping("/apartments")
    public List<ApartmentOption> apartmentOptions() {
        return households.apartmentOptions();
    }

    @GetMapping("/residents")
    public List<ResidentOption> residentOptions() {
        return households.residentOptions();
    }

    @GetMapping("/{id}")
    public HouseholdDetail get(@PathVariable long id) {
        return households.get(id);
    }

    @PostMapping
    public ResponseEntity<HouseholdDetail> create(@Valid @RequestBody CreateHouseholdRequest request) {
        HouseholdDetail created = households.createHousehold(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public HouseholdDetail update(@PathVariable long id, @Valid @RequestBody UpdateHouseholdRequest request) {
        return households.updateHousehold(id, request);
    }

    @PostMapping("/{id}/period-preview")
    public PeriodPreview previewPeriod(@PathVariable long id, @Valid @RequestBody UpdateHouseholdRequest request) {
        return households.previewPeriod(id, request);
    }

    @PutMapping("/{id}/end")
    public HouseholdDetail endHousehold(@PathVariable long id, @Valid @RequestBody EndDateRequest request) {
        return households.endHousehold(id, request.endDate());
    }

    @PostMapping("/{id}/memberships")
    public ResponseEntity<HouseholdDetail> addMember(@PathVariable long id,
                                                     @Valid @RequestBody AddMemberRequest request) {
        return ResponseEntity.status(201).body(households.addMember(id, request));
    }

    @PutMapping("/{id}/memberships/{membershipId}")
    public HouseholdDetail updateMember(@PathVariable long id,
                                        @PathVariable long membershipId,
                                        @Valid @RequestBody UpdateMemberRequest request) {
        return households.updateMember(id, membershipId, request);
    }

    @PutMapping("/{id}/memberships/{membershipId}/end")
    public HouseholdDetail endMember(@PathVariable long id,
                                     @PathVariable long membershipId,
                                     @Valid @RequestBody EndDateRequest request) {
        return households.endMember(id, membershipId, request.endDate());
    }

    @PutMapping("/{id}/transfer-head")
    public HouseholdDetail transferHead(@PathVariable long id, @Valid @RequestBody TransferHeadRequest request) {
        return households.transferHead(id, request);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        return error.getBody();
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class})
    ProblemDetail handleInvalidInput() {
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, "Vui lòng kiểm tra các trường bắt buộc và định dạng dữ liệu.");
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ProblemDetail handleConcurrentWrite() {
        return ProblemDetail.forStatusAndDetail(CONFLICT, "Hộ gia đình đang được cập nhật đồng thời. Vui lòng thử lại.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleConstraint(DataIntegrityViolationException error) {
        if (error.getMostSpecificCause() instanceof SQLException sql) {
            if (sql.getErrorCode() == 1062) {
                return ProblemDetail.forStatusAndDetail(CONFLICT, "Dữ liệu hộ hoặc thành viên bị trùng hoặc chồng lấn.");
            }
            if (sql.getErrorCode() == 1451 || sql.getErrorCode() == 1452) {
                return ProblemDetail.forStatusAndDetail(CONFLICT, "Không thể thay đổi vì dữ liệu đang được tham chiếu.");
            }
        }
        return ProblemDetail.forStatusAndDetail(INTERNAL_SERVER_ERROR, "Không thể lưu dữ liệu hộ gia đình.");
    }
}

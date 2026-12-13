package com.example.demo.controller;

import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;
import com.example.demo.dto.UtilityDtos.Charge;
import com.example.demo.dto.UtilityDtos.BatchIssueRequest;
import com.example.demo.dto.UtilityDtos.IssueItemResult;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import com.example.demo.dto.UtilityDtos.CreateCharge;
import com.example.demo.dto.UtilityDtos.Filters;
import com.example.demo.dto.UtilityDtos.HouseholdOption;
import com.example.demo.dto.UtilityDtos.IssueRequest;
import com.example.demo.dto.UtilityDtos.Listing;
import com.example.demo.dto.UtilityDtos.Notice;
import com.example.demo.dto.UtilityDtos.Summary;
import com.example.demo.service.UtilityChargeService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.sql.SQLException;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.NO_CONTENT;

@RestController
@RequestMapping("/api/admin/utilities")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminUtilityChargeController {
    private final UtilityChargeService utilities;

    public AdminUtilityChargeController(UtilityChargeService utilities) {
        this.utilities = utilities;
    }

    @GetMapping
    public Listing list(@ModelAttribute Filters filters,
                        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return utilities.list(filters, page, size);
    }

    @GetMapping("/summary")
    public Summary summary(@ModelAttribute Filters filters) {
        return utilities.summary(filters);
    }

    @GetMapping("/households")
    public List<HouseholdOption> households(@RequestParam(required = false) String month) {
        return utilities.householdOptions(month);
    }

    @GetMapping("/{id}")
    public Charge detail(@PathVariable long id) {
        return utilities.detail(id);
    }

    @PostMapping
    public ResponseEntity<Charge> create(@RequestBody CreateCharge request) {
        Charge created = utilities.create(request);
        var location = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public Charge update(@PathVariable long id, @RequestBody Notice request) {
        return utilities.update(id, request);
    }

    @PostMapping("/issue-batch")
    public List<IssueItemResult> issueBatch(@Valid @RequestBody BatchIssueRequest request) {
        return utilities.issueMany(request.items());
    }

    @PostMapping("/{id}/issue")
    public IssueBillResult issue(@PathVariable long id, @RequestBody IssueRequest request) {
        return utilities.issue(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(NO_CONTENT)
    public void delete(@PathVariable long id) {
        utilities.delete(id);
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        return error.getBody();
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, BindException.class, MethodArgumentTypeMismatchException.class})
    ProblemDetail handleInvalidInput() {
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, "Vui lòng kiểm tra định dạng và các trường dữ liệu.");
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ProblemDetail handleConcurrentWrite() {
        return ProblemDetail.forStatusAndDetail(CONFLICT, "Khoản chi đang được cập nhật đồng thời. Vui lòng thử lại.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleConstraint(DataIntegrityViolationException error) {
        if (error.getMostSpecificCause() instanceof SQLException sql) {
            if (sql.getErrorCode() == 1062 && sql.getMessage().contains("uq_utility_charges_month")) {
                return ProblemDetail.forStatusAndDetail(CONFLICT, "Hộ đã có khoản chi cùng loại trong tháng này.");
            }
            if (sql.getErrorCode() == 1451 || sql.getErrorCode() == 1452) {
                return ProblemDetail.forStatusAndDetail(CONFLICT, "Dữ liệu liên quan đã thay đổi hoặc đang được tham chiếu.");
            }
        }
        return ProblemDetail.forStatusAndDetail(INTERNAL_SERVER_ERROR, "Không thể lưu thay đổi khoản chi tiện ích.");
    }
}

package com.example.demo.controller;

import com.example.demo.dto.Res03Dtos.PageResult;
import com.example.demo.dto.Res03Dtos.RecordResidenceEventRequest;
import com.example.demo.dto.Res03Dtos.ResidenceEventDetail;
import com.example.demo.enums.ResidenceEventType;
import com.example.demo.service.AdminResidenceEventService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@RestController
@RequestMapping("/api/admin/residence-events")
public class AdminResidenceEventController {
    private final AdminResidenceEventService service;

    public AdminResidenceEventController(AdminResidenceEventService service) {
        this.service = service;
    }

    @GetMapping
    public PageResult<ResidenceEventDetail> list(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) Long householdId,
            @RequestParam(required = false) Long residentId,
            @RequestParam(required = false) ResidenceEventType eventType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(query, householdId, residentId, eventType, fromDate, toDate, page, size);
    }

    @GetMapping("/{id}")
    public ResidenceEventDetail get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<ResidenceEventDetail> record(@Valid @RequestBody RecordResidenceEventRequest request,
                                                       Authentication authentication) {
        String actor = authentication == null ? null : authentication.getName();
        return ResponseEntity.status(201).body(service.record(request, actor));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(error.getStatusCode(), error.getReason());
        detail.setTitle("Yêu cầu không hợp lệ");
        return detail;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail handleValidation(MethodArgumentNotValidException error) {
        String message = error.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(fe -> fe.getDefaultMessage())
                .orElse("Dữ liệu đầu vào không hợp lệ.");
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(BAD_REQUEST, message);
        detail.setTitle("Lỗi kiểm tra dữ liệu");
        return detail;
    }
}

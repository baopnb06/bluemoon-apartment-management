package com.example.demo.controller;

import com.example.demo.dto.Res02Dtos.PageResult;
import com.example.demo.dto.Res02Dtos.ResidentDetail;
import com.example.demo.dto.Res02Dtos.ResidentRequest;
import com.example.demo.dto.Res02Dtos.ResidentSummary;
import com.example.demo.enums.ResidentStatus;
import com.example.demo.service.AdminResidentService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

@RestController
@RequestMapping("/api/admin/residents")
public class AdminResidentController {
    private final AdminResidentService service;

    public AdminResidentController(AdminResidentService service) {
        this.service = service;
    }

    @GetMapping
    public PageResult<ResidentSummary> list(@RequestParam(required = false) String query,
                                            @RequestParam(required = false) Long apartmentId,
                                            @RequestParam(required = false) Long householdId,
                                            @RequestParam(required = false) ResidentStatus status,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return service.list(query, apartmentId, householdId, status, page, size);
    }

    @GetMapping("/{id}")
    public ResidentDetail get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<ResidentDetail> create(@Valid @RequestBody ResidentRequest request) {
        return ResponseEntity.status(201).body(service.create(request));
    }

    @PutMapping("/{id}")
    public ResidentDetail update(@PathVariable long id, @Valid @RequestBody ResidentRequest request) {
        return service.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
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

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail handleIntegrity(DataIntegrityViolationException error) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(CONFLICT, "Dữ liệu bị trùng lặp hoặc đang được tham chiếu.");
        detail.setTitle("Xung đột dữ liệu");
        return detail;
    }
}

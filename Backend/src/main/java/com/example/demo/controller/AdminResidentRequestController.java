package com.example.demo.controller;

import com.example.demo.dto.Res04Dtos.PageResult;
import com.example.demo.dto.Res04Dtos.ResidentRequestDetail;
import com.example.demo.dto.Res04Dtos.ReviewResidentRequestDto;
import com.example.demo.enums.ResidentRequestStatus;
import com.example.demo.enums.ResidentRequestType;
import com.example.demo.service.ResidentRequestService;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@RestController
@RequestMapping("/api/admin/resident-requests")
public class AdminResidentRequestController {
    private final ResidentRequestService service;

    public AdminResidentRequestController(ResidentRequestService service) {
        this.service = service;
    }

    @GetMapping
    public PageResult<ResidentRequestDetail> list(
            @RequestParam(required = false) ResidentRequestStatus status,
            @RequestParam(required = false) ResidentRequestType requestType,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.adminList(status, requestType, query, page, size);
    }

    @PutMapping("/{id}/review")
    public ResidentRequestDetail review(@PathVariable long id,
                                        @Valid @RequestBody ReviewResidentRequestDto dto,
                                        Authentication authentication) {
        String admin = authentication == null ? null : authentication.getName();
        return service.review(id, dto, admin);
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

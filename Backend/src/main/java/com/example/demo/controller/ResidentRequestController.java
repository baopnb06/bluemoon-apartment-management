package com.example.demo.controller;

import com.example.demo.dto.Res04Dtos.CreateResidentRequestDto;
import com.example.demo.dto.Res04Dtos.PageResult;
import com.example.demo.dto.Res04Dtos.ResidentRequestDetail;
import com.example.demo.enums.ResidentRequestStatus;
import com.example.demo.service.ResidentRequestService;
import jakarta.validation.Valid;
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

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@RestController
@RequestMapping("/api/resident/requests")
public class ResidentRequestController {
    private final ResidentRequestService service;

    public ResidentRequestController(ResidentRequestService service) {
        this.service = service;
    }

    @GetMapping
    public PageResult<ResidentRequestDetail> myRequests(
            Authentication authentication,
            @RequestParam(required = false) ResidentRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.myRequests(authentication.getName(), status, page, size);
    }

    @GetMapping("/{id}")
    public ResidentRequestDetail getMyRequest(Authentication authentication, @PathVariable long id) {
        return service.getMyRequest(authentication.getName(), id);
    }

    @PostMapping
    public ResponseEntity<ResidentRequestDetail> create(Authentication authentication,
                                                        @Valid @RequestBody CreateResidentRequestDto dto) {
        return ResponseEntity.status(201).body(service.create(authentication.getName(), dto));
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

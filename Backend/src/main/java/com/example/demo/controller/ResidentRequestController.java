package com.example.demo.controller;

import com.example.demo.dto.Res04Dtos.CreateResidentRequestDto;
import com.example.demo.dto.Res04Dtos.PageResult;
import com.example.demo.dto.Res04Dtos.ResidentRequestDetail;
import com.example.demo.enums.ResidentRequestStatus;
import com.example.demo.service.ResidentRequestService;
import com.fasterxml.jackson.databind.JsonMappingException;
import jakarta.validation.Valid;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.UUID;

import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.OK;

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
                                                        @Valid @RequestBody CreateResidentRequestDto dto,
                                                        @RequestHeader(name = "Idempotency-Key", required = false) UUID idempotencyKey) {
        var result = service.create(authentication.getName(), dto, idempotencyKey);
        return ResponseEntity.status(result.created() ? CREATED : OK).body(result.request());
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleBusinessError(ResponseStatusException error) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(error.getStatusCode(), error.getReason());
        detail.setTitle("Yêu cầu không hợp lệ");
        return detail;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail handleInvalidBody(HttpMessageNotReadableException error) {
        if (error.getCause() instanceof JsonMappingException mapping
                && mapping.getPath().stream().anyMatch(field -> "requestType".equals(field.getFieldName()))) {
            return ProblemDetail.forStatusAndDetail(BAD_REQUEST,
                    "Loại yêu cầu không hợp lệ. Hãy chọn Cập nhật thông tin, Khiếu nại hoặc Góp ý.");
        }
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, "Nội dung gửi lên không đúng định dạng JSON.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ProblemDetail handleInvalidParameter(MethodArgumentTypeMismatchException error) {
        return ProblemDetail.forStatusAndDetail(BAD_REQUEST, "Idempotency-Key".equalsIgnoreCase(error.getName())
                ? "Khóa gửi yêu cầu phải có định dạng UUID." : "Tham số yêu cầu không hợp lệ.");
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

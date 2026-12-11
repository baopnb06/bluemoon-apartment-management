package com.example.demo.controller;

import com.example.demo.service.ResidentRegistrationService;
import com.example.demo.validation.ValidPassword;
import com.example.demo.validation.BusinessInput;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin
public class RegisterController {
    static final String PENDING_REGISTRATION = "pendingRegistration";
    static final String CONTACT_MANAGEMENT = "Nếu cần bổ sung hoặc sửa email, vui lòng liên hệ ban quản lý.";
    private final ResidentRegistrationService registration;

    public RegisterController(ResidentRegistrationService registration) {
        this.registration = registration;
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@Valid @RequestBody RegistrationRequest request,
                                          BindingResult result,
                                          HttpSession session) {
        if (result.hasErrors()) {
            Map<String, String> errors = new HashMap<>();
            for (FieldError error : result.getFieldErrors()) {
                errors.put(error.getField(), error.getDefaultMessage());
            }
            return ResponseEntity.badRequest().body(Map.of("errors", errors));
        }

        session.setAttribute(PENDING_REGISTRATION, registration.begin(request.name(), request.email(), request.password()));
        return ResponseEntity.accepted().body(Map.of("message",
                "Nếu hồ sơ đủ điều kiện, mã OTP sẽ được gửi tới email đã khai báo. " + CONTACT_MANAGEMENT));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, String>> unavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "Chưa thể đăng ký. Vui lòng thử lại sau."));
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RegistrationRequest(
            @NotBlank @Pattern(regexp = BusinessInput.USERNAME, message = "Tên đăng nhập không đúng định dạng.") String name,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @ValidPassword String password
    ) {
        public RegistrationRequest {
            name = name == null ? null : name.trim();
            email = BusinessInput.email(email);
        }

        @Override
        public String toString() {
            return "RegistrationRequest";
        }
    }
}

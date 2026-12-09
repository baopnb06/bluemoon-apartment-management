package com.example.demo.controller;

import com.example.demo.service.OTPService;
import com.example.demo.service.OtpMailDispatcher;
import com.example.demo.validation.ValidPassword;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin
public class ForgotPasswordController {
    private static final String ACCEPTED = "Request received. If the account is eligible, check its registered inbox.";
    private static final String REJECTED = "Could not reset the password. Check the code or request a new one.";
    private final OTPService otp;
    private final TaskExecutor mailExecutor;
    private final OtpMailDispatcher delivery;

    public ForgotPasswordController(OTPService otp, @Qualifier("recoveryMailExecutor") TaskExecutor mailExecutor,
                                    OtpMailDispatcher delivery) {
        this.otp = otp;
        this.mailExecutor = mailExecutor;
        this.delivery = delivery;
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> sendOTP(@Valid @RequestBody ForgotPasswordRequest request, BindingResult validation) {
        if (validation.hasErrors()) {
            return ResponseEntity.badRequest().body(new ApiResponse("Enter a valid username.", false));
        }
        if (!delivery.submit(mailExecutor, () -> otp.sendResetPasswordOTP(request.username()))) {
            return ResponseEntity.status(503).body(new ApiResponse("Email code delivery is temporarily unavailable. Try again later.", false));
        }
        return ResponseEntity.accepted().body(new DeliveryResponse(ACCEPTED, true));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request, BindingResult validation) {
        if (validation.hasErrors()) {
            return ResponseEntity.badRequest().body(new ApiResponse(
                    validation.hasFieldErrors("newPassword") ? "The new password does not meet the requirements." : REJECTED,
                    false));
        }
        if (!otp.verifyOTPAndChangePassword(request.username(), request.email(), request.otp(), request.newPassword())) {
            return ResponseEntity.badRequest().body(new ApiResponse(REJECTED, false));
        }
        return ResponseEntity.ok(new ApiResponse("Password changed successfully.", true));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiResponse> recoveryUnavailable() {
        return ResponseEntity.status(503).body(new ApiResponse("Password recovery is temporarily unavailable.", false));
    }

    public record ForgotPasswordRequest(@NotBlank @Size(max = 255) String username) {}

    public record ResetPasswordRequest(@NotBlank @Size(max = 255) String username,
            @Size(max = 255) String email,
            @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String otp,
            @ValidPassword @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String newPassword) {
        @Override
        public String toString() {
            return "ResetPasswordRequest";
        }
    }

    public record ApiResponse(String message, boolean success) {}
    public record DeliveryResponse(String message, boolean accepted) {}
}

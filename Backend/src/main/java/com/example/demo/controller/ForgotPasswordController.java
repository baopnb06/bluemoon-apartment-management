package com.example.demo.controller;

import com.example.demo.service.OTPService;
import com.example.demo.validation.ValidPassword;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin
public class ForgotPasswordController {
    private static final Logger log = LoggerFactory.getLogger(ForgotPasswordController.class);
    private static final String ACCEPTED = "If the account is eligible, a code will be sent to its registered email.";
    private static final String REJECTED = "Could not reset the password. Check the code or request a new one.";
    private final OTPService otp;
    private final TaskExecutor mailExecutor;

    public ForgotPasswordController(OTPService otp, @Qualifier("recoveryMailExecutor") TaskExecutor mailExecutor) {
        this.otp = otp;
        this.mailExecutor = mailExecutor;
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse> sendOTP(@Valid @RequestBody ForgotPasswordRequest request, BindingResult validation) {
        if (validation.hasErrors()) {
            return ResponseEntity.badRequest().body(new ApiResponse("Enter a valid username.", false));
        }
        try {
            mailExecutor.execute(() -> {
                try {
                    otp.sendResetPasswordOTP(request.username());
                } catch (MailException | DataAccessException e) {
                    log.warn("Password recovery email is temporarily unavailable.");
                }
            });
        } catch (TaskRejectedException e) {
            // The response is the same when the delivery queue is full.
        }
        return ResponseEntity.accepted().body(new ApiResponse(ACCEPTED, true));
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
}

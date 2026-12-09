package com.example.demo.controller;

import com.example.demo.service.ResidentRegistrationService;
import com.example.demo.service.OtpMailDispatcher;
import com.example.demo.service.ResidentRegistrationService.PendingRegistration;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

import static com.example.demo.controller.RegisterController.PENDING_REGISTRATION;
import static com.example.demo.controller.RegisterController.CONTACT_MANAGEMENT;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin
public class RegisterAuthController {
    private final ResidentRegistrationService registration;
    private final TaskExecutor mailExecutor;
    private final OtpMailDispatcher delivery;

    public RegisterAuthController(ResidentRegistrationService registration,
                                  @Qualifier("registrationMailExecutor") TaskExecutor mailExecutor,
                                  OtpMailDispatcher delivery) {
        this.registration = registration;
        this.mailExecutor = mailExecutor;
        this.delivery = delivery;
    }

    @GetMapping("/send-otp")
    public ResponseEntity<Map<String, String>> sendOtp(HttpSession session) {
        return send(session);
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<Map<String, String>> resendOTP(HttpSession session) {
        return send(session);
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<Map<String, String>> verifyOTP(@RequestBody VerificationRequest request, HttpSession session) {
        var pending = (PendingRegistration) session.getAttribute(PENDING_REGISTRATION);
        if (pending == null) {
            return expiredSession();
        }
        if (!registration.complete(pending, request.otp())) {
            return registrationRejected();
        }

        if (session.getAttribute(PENDING_REGISTRATION) == pending) {
            session.removeAttribute(PENDING_REGISTRATION);
        }
        return ResponseEntity.ok(Map.of("message", "Xác thực thành công!"));
    }

    private ResponseEntity<Map<String, String>> send(HttpSession session) {
        var pending = (PendingRegistration) session.getAttribute(PENDING_REGISTRATION);
        if (pending == null) {
            return expiredSession();
        }
        if (!delivery.submit(mailExecutor, () -> registration.send(pending))) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("code", "OTP_DELIVERY_UNAVAILABLE",
                    "message", "Dịch vụ gửi mã qua email tạm thời không khả dụng. Vui lòng thử lại sau."));
        }
        return ResponseEntity.accepted().body(Map.of("message",
                "Đã tiếp nhận yêu cầu. Hãy kiểm tra hộp thư đã khai báo nếu hồ sơ đủ điều kiện. "
                        + CONTACT_MANAGEMENT));
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ConcurrencyFailureException.class})
    public ResponseEntity<Map<String, String>> registrationRejected() {
        return ResponseEntity.badRequest().body(Map.of("code", "REGISTRATION_REJECTED",
                "message", "Không thể xác minh đăng ký. Kiểm tra OTP hoặc thử lại. " + CONTACT_MANAGEMENT));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, String>> unavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "Chưa thể xác minh đăng ký. Vui lòng thử lại sau."));
    }

    private ResponseEntity<Map<String, String>> expiredSession() {
        return ResponseEntity.badRequest().body(Map.of("code", "REGISTRATION_SESSION_EXPIRED",
                "message", "Phiên đăng ký đã hết hạn!"));
    }

    public record VerificationRequest(String otp) {
        @Override
        public String toString() {
            return "VerificationRequest";
        }
    }
}

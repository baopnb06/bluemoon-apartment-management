package com.example.demo.controller;

import com.example.demo.config.DemoQrSettings;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.DemoQrPaymentService;
import com.example.demo.service.VietQrService;
import org.springframework.http.CacheControl;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.MethodArgumentNotValidException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import java.util.Map;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ResidentInvoiceQrController {
    private final VietQrService qr;
    private final DemoQrSettings settings;
    private final DemoQrPaymentService demo;

    public ResidentInvoiceQrController(VietQrService qr, DemoQrSettings settings, DemoQrPaymentService demo) {
        this.qr = qr;
        this.settings = settings;
        this.demo = demo;
    }

    @GetMapping("/api/user/billing/invoices/{id}/qr")
    public ResponseEntity<?> invoiceQr(@AuthenticationPrincipal AccountPrincipal principal, @PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(settings.enabled() ? demo.qr(principal, id) : qr.forResident(principal, id));
    }

    @GetMapping("/api/user/billing/demo-contributions")
    public ResponseEntity<Map<String, Boolean>> contributionAvailability() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("enabled", demo.contributionsEnabled()));
    }

    @PostMapping("/api/user/billing/demo-contributions")
    public ResponseEntity<DemoQrPaymentService.Qr> contributionQr(@AuthenticationPrincipal AccountPrincipal principal,
            @Valid @RequestBody DemoQrPaymentService.ContributionRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(demo.contributionQr(principal, request));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalidContribution(MethodArgumentNotValidException error) {
        var field = error.getBindingResult().getFieldError();
        String message = field != null && "amount".equals(field.getField())
                ? "Số tiền phải là VND nguyên dương, tối đa 15 chữ số." : "Thông tin khoản đóng góp không hợp lệ.";
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
    }

    @GetMapping("/api/user/billing/demo-payments/{token}")
    public ResponseEntity<DemoQrPaymentService.Preview> preview(
            @AuthenticationPrincipal AccountPrincipal principal, @PathVariable String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(demo.preview(principal, token));
    }

    @GetMapping("/api/user/billing/demo-payments/{token}/status")
    public ResponseEntity<DemoQrPaymentService.Status> status(
            @AuthenticationPrincipal AccountPrincipal principal, @PathVariable String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(demo.status(principal, token));
    }

    @PostMapping("/api/user/billing/demo-payments/{token}")
    public ResponseEntity<DemoQrPaymentService.Confirmation> confirm(
            @AuthenticationPrincipal AccountPrincipal principal, @PathVariable String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(demo.confirm(principal, token));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail invoiceQrError(ResponseStatusException error) {
        return error.getBody();
    }
}

package com.example.demo.controller;

import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.VietQrService;
import org.springframework.http.CacheControl;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ResidentInvoiceQrController {
    private final VietQrService qr;

    public ResidentInvoiceQrController(VietQrService qr) {
        this.qr = qr;
    }

    @GetMapping("/api/user/billing/invoices/{id}/qr")
    public ResponseEntity<VietQrService.InvoiceQr> invoiceQr(@AuthenticationPrincipal AccountPrincipal principal,
                                                           @PathVariable long id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(qr.forResident(principal, id));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail invoiceQrError(ResponseStatusException error) {
        return error.getBody();
    }
}

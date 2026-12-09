package com.example.demo.controller;

import com.example.demo.dto.RecordPaymentRequest;
import com.example.demo.dto.PaymentHistoryItem;
import com.example.demo.entity.Payment;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.PaymentLedgerService;
import com.example.demo.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/admin/payments")
public class AdminPaymentController {
    private final PaymentLedgerService ledger;
    private final UserRepository users;
    public AdminPaymentController(PaymentLedgerService ledger, UserRepository users) { this.ledger = ledger; this.users = users; }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Payment> record(@Valid @RequestBody RecordPaymentRequest request,
                                          Authentication authentication) {
        return ResponseEntity.ok(ledger.record(request, actor(authentication)));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<PaymentHistoryItem> history(Authentication authentication) {
        return ledger.recentPayments(actor(authentication)).stream().map(p -> new PaymentHistoryItem(
                p.getReceiptNumber(), p.getInvoiceId() == null ? "VOLUNTARY_BILL" : "INVOICE",
                p.getInvoiceId() == null ? p.getBillId() : p.getInvoiceId(), p.getAmount(),
                p.getMethod(), p.getPaymentChannel(), p.getPaidAt())).toList();
    }

    private AccountPrincipal actor(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) return null;
        var user = users.findByName(authentication.getName());
        if (user == null) return null;
        return new AccountPrincipal(user.getId(), user.getResidentId(), user.getName(), user.getRole(), user.isActivation());
    }
}

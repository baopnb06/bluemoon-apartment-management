package com.example.demo.controller;

import com.example.demo.dto.InvoiceDtos.AdminBillView;
import com.example.demo.enums.BillStatus;
import com.example.demo.service.InvoiceService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/admin/bills")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminBillController {
    private final InvoiceService invoiceService;

    public AdminBillController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    public List<AdminBillView> list(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth billingMonth,
                                    @RequestParam(required = false) Long householdId,
                                    @RequestParam(required = false) String apartmentNumber,
                                    @RequestParam(required = false) String feeTypeCode,
                                    @RequestParam(required = false) BillStatus status) {
        return invoiceService.listAdminBills(billingMonth, householdId, apartmentNumber, feeTypeCode, status);
    }

    @PostMapping
    public ResponseEntity<Void> createLegacyBill() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }

    @PutMapping("/edit/{id}")
    public ResponseEntity<Void> editLegacyBill(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteLegacyBill(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }

    @PostMapping("/{id}/confirm-payment")
    public ResponseEntity<Void> confirmPaymentLegacy(@PathVariable Long id) {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }
}

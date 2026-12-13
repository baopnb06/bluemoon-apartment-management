package com.example.demo.controller;

import com.example.demo.dto.InvoiceDtos.AdminBillView;
import com.example.demo.dto.InvoiceDtos.CancelBillRequest;
import com.example.demo.dto.InvoiceDtos.BillCancellation;
import com.example.demo.dto.ApartmentChargeRequest;
import com.example.demo.dto.ApartmentChargeRequest.HouseholdOption;
import com.example.demo.dto.BillIssuanceDtos.IssueBillOutcome;
import com.example.demo.dto.BillIssuanceDtos.IssueBillResult;
import com.example.demo.enums.BillStatus;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.ApartmentChargeService;
import com.example.demo.service.InvoiceService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/admin/bills")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminBillController {
    private final InvoiceService invoiceService;
    private final ApartmentChargeService apartmentCharges;

    public AdminBillController(InvoiceService invoiceService, ApartmentChargeService apartmentCharges) {
        this.invoiceService = invoiceService;
        this.apartmentCharges = apartmentCharges;
    }

    @GetMapping("/apartment-charges/households")
    public List<HouseholdOption> apartmentChargeHouseholds() {
        return apartmentCharges.eligibleHouseholds();
    }

    @GetMapping("/apartment-charges/types")
    public List<ApartmentChargeRequest.ChargeTypeOption> apartmentChargeTypes() {
        return apartmentCharges.eligibleTypes();
    }

    @PostMapping("/apartment-charges")
    public ResponseEntity<IssueBillResult> issueApartmentCharge(@Valid @RequestBody ApartmentChargeRequest request,
                                                               @AuthenticationPrincipal AccountPrincipal principal) {
        IssueBillResult result = apartmentCharges.issue(request, principal.userId());
        return ResponseEntity.status(result.outcome() == IssueBillOutcome.CREATED ? HttpStatus.CREATED : HttpStatus.OK)
                .body(result);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail invalidApartmentCharge(MethodArgumentNotValidException error) {
        var field = error.getBindingResult().getFieldError();
        var detail = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                field == null ? "Dữ liệu khoản thu không hợp lệ." : field.getDefaultMessage());
        var fields = new java.util.LinkedHashMap<String, String>();
        error.getBindingResult().getFieldErrors().forEach(entry ->
                fields.putIfAbsent(entry.getField(), entry.getDefaultMessage()));
        detail.setProperty("fields", fields);
        return detail;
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

    @PostMapping("/{id}/cancel")
    public BillCancellation cancel(@PathVariable long id, @Valid @RequestBody CancelBillRequest request,
                                   @AuthenticationPrincipal AccountPrincipal principal) {
        return invoiceService.cancelBill(id, request.reason(), principal.userId());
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

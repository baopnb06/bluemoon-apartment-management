package com.example.demo.controller;

import com.example.demo.dto.InvoiceDtos.CreateRequest;
import com.example.demo.dto.InvoiceDtos.InvoiceView;
import com.example.demo.dto.InvoiceDtos.BillItem;
import com.example.demo.dto.InvoiceDtos.HouseholdOption;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.service.InvoiceService;
import com.example.demo.repository.HouseholdRepository;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/admin/invoices")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminInvoiceController {
    private final InvoiceService service;
    private final HouseholdRepository households;
    public AdminInvoiceController(InvoiceService service, HouseholdRepository households) {
        this.service = service;
        this.households = households;
    }

    @GetMapping("/households")
    public List<HouseholdOption> households() {
        return households.utilityOptions(null, null).stream()
                .map(h -> new HouseholdOption(h.getId(), h.getApartmentId(), h.getHouseholdCode(), h.getApartmentNumber())).toList();
    }

    @GetMapping
    public List<InvoiceView> list(@RequestParam(required = false) Long householdId,
                                  @RequestParam(required = false) Long apartmentId,
                                  @RequestParam(required = false) InvoiceStatus status,
                                  @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth billingMonth,
                                  @RequestParam(required = false) String q) {
        return service.list(householdId, apartmentId, status, billingMonth, q);
    }

    @GetMapping("/bills")
    public List<BillItem> bills(@RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth billingMonth,
                               @RequestParam(required = false) Long householdId,
                               @RequestParam(required = false) Long apartmentId,
                               @RequestParam(required = false) String feeTypeCode,
                               @RequestParam(required = false) BillStatus status) {
        return service.listBills(billingMonth, householdId, apartmentId, feeTypeCode, status);
    }

    @GetMapping("/available-bills")
    public List<BillItem> availableBills(@RequestParam Long householdId,
                                         @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM") YearMonth billingMonth) {
        return service.availableBills(householdId, billingMonth);
    }

    @PostMapping
    public InvoiceView create(@Valid @RequestBody CreateRequest request) { return service.create(request); }

    @GetMapping("/{id}")
    public InvoiceView get(@PathVariable long id) { return service.get(id); }

    @PostMapping("/{id}/issue")
    public InvoiceView issue(@PathVariable long id) { return service.transition(id, InvoiceStatus.ISSUED); }

    @PostMapping("/{id}/cancel")
    public InvoiceView cancel(@PathVariable long id) { return service.transition(id, InvoiceStatus.CANCELLED); }
}

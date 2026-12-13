package com.example.demo.controller;

import com.example.demo.dto.InvoiceDtos.CreateRequest;
import com.example.demo.dto.InvoiceDtos.InvoiceView;
import com.example.demo.dto.InvoiceDtos.BillItem;
import com.example.demo.dto.InvoiceDtos.HouseholdOption;
import com.example.demo.dto.InvoiceDtos.PayerOption;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.entity.Invoice;
import com.example.demo.repository.InvoiceRepository;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.service.InvoiceService;
import com.example.demo.service.InvoiceTransferReference;
import com.example.demo.service.SystemResident;
import com.example.demo.repository.HouseholdRepository;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin/invoices")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminInvoiceController {
    private final InvoiceService service;
    private final HouseholdRepository households;
    private final InvoiceRepository invoices;
    private final MembershipRepository memberships;
    private final ResidentRepository residents;
    private final SystemResident systemResident;
    public AdminInvoiceController(InvoiceService service, HouseholdRepository households,
                                  InvoiceRepository invoices, MembershipRepository memberships,
                                  ResidentRepository residents, SystemResident systemResident) {
        this.service = service;
        this.households = households;
        this.invoices = invoices;
        this.memberships = memberships;
        this.residents = residents;
        this.systemResident = systemResident;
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

    @GetMapping("/by-transfer-reference")
    public InvoiceView byTransferReference(@RequestParam String description) {
        return service.get(InvoiceTransferReference.findInvoiceId(description));
    }

    @GetMapping("/{id}/payers")
    public List<PayerOption> payers(@PathVariable long id,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate paidOn) {
        Invoice invoice = invoices.findById(id).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND, "Không tìm thấy hóa đơn."));
        LocalDate date = paidOn == null ? LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")) : paidOn;
        long systemId = systemResident.idOrZero();
        List<MembershipRepository.HouseholdResidentOption> householdResidents =
                memberships.findCurrentResidentsByHouseholdId(invoice.getHouseholdId(), date).stream()
                        .filter(resident -> resident.getId() != systemId).toList();
        Long defaultId = invoice.getPayerResidentId();
        if (defaultId != null && defaultId == systemId) defaultId = null;
        if (defaultId == null && !householdResidents.isEmpty()) defaultId = householdResidents.get(0).getId();
        Long finalDefaultId = defaultId;
        List<PayerOption> options = householdResidents.stream().map(r -> new PayerOption(r.getId(), r.getFullName(), r.getEmail(),
                r.getId().equals(finalDefaultId))).collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        if (invoice.getPayerResidentId() != null && invoice.getPayerResidentId() != systemId
                && options.stream().noneMatch(o -> o.id().equals(invoice.getPayerResidentId()))) {
            residents.findById(invoice.getPayerResidentId()).ifPresent(r -> options.add(0,
                    new PayerOption(r.getId(), r.getFullName(), r.getEmail(), true)));
        }
        return options;
    }

    @PostMapping("/{id}/issue")
    public InvoiceView issue(@PathVariable long id) { return service.transition(id, InvoiceStatus.ISSUED); }

    @PostMapping("/{id}/cancel")
    public InvoiceView cancel(@PathVariable long id) { return service.transition(id, InvoiceStatus.CANCELLED); }
}

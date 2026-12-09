package com.example.demo.controller;

import com.example.demo.dto.ResidentBillingDtos.PortalOverview;
import com.example.demo.dto.ResidentBillingDtos.ResidentBillView;
import com.example.demo.dto.ResidentBillingDtos.ResidentInvoiceView;
import com.example.demo.dto.ResidentBillingDtos.ResidentPaymentView;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.ResidentBillingService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/user/billing")
public class ResidentBillingController {
    private final ResidentBillingService billing;

    public ResidentBillingController(ResidentBillingService billing) {
        this.billing = billing;
    }

    @GetMapping("/overview")
    public PortalOverview overview(
            @AuthenticationPrincipal AccountPrincipal account,
            @RequestParam(required = false) Long householdId
    ) {
        return billing.overview(account, householdId);
    }

    @GetMapping("/bills")
    public List<ResidentBillView> listBills(
            @AuthenticationPrincipal AccountPrincipal account,
            @RequestParam(required = false) Long householdId
    ) {
        return billing.listBills(account, householdId);
    }

    @GetMapping("/bills/{id}")
    public ResidentBillView getBill(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable long id
    ) {
        return billing.getBill(account, id);
    }

    @GetMapping("/invoices")
    public List<ResidentInvoiceView> listInvoices(
            @AuthenticationPrincipal AccountPrincipal account,
            @RequestParam(required = false) Long householdId
    ) {
        return billing.listInvoices(account, householdId);
    }

    @GetMapping("/invoices/{id}")
    public ResidentInvoiceView getInvoice(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable long id
    ) {
        return billing.getInvoice(account, id);
    }

    @GetMapping("/payments")
    public List<ResidentPaymentView> listPayments(
            @AuthenticationPrincipal AccountPrincipal account,
            @RequestParam(required = false) Long householdId
    ) {
        return billing.listPayments(account, householdId);
    }

    @GetMapping("/payments/{id}")
    public ResidentPaymentView getPayment(
            @AuthenticationPrincipal AccountPrincipal account,
            @PathVariable long id
    ) {
        return billing.getPayment(account, id);
    }
}

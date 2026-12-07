package com.example.demo.service;

import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Invoice;
import com.example.demo.entity.Payment;
import com.example.demo.enums.*;
import com.example.demo.repository.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FeeStatisticsServiceTests {
    BillRepository bills = mock(BillRepository.class);
    FeeCampaignRepository campaigns = mock(FeeCampaignRepository.class);
    PaymentRepository payments = mock(PaymentRepository.class);
    InvoiceRepository invoices = mock(InvoiceRepository.class);
    FeeStatisticsService service = new FeeStatisticsService(bills, campaigns, payments, invoices);

    @Test void paidInvoiceIsCountedOnceAndAllocatedByBillWhileDebtIsMandatoryOnly() {
        FeeCampaign management = campaign(1L, "MANAGEMENT", FeeObligation.MANDATORY);
        FeeCampaign utility = campaign(2L, "WATER", FeeObligation.MANDATORY);
        FeeCampaign donation = campaign(3L, "DONATION", FeeObligation.VOLUNTARY);
        Bill first = bill(11L, management, 8L, 700L, 50L, BillStatus.PAID);
        Bill second = bill(12L, utility, 8L, 700L, 50L, BillStatus.PAID);
        Bill voluntary = bill(13L, donation, 8L, null, null, BillStatus.PAID);
        Payment invoicePayment = payment(21L, null, 700L, "100");
        Payment duplicateInvoicePayment = payment(23L, null, 700L, "100");
        Payment donationPayment = payment(22L, 13L, null, "25");
        when(campaigns.findAll()).thenReturn(List.of(management, utility, donation));
        when(bills.findAll()).thenReturn(List.of(first, second, voluntary));
        Invoice paid = new Invoice(); paid.setId(700L); paid.setStatus(InvoiceStatus.PAID);
        when(invoices.findAll()).thenReturn(List.of(paid));
        when(payments.findAll()).thenReturn(List.of(invoicePayment, duplicateInvoicePayment, donationPayment));
        when(payments.findByBillIdOrderById(11L)).thenReturn(List.of());
        when(payments.findByBillIdOrderById(12L)).thenReturn(List.of());
        when(payments.findByBillIdOrderById(13L)).thenReturn(List.of(donationPayment));
        when(payments.findByInvoiceIdOrderById(700L)).thenReturn(List.of(invoicePayment));

        Map<String, Object> result = service.report("2026-06", "2026-07", null, null, null);

        assertEquals(new BigDecimal("100"), result.get("totalReceivable"));
        assertEquals(new BigDecimal("125"), result.get("verifiedCollected"));
        assertEquals(new BigDecimal("0"), result.get("mandatoryDebt"));
        assertEquals(1, result.get("householdsPaid"));
        assertEquals(1, result.get("householdsLiable"));
        assertEquals(new BigDecimal("0"), result.get("legacyUnreconciled"));
        @SuppressWarnings("unchecked") List<Map<String, Object>> rows = new java.util.ArrayList<>((Collection<Map<String, Object>>) result.get("rows"));
        assertEquals(new BigDecimal("50"), row(rows, 1L).get("collected"));
        assertEquals(new BigDecimal("50"), row(rows, 2L).get("collected"));
        assertEquals(new BigDecimal("25"), row(rows, 3L).get("collected"));
    }

    @Test void legacyPaidWithoutLedgerIsSeparateAndRefundedPaymentIsNotCollected() {
        FeeCampaign mandatory = campaign(4L, "SERVICE", FeeObligation.MANDATORY);
        Bill legacy = bill(31L, mandatory, 9L, null, null, BillStatus.PAID);
        Payment refund = payment(41L, null, 800L, "90"); refund.setStatus(PaymentStatus.REFUNDED);
        Invoice refundedInvoice = new Invoice(); refundedInvoice.setId(800L); refundedInvoice.setStatus(InvoiceStatus.PAID);
        when(campaigns.findAll()).thenReturn(List.of(mandatory));
        when(bills.findAll()).thenReturn(List.of(legacy));
        when(invoices.findAll()).thenReturn(List.of(refundedInvoice));
        when(payments.findAll()).thenReturn(List.of(refund));
        when(payments.findByBillIdOrderById(31L)).thenReturn(List.of());
        when(payments.findByInvoiceIdOrderById(null)).thenReturn(List.of());

        Map<String, Object> result = service.report(null, null, null, null, null);

        assertEquals(BigDecimal.ZERO, result.get("verifiedCollected"));
        assertEquals(new BigDecimal("50"), result.get("legacyUnreconciled"));
        assertEquals(new BigDecimal("0"), result.get("mandatoryDebt"));
    }

    private FeeCampaign campaign(Long id, String feeType, FeeObligation obligation) {
        FeeCampaign c = new FeeCampaign(); c.setId(id); c.setName(feeType + " campaign"); c.setFeeTypeCode(feeType);
        c.setBillingMonth(LocalDate.of(2026, 6, 1)); c.setObligation(obligation); return c;
    }

    private Bill bill(Long id, FeeCampaign campaign, Long household, Long invoice, Long campaignId, BillStatus status) {
        Bill b = new Bill(); b.setId(id); b.setCampaignId(campaign.getId()); b.setHouseholdId(household);
        b.setBillingInvoiceId(invoice); b.setAmountDue(campaign.getObligation() == FeeObligation.MANDATORY ? new BigDecimal("50") : null);
        b.setStatus(status); return b;
    }

    private Payment payment(Long id, Long bill, Long invoice, String amount) {
        Payment p = new Payment(); p.setId(id); p.setBillId(bill); p.setInvoiceId(invoice);
        p.setAmount(new BigDecimal(amount)); p.setStatus(PaymentStatus.PAID); p.setPaidAt(LocalDateTime.of(2026, 7, 5, 12, 0));
        return p;
    }

    private Map<String, Object> row(List<Map<String, Object>> rows, Long campaignId) {
        return rows.stream().filter(row -> campaignId.equals(row.get("campaignId"))).findFirst().orElseThrow();
    }
}

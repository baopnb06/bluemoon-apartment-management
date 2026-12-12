package com.example.demo.service;

import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Payment;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.enums.PaymentStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.InvoiceRepository;
import com.example.demo.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
public class FeeStatisticsService {
    private final BillRepository bills;
    private final FeeCampaignRepository campaigns;
    private final PaymentRepository payments;
    private final InvoiceRepository invoices;

    public FeeStatisticsService(BillRepository bills, FeeCampaignRepository campaigns,
                                PaymentRepository payments, InvoiceRepository invoices) {
        this.bills = bills;
        this.campaigns = campaigns;
        this.payments = payments;
        this.invoices = invoices;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> report(String billingMonth, String paymentMonth, Long campaignId,
                                      String feeTypeCode, Long householdId) {
        return report(billingMonth, paymentMonth, null, campaignId, feeTypeCode, householdId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> report(String billingMonth, String paymentMonth, LocalDate paymentDate, Long campaignId,
                                      String feeTypeCode, Long householdId) {
        LocalDate billingDate = parseMonth(billingMonth, "billingMonth");
        YearMonth paymentPeriod = paymentMonth == null || paymentMonth.isBlank() ? null : parseYearMonth(paymentMonth);
        Map<Long, FeeCampaign> campaignById = new HashMap<>();
        campaigns.findAll().forEach(c -> campaignById.put(c.getId(), c));
        Map<Long, List<Bill>> invoiceBills = new HashMap<>();
        Map<Long, Bill> billById = new HashMap<>();
        bills.findAll().forEach(b -> {
            billById.put(b.getId(), b);
            if (b.getBillingInvoiceId() != null) invoiceBills.computeIfAbsent(b.getBillingInvoiceId(), ignored -> new ArrayList<>()).add(b);
        });
        Set<Long> paidInvoiceIds = new HashSet<>();
        invoices.findAll().stream().filter(i -> i.getStatus() == InvoiceStatus.PAID).forEach(i -> paidInvoiceIds.add(i.getId()));

        List<Bill> selected = billById.values().stream().filter(b -> {
            FeeCampaign c = campaignById.get(b.getCampaignId());
            return c != null && c.getObligation() == FeeObligation.MANDATORY && b.getAmountDue() != null
                    && b.getStatus() != BillStatus.CANCELLED
                    && c.getStatus() != com.example.demo.enums.FeeCampaignStatus.CANCELLED
                    && (billingDate == null || c.getBillingMonth().equals(billingDate))
                    && (campaignId == null || Objects.equals(campaignId, c.getId()))
                    && (feeTypeCode == null || feeTypeCode.isBlank() || feeTypeCode.equals(c.getFeeTypeCode()))
                    && (householdId == null || Objects.equals(householdId, b.getHouseholdId()));
        }).toList();
        BigDecimal receivable = selected.stream().map(Bill::getAmountDue).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal debt = selected.stream().filter(b -> b.getStatus() != BillStatus.PAID
                        && (b.getBillingInvoiceId() == null || !paidInvoiceIds.contains(b.getBillingInvoiceId())))
                .map(Bill::getAmountDue).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Map<String, Object>> rows = new TreeMap<>();
        Map<String, BigDecimal> paidByBill = new HashMap<>();
        BigDecimal verifiedCollected = BigDecimal.ZERO;
        Set<Long> processedInvoicePayments = new HashSet<>();
        List<Payment> allPayments = payments.findAll();
        for (Payment p : allPayments) {
            if (p.getStatus() != PaymentStatus.PAID || p.getPaidAt() == null) continue;
            if (paymentPeriod != null && !YearMonth.from(p.getPaidAt()).equals(paymentPeriod)) continue;
            if (paymentDate != null && !p.getPaidAt().toLocalDate().equals(paymentDate)) continue;
            if (p.getInvoiceId() != null) {
                if (!processedInvoicePayments.add(p.getInvoiceId())) continue;
                if (!paidInvoiceIds.contains(p.getInvoiceId())) continue;
                List<Bill> allocated = invoiceBills.getOrDefault(p.getInvoiceId(), List.of());
                boolean affectsFilter = false;
                BigDecimal allocatedAmount = BigDecimal.ZERO;
                for (Bill b : allocated) {
                    FeeCampaign c = campaignById.get(b.getCampaignId());
                    if (c == null || b.getAmountDue() == null) continue;
                    if (billingDate != null && !billingDate.equals(c.getBillingMonth())) continue;
                    if (campaignId != null && !campaignId.equals(c.getId())) continue;
                    if (feeTypeCode != null && !feeTypeCode.isBlank() && !feeTypeCode.equals(c.getFeeTypeCode())) continue;
                    if (householdId != null && !householdId.equals(b.getHouseholdId())) continue;
                    affectsFilter = true;
                    allocatedAmount = allocatedAmount.add(b.getAmountDue());
                    paidByBill.merge(String.valueOf(b.getId()), b.getAmountDue(), BigDecimal::add);
                    addRow(rows, b, campaignById, b.getAmountDue(), true, false);
                }
                if (affectsFilter) {
                    verifiedCollected = verifiedCollected.add(allocatedAmount);
                }
            } else if (p.getBillId() != null) {
                Bill b = billById.get(p.getBillId());
                if (b == null) continue;
                FeeCampaign c = campaignById.get(b.getCampaignId());
                if (c == null || (billingDate != null && !billingDate.equals(c.getBillingMonth()))
                        || (campaignId != null && !campaignId.equals(c.getId()))
                        || (feeTypeCode != null && !feeTypeCode.isBlank() && !feeTypeCode.equals(c.getFeeTypeCode()))
                        || (householdId != null && !householdId.equals(b.getHouseholdId()))) continue;
                BigDecimal amount = p.getAmount() == null ? BigDecimal.ZERO : p.getAmount();
                verifiedCollected = verifiedCollected.add(amount);
                if (c.getObligation() == FeeObligation.MANDATORY) {
                    paidByBill.merge(String.valueOf(b.getId()), amount, BigDecimal::add);
                    addRow(rows, b, campaignById, amount, true, false);
                } else {
                    addContributionRow(rows, b, c, amount);
                }
            }
        }
        // Filtered collection total is the sum of verified ledger entries; invoice totals are allocated by bill snapshot.
        Set<Long> ledgerPaidBillIds = new HashSet<>();
        Set<Long> ledgerPaidInvoiceIds = new HashSet<>();
        allPayments.stream().filter(p -> p.getStatus() == PaymentStatus.PAID).forEach(p -> {
            if (p.getBillId() != null) ledgerPaidBillIds.add(p.getBillId());
            if (p.getInvoiceId() != null) ledgerPaidInvoiceIds.add(p.getInvoiceId());
        });
        BigDecimal legacyUnreconciled = selected.stream().filter(b -> b.getStatus() == BillStatus.PAID)
                .filter(b -> !ledgerPaidBillIds.contains(b.getId())
                        && (b.getBillingInvoiceId() == null || !ledgerPaidInvoiceIds.contains(b.getBillingInvoiceId())))
                .map(Bill::getAmountDue).reduce(BigDecimal.ZERO, BigDecimal::add);
        selected.forEach(b -> addRow(rows, b, campaignById, BigDecimal.ZERO, false,
                b.getStatus() != BillStatus.PAID && (b.getBillingInvoiceId() == null || !paidInvoiceIds.contains(b.getBillingInvoiceId()))));
        Set<Long> liableHouseholds = new HashSet<>();
        Set<Long> fullyPaidHouseholds = new HashSet<>();
        Map<Long, BigDecimal> dueByHousehold = new HashMap<>();
        Map<Long, BigDecimal> verifiedByHousehold = new HashMap<>();
        for (Bill b : selected) {
            if (b.getHouseholdId() == null) continue;
            liableHouseholds.add(b.getHouseholdId());
            dueByHousehold.merge(b.getHouseholdId(), b.getAmountDue(), BigDecimal::add);
            verifiedByHousehold.merge(b.getHouseholdId(), paidByBill.getOrDefault(String.valueOf(b.getId()), BigDecimal.ZERO), BigDecimal::add);
        }
        dueByHousehold.forEach((id, due) -> {
            if (verifiedByHousehold.getOrDefault(id, BigDecimal.ZERO).compareTo(due) >= 0) fullyPaidHouseholds.add(id);
        });
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("filters", Map.of("billingMonth", billingMonth == null ? "" : billingMonth,
                "paymentMonth", paymentMonth == null ? "" : paymentMonth,
                "paymentDate", paymentDate == null ? "" : paymentDate.toString()));
        response.put("totalReceivable", receivable);
        response.put("verifiedCollected", verifiedCollected);
        response.put("mandatoryDebt", debt);
        response.put("householdsPaid", fullyPaidHouseholds.size());
        response.put("householdsLiable", liableHouseholds.size());
        response.put("legacyUnreconciled", legacyUnreconciled);
        response.put("rows", rows.values());
        response.put("refundPolicy", "REFUNDED and CANCELLED are excluded from verified collections; legacy PAID without a PAID ledger row is shown separately as unreconciled.");
        return response;
    }

    private void addRow(Map<String, Map<String, Object>> rows, Bill b, Map<Long, FeeCampaign> campaignById,
                        BigDecimal collected, boolean paid, boolean debtEligible) {
        FeeCampaign c = campaignById.get(b.getCampaignId());
        if (c == null) return;
        String key = c.getId() + ":" + b.getHouseholdId();
        Map<String, Object> row = rows.computeIfAbsent(key, ignored -> {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("campaignId", c.getId()); value.put("campaign", c.getName());
            value.put("billingMonth", c.getBillingMonth().toString().substring(0, 7));
            value.put("feeTypeCode", c.getFeeTypeCode()); value.put("householdId", b.getHouseholdId());
            value.put("receivable", BigDecimal.ZERO); value.put("collected", BigDecimal.ZERO); value.put("debt", BigDecimal.ZERO);
            return value;
        });
        if (!paid) {
            BigDecimal due = b.getAmountDue();
            row.put("receivable", ((BigDecimal) row.get("receivable")).add(due));
            if (debtEligible) row.put("debt", ((BigDecimal) row.get("debt")).add(due));
        } else if (collected.signum() > 0) row.put("collected", ((BigDecimal) row.get("collected")).add(collected));
    }

    private void addContributionRow(Map<String, Map<String, Object>> rows, Bill b, FeeCampaign campaign, BigDecimal amount) {
        String key = campaign.getId() + ":" + b.getHouseholdId();
        Map<String, Object> row = rows.computeIfAbsent(key, ignored -> {
            Map<String, Object> value = new LinkedHashMap<>();
            value.put("campaignId", campaign.getId()); value.put("campaign", campaign.getName());
            value.put("billingMonth", campaign.getBillingMonth().toString().substring(0, 7));
            value.put("feeTypeCode", campaign.getFeeTypeCode()); value.put("householdId", b.getHouseholdId());
            value.put("receivable", BigDecimal.ZERO); value.put("collected", BigDecimal.ZERO); value.put("debt", BigDecimal.ZERO);
            return value;
        });
        row.put("collected", ((BigDecimal) row.get("collected")).add(amount));
    }

    private LocalDate parseMonth(String value, String field) {
        if (value == null || value.isBlank()) return null;
        try { return YearMonth.parse(value).atDay(1); }
        catch (RuntimeException ex) { throw new IllegalArgumentException(field + " must use YYYY-MM"); }
    }
    private YearMonth parseYearMonth(String value) {
        try { return YearMonth.parse(value); }
        catch (RuntimeException ex) { throw new IllegalArgumentException("paymentMonth must use YYYY-MM"); }
    }
}

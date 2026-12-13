package com.example.demo.service;

import com.example.demo.config.DemoQrSettings;
import com.example.demo.entity.Invoice;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.dto.FeeContributionDtos.AddParticipantRequest;
import com.example.demo.repository.FeeCampaignRepository;
import java.time.YearMonth;
import java.util.UUID;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.security.AccountPrincipal;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DemoQrPaymentService {
    private final DemoQrSettings settings;
    private final JdbcTemplate jdbc;
    private final ResidentBillingService billing;
    private final BillRepository bills;
    private final PaymentLedgerService ledger;
    private final DemoPaymentLinks links;
    private final FeeCampaignRepository campaigns;
    private final FeeContributionService contributions;

    public DemoQrPaymentService(DemoQrSettings settings, JdbcTemplate jdbc, ResidentBillingService billing,
                                BillRepository bills, PaymentLedgerService ledger, DemoPaymentLinks links,
                                FeeCampaignRepository campaigns, FeeContributionService contributions) {
        this.settings = settings;
        this.jdbc = jdbc;
        this.billing = billing;
        this.bills = bills;
        this.ledger = ledger;
        this.links = links;
        this.campaigns = campaigns;
        this.contributions = contributions;
    }

    @Transactional(readOnly = true)
    public Qr qr(AccountPrincipal principal, long id) {
        requireDemo();
        Invoice invoice = ownedInvoice(principal, id);
        BigDecimal total = payableTotal(invoice);
        var link = links.issue(id);
        return buildQr(invoice.getInvoiceNumber(), null, total, link);
    }

    @Transactional(readOnly = true)
    public Preview preview(AccountPrincipal principal, String token) {
        requireDemo();
        var ticket = links.require(token);
        if (ticket.contribution() != null) return previewContribution(principal, ticket.contribution());
        Invoice invoice = ownedInvoice(principal, ticket.invoiceId());
        var view = billing.invoiceView(invoice);
        List<String> periods = view.bills().stream().map(bill -> bill.billingMonth())
                .filter(Objects::nonNull).distinct().sorted().map(period -> period.toString()).toList();
        String description = view.description();
        if (description == null || description.isBlank()) description = "Thanh toán hóa đơn " + view.invoiceNumber();
        return new Preview(view.invoiceNumber(), view.apartmentNumber(), periods, description,
                view.totalAmount().toPlainString(), view.status(), null, null);
    }

    @Transactional(readOnly = true)
    public Status status(AccountPrincipal principal, String token) {
        requireDemo();
        var ticket = links.require(token);
        if (ticket.contribution() != null) return new Status(previewContribution(principal, ticket.contribution()).status());
        return new Status(ownedInvoice(principal, ticket.invoiceId()).getStatus());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Confirmation confirm(AccountPrincipal principal, String token) {
        requireDemo();
        var ticket = links.require(token);
        if (ticket.contribution() != null) return confirmContribution(principal, ticket.contribution());
        Invoice invoice = ownedInvoice(principal, ticket.invoiceId());
        if (invoice.getStatus() != InvoiceStatus.ISSUED && invoice.getStatus() != InvoiceStatus.PAID)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hóa đơn không thể thanh toán mô phỏng.");
        try {
            // The ledger locks the invoice and checks the amount against its bill snapshots.
            var payment = ledger.recordDemoInvoice(invoice.getId(), invoice.getTotalAmount(), principal);
            return new Confirmation(payment.getReceiptNumber(), InvoiceStatus.PAID);
        } catch (IllegalArgumentException | IllegalStateException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hóa đơn không thể thanh toán mô phỏng.");
        }
    }

    public boolean contributionsEnabled() {
        return settings.enabled();
    }

    @Transactional(readOnly = true)
    public Qr contributionQr(AccountPrincipal principal, ContributionRequest request) {
        requireDemo();
        requireResident(principal);
        var intent = new DemoPaymentLinks.Contribution(request.campaignId(), request.householdId(), principal.userId(),
                principal.residentId(), new BigDecimal(request.amount()), request.requestKey());
        FeeCampaign campaign = contributionCampaign(intent.campaignId(), false);
        requireOwnedContribution(principal, intent);
        if (ledger.findDemoContribution(intent) == null) requireOpen(campaign);
        return buildQr(campaign.getCampaignCode(), campaign.getName(), intent.amount(), links.issue(intent));
    }

    private Qr buildQr(String number, String campaignName, BigDecimal amount, DemoPaymentLinks.Ticket ticket) {
        String url = settings.frontendOrigin() + "/demo-payment/" + ticket.token();
        return new Qr("DEMO", number, amount.toPlainString(), url, VietQrService.encodePng(url),
                ticket.token(), ticket.expiresAt(), campaignName);
    }

    private Preview previewContribution(AccountPrincipal principal, DemoPaymentLinks.Contribution intent) {
        String apartment = requireOwnedContribution(principal, intent);
        FeeCampaign campaign = contributionCampaign(intent.campaignId(), false);
        var payment = ledger.findDemoContribution(intent);
        InvoiceStatus status = payment != null ? InvoiceStatus.PAID
                : campaign.getStatus() == FeeCampaignStatus.OPEN ? InvoiceStatus.ISSUED : InvoiceStatus.CANCELLED;
        return new Preview(campaign.getCampaignCode(), apartment, List.of(YearMonth.from(campaign.getBillingMonth()).toString()),
                campaign.getName(), intent.amount().toPlainString(), status, campaign.getName(),
                payment == null ? null : payment.getReceiptNumber());
    }

    private Confirmation confirmContribution(AccountPrincipal principal, DemoPaymentLinks.Contribution intent) {
        requireOwnedContribution(principal, intent);
        FeeCampaign campaign = contributionCampaign(intent.campaignId(), true);
        var previous = ledger.findDemoContribution(intent);
        if (previous != null) return new Confirmation(previous.getReceiptNumber(), InvoiceStatus.PAID);
        requireOpen(campaign);

        try {
            long billId = bills.findByCampaignIdAndHouseholdId(intent.campaignId(), intent.householdId())
                    .map(com.example.demo.entity.Bill::getId)
                    .orElseGet(() -> contributions.addParticipant(intent.campaignId(),
                            new AddParticipantRequest(intent.householdId())).billId());
            var payment = ledger.recordDemoContribution(billId, intent, principal);
            return new Confirmation(payment.getReceiptNumber(), InvoiceStatus.PAID);
        } catch (IllegalArgumentException | IllegalStateException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, error.getMessage());
        } catch (DataIntegrityViolationException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Dữ liệu đóng góp đã thay đổi. Vui lòng tải lại.");
        }
    }

    private String requireOwnedContribution(AccountPrincipal principal, DemoPaymentLinks.Contribution intent) {
        requireResident(principal);
        if (!Objects.equals(principal.userId(), intent.userId()) || !Objects.equals(principal.residentId(), intent.residentId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hãy dùng tài khoản cư dân đã tạo mã QR đóng góp.");
        }
        return billing.requireOwnedHousehold(principal, intent.householdId());
    }

    private FeeCampaign contributionCampaign(long id, boolean lock) {
        var campaign = (lock ? campaigns.findLockedById(id) : campaigns.findById(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đợt đóng góp."));
        FeeContributionService.requireVoluntaryCampaign(campaign);
        return campaign;
    }

    private static void requireOpen(FeeCampaign campaign) {
        if (campaign.getStatus() != FeeCampaignStatus.OPEN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Đợt đóng góp đã ngừng nhận đóng góp.");
        }
    }

    private void requireDemo() {
        if (!settings.enabled()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Thanh toán mô phỏng đang tắt.");
        }
        if (!settings.matchesDatabase(jdbc.queryForObject("SELECT DATABASE()", String.class))) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chưa kết nối database mô phỏng.");
        }
        if (Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM payments
                    WHERE (provider_code IS NULL OR provider_code <> ?)
                        AND (method = 'BANK_TRANSFER' OR payment_channel IN ('QR', 'TRANSFER')
                            OR provider_transaction_id IS NOT NULL))
                """, Boolean.class, PaymentLedgerService.DEMO_PROVIDER))) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Database có giao dịch ngân hàng, không thể chạy demo.");
        }
    }

    private Invoice ownedInvoice(AccountPrincipal principal, long id) {
        requireResident(principal);
        return billing.requireOwnedInvoice(principal, id);
    }

    private static void requireResident(AccountPrincipal principal) {
        if (principal == null || !principal.active() || !"USER".equals(principal.role())
                || principal.residentId() == null || principal.userId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hãy dùng tài khoản cư dân để thanh toán mô phỏng.");
        }
    }

    private BigDecimal payableTotal(Invoice invoice) {
        try {
            BigDecimal total = PaymentLedgerService.payableInvoiceTotal(invoice,
                    bills.findByBillingInvoiceIdOrderById(invoice.getId()));
            if (total.signum() > 0) return total;
        } catch (IllegalArgumentException | IllegalStateException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hóa đơn không đủ điều kiện thanh toán.");
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Hóa đơn không đủ điều kiện thanh toán.");
    }

    public record Qr(String mode, String invoiceNumber, String amount, String paymentUrl, String pngBase64,
                     String token, Instant expiresAt, String campaignName) {}
    public record Preview(String invoiceNumber, String apartmentNumber, List<String> billingPeriods, String description,
                          String amount, InvoiceStatus status, String campaignName, String receiptNumber) {}
    public record ContributionRequest(@NotNull @Positive Long campaignId, @NotNull @Positive Long householdId,
                                      @NotNull @Pattern(regexp = "[1-9][0-9]{0,14}",
                                              message = "Số tiền phải là VND nguyên dương, tối đa 15 chữ số.") String amount,
                                      @NotNull UUID requestKey) {}
    public record Status(InvoiceStatus status) {}
    public record Confirmation(String receiptNumber, InvoiceStatus status) {}
}

package com.example.demo.service;

import com.example.demo.config.DemoQrSettings;
import com.example.demo.entity.Invoice;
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

    public DemoQrPaymentService(DemoQrSettings settings, JdbcTemplate jdbc, ResidentBillingService billing,
                                BillRepository bills, PaymentLedgerService ledger, DemoPaymentLinks links) {
        this.settings = settings;
        this.jdbc = jdbc;
        this.billing = billing;
        this.bills = bills;
        this.ledger = ledger;
        this.links = links;
    }

    @Transactional(readOnly = true)
    public Qr qr(AccountPrincipal principal, long id) {
        requireDemo();
        Invoice invoice = ownedInvoice(principal, id);
        BigDecimal total = payableTotal(invoice);
        var link = links.issue(id);
        String url = settings.frontendOrigin() + "/demo-payment/" + link.token();
        return new Qr("DEMO", invoice.getInvoiceNumber(), total.toPlainString(), url, VietQrService.encodePng(url),
                link.token(), link.expiresAt());
    }

    @Transactional(readOnly = true)
    public Preview preview(AccountPrincipal principal, String token) {
        requireDemo();
        Invoice invoice = ownedInvoice(principal, links.invoiceId(token));
        var view = billing.invoiceView(invoice);
        List<String> periods = view.bills().stream().map(bill -> bill.billingMonth())
                .filter(Objects::nonNull).distinct().sorted().map(period -> period.toString()).toList();
        String description = view.description();
        if (description == null || description.isBlank()) description = "Thanh toán hóa đơn " + view.invoiceNumber();
        return new Preview(view.invoiceNumber(), view.apartmentNumber(), periods, description,
                view.totalAmount().toPlainString(), view.status());
    }

    @Transactional(readOnly = true)
    public Status status(AccountPrincipal principal, String token) {
        requireDemo();
        return new Status(ownedInvoice(principal, links.invoiceId(token)).getStatus());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Confirmation confirm(AccountPrincipal principal, String token) {
        requireDemo();
        Invoice invoice = ownedInvoice(principal, links.invoiceId(token));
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
        if (principal == null || !principal.active() || !"USER".equals(principal.role())
                || principal.residentId() == null || principal.userId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hãy dùng tài khoản cư dân để thanh toán mô phỏng.");
        }
        return billing.requireOwnedInvoice(principal, id);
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
                     String token, Instant expiresAt) {}
    public record Preview(String invoiceNumber, String apartmentNumber, List<String> billingPeriods, String description,
                          String amount, InvoiceStatus status) {}
    public record Status(InvoiceStatus status) {}
    public record Confirmation(String receiptNumber, InvoiceStatus status) {}
}

package com.example.demo.service;

import com.example.demo.dto.RecordPaymentRequest;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Invoice;
import com.example.demo.entity.Payment;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.InvoiceRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.security.AccountPrincipal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class PaymentLedgerService {
    private final PaymentRepository payments;
    private final InvoiceRepository invoices;
    private final BillRepository bills;
    private final ResidentRepository residents;
    private final MembershipRepository memberships;

    public PaymentLedgerService(PaymentRepository payments, InvoiceRepository invoices, BillRepository bills,
                                ResidentRepository residents, MembershipRepository memberships) {
        this.payments = payments; this.invoices = invoices; this.bills = bills;
        this.residents = residents; this.memberships = memberships;
    }

    @Transactional
    public Payment record(RecordPaymentRequest r, AccountPrincipal actor) {
        if (actor == null || !actor.active() || !actor.isAdmin() || actor.userId() == null)
            throw new SecurityException("Chỉ admin đang hoạt động mới được ghi nhận thanh toán");
        if ((r.billId() == null) == (r.invoiceId() == null)) throw new IllegalArgumentException("Phải chọn đúng một invoice hoặc bill tự nguyện");
        validateMethodChannel(r);
        if (r.idempotencyKey().length() > 128) throw new IllegalArgumentException("Idempotency key tối đa 128 ký tự");
        var retry = payments.findByIdempotencyKey(r.idempotencyKey());
        if (retry.isPresent()) {
            Payment old = retry.get();
            if (matches(old, r)) return old;
            throw new IllegalStateException("Idempotency key đã được dùng cho giao dịch khác");
        }
        if (!residents.existsById(r.payerResidentId())) throw new IllegalArgumentException("Người nộp không tồn tại");

        LocalDateTime now = LocalDateTime.now();
        Payment p = new Payment();
        p.setBillId(r.billId()); p.setInvoiceId(r.invoiceId()); p.setPayerResidentId(r.payerResidentId());
        p.setRecordedByUserId(actor.userId()); p.setAmount(r.amount()); p.setMethod(r.method()); p.setPaymentChannel(r.channel());
        p.setIdempotencyKey(r.idempotencyKey()); p.setExternalReference(blankToNull(r.externalReference()));
        p.setNote(blankToNull(r.note())); p.setReceiptNumber("FEE-" + UUID.randomUUID());
        p.setPaidAt(now); p.setRecordedAt(now); p.setStatus(PaymentStatus.PAID);

        Payment retryAfterLock = r.invoiceId() != null ? recordInvoice(r, p) : recordVoluntaryBill(r, p);
        if (retryAfterLock != null) return retryAfterLock;
        return payments.save(p);
    }

    private Payment recordInvoice(RecordPaymentRequest r, Payment p) {
        Invoice invoice = invoices.findLockedById(r.invoiceId()).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy invoice"));
        List<Bill> invoiceBills = bills.findLockedByBillingInvoiceIdOrderById(invoice.getId());
        Payment retry = lockedRetry(r);
        if (retry != null) return retry;
        if (invoice.getStatus() == InvoiceStatus.PAID)
            throw new IllegalStateException("Invoice đã được thanh toán; hãy dùng idempotency key của giao dịch gốc để retry");
        if (invoice.getStatus() != InvoiceStatus.ISSUED || invoiceBills.isEmpty()) throw new IllegalStateException("Invoice chưa ISSUED hoặc không có bill");
        BigDecimal total = BigDecimal.ZERO;
        for (Bill bill : invoiceBills) {
            if (bill.getStatus() != BillStatus.UNPAID || bill.getObligation() != FeeObligation.MANDATORY)
                throw new IllegalStateException("Invoice có bill không hợp lệ hoặc đã thanh toán");
            total = total.add(amountOf(bill));
        }
        if (total.compareTo(invoice.getTotalAmount()) != 0 || total.compareTo(r.amount()) != 0)
            throw new IllegalArgumentException("Số tiền phải khớp chính xác tổng Invoice: " + total.toPlainString());
        boolean invoicePayer = r.payerResidentId().equals(invoice.getPayerResidentId());
        if (!invoicePayer && invoice.getHouseholdId() != null && !memberships.existsCurrentMembership(
                invoice.getHouseholdId(), r.payerResidentId(), LocalDate.now()))
            throw new IllegalArgumentException("Người thanh toán phải là cư dân hiện tại trong cùng hộ với Invoice");
        invoice.setPayerResidentId(r.payerResidentId());
        residents.findById(r.payerResidentId()).ifPresent(resident -> invoice.setResidentNameSnapshot(resident.getFullName()));
        invoice.setStatus(InvoiceStatus.PAID);
        invoiceBills.forEach(b -> b.setStatus(BillStatus.PAID));
        return null;
    }

    private Payment recordVoluntaryBill(RecordPaymentRequest r, Payment p) {
        Bill bill = bills.findLockedById(r.billId()).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bill"));
        Payment retry = lockedRetry(r);
        if (retry != null) return retry;
        if (bill.getObligation() != FeeObligation.VOLUNTARY || bill.getBillingInvoiceId() != null)
            throw new IllegalStateException("Chỉ bill tự nguyện độc lập được thanh toán trực tiếp");
        if (bill.getStatus() != BillStatus.UNPAID || amountOf(bill).compareTo(r.amount()) != 0)
            throw new IllegalArgumentException("Bill phải chưa thanh toán và số tiền phải khớp chính xác");
        bill.setStatus(BillStatus.PAID);
        return null;
    }

    @Transactional(readOnly = true)
    public List<Payment> recentPayments(AccountPrincipal actor) {
        if (actor == null || !actor.active() || !actor.isAdmin()) throw new SecurityException("Chỉ admin mới được xem lịch sử thanh toán");
        return payments.findByStatusOrderByPaidAtDescIdDesc(PaymentStatus.PAID, PageRequest.of(0, 250));
    }

    private static BigDecimal amountOf(Bill b) { return b.getAmountDue() != null ? b.getAmountDue() : BigDecimal.valueOf(b.getAmount()).setScale(0); }
    private static void validateMethodChannel(RecordPaymentRequest r) {
        boolean valid = switch (r.channel()) {
            case CASH -> r.method() == PaymentMethod.CASH;
            case TRANSFER, QR -> r.method() == PaymentMethod.BANK_TRANSFER;
            case OTHER -> r.method() == PaymentMethod.OTHER;
        };
        if (!valid) throw new IllegalArgumentException("Phương thức không khớp kênh thanh toán");
        if (r.channel() == PaymentChannel.QR) throw new IllegalArgumentException("Thanh toán QR thật đang BLOCKED: chưa có cấu hình và xác minh callback");
    }
    private static boolean matches(Payment p, RecordPaymentRequest r) {
        return java.util.Objects.equals(p.getBillId(), r.billId()) && java.util.Objects.equals(p.getInvoiceId(), r.invoiceId())
                && java.util.Objects.equals(p.getPayerResidentId(), r.payerResidentId()) && p.getAmount().compareTo(r.amount()) == 0
                && p.getMethod() == r.method() && p.getPaymentChannel() == r.channel();
    }
    private Payment lockedRetry(RecordPaymentRequest r) {
        Payment old = payments.findLockedByIdempotencyKey(r.idempotencyKey()).orElse(null);
        if (old == null) return null;
        if (matches(old, r)) return old;
        throw new IllegalStateException("Idempotency key đã được dùng cho giao dịch khác");
    }
    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}

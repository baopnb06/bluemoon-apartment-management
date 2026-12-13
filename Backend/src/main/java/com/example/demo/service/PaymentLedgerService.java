package com.example.demo.service;

import com.example.demo.dto.RecordPaymentRequest;
import com.example.demo.dto.InvoiceDtos.PayerOption;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Invoice;
import com.example.demo.entity.Payment;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.CalculationBasis;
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
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class PaymentLedgerService {
    public static final String DEMO_PROVIDER = "BLUEMOON_DEMO";
    private static final String DEMO_KEY_PREFIX = "DEMO-QR:";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final PaymentRepository payments;
    private final InvoiceRepository invoices;
    private final BillRepository bills;
    private final ResidentRepository residents;
    private final MembershipRepository memberships;
    private final NotificationService notifications;
    private final SystemResident systemResident;

    public PaymentLedgerService(PaymentRepository payments, InvoiceRepository invoices, BillRepository bills,
                                ResidentRepository residents, MembershipRepository memberships,
                                NotificationService notifications, SystemResident systemResident) {
        this.payments = payments; this.invoices = invoices; this.bills = bills;
        this.residents = residents; this.memberships = memberships;
        this.notifications = notifications;
        this.systemResident = systemResident;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Payment record(RecordPaymentRequest r, AccountPrincipal actor) {
        if (actor == null || !actor.active() || !actor.isAdmin() || actor.userId() == null)
            throw new SecurityException("Chỉ admin đang hoạt động mới được ghi nhận thanh toán");
        if (r.idempotencyKey().startsWith(DEMO_KEY_PREFIX))
            throw new IllegalArgumentException("Khóa giao dịch dành riêng cho thanh toán mô phỏng.");
        validateMethodChannel(r);
        return recordPayment(r, actor, false);
    }

    // Called only from DemoQrPaymentService, inside its database-verified transaction.
    Payment recordDemoInvoice(long invoiceId, BigDecimal amount, AccountPrincipal actor) {
        String key = DEMO_KEY_PREFIX + invoiceId;
        var request = new RecordPaymentRequest(null, invoiceId, actor.residentId(), amount,
                PaymentMethod.BANK_TRANSFER, PaymentChannel.QR, key, null, "Thanh toán mô phỏng — Không chuyển tiền thật");
        return recordPayment(request, actor, true);
    }

    Payment findDemoContribution(DemoPaymentLinks.Contribution intent) {
        var payment = payments.findByIdempotencyKey(contributionKey(intent)).orElse(null);
        if (payment == null) return null;
        var bill = bills.findById(payment.getBillId()).orElseThrow();
        if (!DEMO_PROVIDER.equals(payment.getProviderCode()) || !Objects.equals(payment.getPayerResidentId(), intent.residentId())
                || !Objects.equals(bill.getCampaignId(), intent.campaignId()) || !Objects.equals(bill.getHouseholdId(), intent.householdId())
                || payment.getAmount().compareTo(intent.amount()) != 0) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                    "Khóa yêu cầu đã dùng cho khoản đóng góp khác.");
        }
        return payment;
    }

    Payment recordDemoContribution(long billId, DemoPaymentLinks.Contribution intent, AccountPrincipal actor) {
        var request = new RecordPaymentRequest(billId, null, actor.residentId(), intent.amount(),
                PaymentMethod.BANK_TRANSFER, PaymentChannel.QR, contributionKey(intent), null,
                "Đóng góp mô phỏng qua QR Demo");
        return recordPayment(request, actor, true);
    }

    private static String contributionKey(DemoPaymentLinks.Contribution intent) {
        return DEMO_KEY_PREFIX + "CONTRIBUTION:" + intent.userId() + ":" + intent.requestKey();
    }

    private Payment recordPayment(RecordPaymentRequest r, AccountPrincipal actor, boolean demo) {
        if ((r.billId() == null) == (r.invoiceId() == null)) throw new IllegalArgumentException("Phải chọn đúng một invoice hoặc bill tự nguyện");
        if (r.idempotencyKey().length() > 128) throw new IllegalArgumentException("Idempotency key tối đa 128 ký tự");
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        LocalDate paidOn = r.paidOn();
        validatePaidOn(paidOn, now.toLocalDate());
        var retry = payments.findByIdempotencyKey(r.idempotencyKey());
        if (retry.isPresent()) {
            Payment old = retry.get();
            if (matches(old, r)) return old;
            throw new IllegalStateException("Idempotency key đã được dùng cho giao dịch khác");
        }
        systemResident.requireResident(r.payerResidentId());
        if (!residents.existsById(r.payerResidentId())) throw new IllegalArgumentException("Người nộp không tồn tại");

        Payment p = new Payment();
        p.setBillId(r.billId()); p.setInvoiceId(r.invoiceId()); p.setPayerResidentId(r.payerResidentId());
        p.setRecordedByUserId(actor.userId()); p.setAmount(r.amount()); p.setMethod(r.method()); p.setPaymentChannel(r.channel());
        p.setIdempotencyKey(r.idempotencyKey()); p.setExternalReference(blankToNull(r.externalReference()));
        p.setNote(blankToNull(r.note())); p.setReceiptNumber("FEE-" + UUID.randomUUID());
        if (demo) {
            p.setProviderCode(DEMO_PROVIDER);
            p.setProviderTransactionId(r.idempotencyKey());
        }
        p.setPaidAt(paidOn == null ? now : paidOn.atStartOfDay());
        p.setRecordedAt(now); p.setStatus(PaymentStatus.PAID);

        LocalDate payerDate = p.getPaidAt().toLocalDate();
        Payment retryAfterLock = r.invoiceId() != null ? recordInvoice(r, payerDate, demo) : recordVoluntaryBill(r, payerDate);
        if (retryAfterLock != null) return retryAfterLock;
        Payment recorded = payments.save(p);
        if (demo) {
            notifications.notifyDemoPayment(r.payerResidentId(), recorded.getReceiptNumber());
        } else if (r.invoiceId() != null && r.channel() == PaymentChannel.TRANSFER) {
            notifications.createNotification(r.payerResidentId(),
                    "Ban quản trị đã xác nhận chuyển khoản " + InvoiceTransferReference.forInvoice(r.invoiceId())
                            + ". Biên nhận " + recorded.getReceiptNumber() + ".",
                    "Payment: " + recorded.getReceiptNumber(), "/user/billing");
        }
        return recorded;
    }

    private Payment recordInvoice(RecordPaymentRequest r, LocalDate payerDate, boolean demo) {
        Invoice invoice = invoices.findLockedById(r.invoiceId()).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy invoice"));
        if (demo && !memberships.existsCurrentMembership(invoice.getHouseholdId(), r.payerResidentId(), payerDate)) {
            throw new IllegalArgumentException("Người nộp phải thuộc hộ trên hóa đơn.");
        }
        List<Bill> invoiceBills = bills.findLockedByBillingInvoiceIdOrderById(invoice.getId());
        Payment retry = lockedRetry(r);
        if (retry != null) return retry;
        if (invoice.getStatus() == InvoiceStatus.PAID)
            throw new IllegalStateException("Invoice đã được thanh toán; hãy dùng idempotency key của giao dịch gốc để retry");
        BigDecimal total = payableInvoiceTotal(invoice, invoiceBills);
        if (total.compareTo(r.amount()) != 0)
            throw new IllegalArgumentException("Số tiền phải khớp chính xác tổng Invoice: " + total.toPlainString());
        boolean invoicePayer = r.payerResidentId().equals(invoice.getPayerResidentId());
        if (!invoicePayer && invoice.getHouseholdId() != null && !memberships.existsCurrentMembership(
                invoice.getHouseholdId(), r.payerResidentId(), payerDate))
            throw new IllegalArgumentException("Người nộp phải thuộc hộ trên hóa đơn vào ngày nộp.");
        invoice.setPayerResidentId(r.payerResidentId());
        residents.findById(r.payerResidentId()).ifPresent(resident -> invoice.setResidentNameSnapshot(resident.getFullName()));
        invoice.setStatus(InvoiceStatus.PAID);
        invoiceBills.forEach(b -> b.setStatus(BillStatus.PAID));
        return null;
    }

    static BigDecimal payableInvoiceTotal(Invoice invoice, List<Bill> invoiceBills) {
        if (invoice.getStatus() != InvoiceStatus.ISSUED || invoiceBills.isEmpty())
            throw new IllegalStateException("Invoice chưa ISSUED hoặc không có bill");
        BigDecimal total = BigDecimal.ZERO;
        for (Bill bill : invoiceBills) {
            if (bill.getStatus() != BillStatus.UNPAID || bill.getObligation() != FeeObligation.MANDATORY)
                throw new IllegalStateException("Invoice có bill không hợp lệ hoặc đã thanh toán");
            total = total.add(amountOf(bill));
        }
        if (total.compareTo(invoice.getTotalAmount()) != 0)
            throw new IllegalArgumentException("Số tiền phải khớp chính xác tổng Invoice: " + total.toPlainString());
        return total;
    }

    private Payment recordVoluntaryBill(RecordPaymentRequest r, LocalDate payerDate) {
        Bill bill = bills.findLockedById(r.billId()).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy bill"));
        Payment retry = lockedRetry(r);
        if (retry != null) return retry;
        if (bill.getObligation() != FeeObligation.VOLUNTARY || bill.getBillingInvoiceId() != null)
            throw new IllegalStateException("Chỉ bill tự nguyện độc lập được thanh toán trực tiếp");
        boolean payable = canRecordVoluntaryBill(bill);
        if (bill.getCalculationBasis() == CalculationBasis.OPEN_CONTRIBUTION) {
            if (!payable) {
                throw new IllegalStateException("Khoản đóng góp không ở trạng thái nhận thanh toán.");
            }
            if (bill.getHouseholdId() == null || !memberships.existsCurrentMembership(
                    bill.getHouseholdId(), r.payerResidentId(), payerDate)) {
                throw new IllegalArgumentException("Người nộp phải thuộc hộ tham gia vào ngày nộp.");
            }
        } else if (!payable || amountOf(bill).compareTo(r.amount()) != 0) {
            throw new IllegalArgumentException("Bill cũ phải chưa thanh toán và số tiền phải khớp chính xác.");
        }
        bill.setStatus(BillStatus.PAID);
        return null;
    }

    static boolean canRecordVoluntaryBill(Bill bill) {
        if (bill.getObligation() != FeeObligation.VOLUNTARY || bill.getBillingInvoiceId() != null) return false;
        if (bill.getCalculationBasis() == CalculationBasis.OPEN_CONTRIBUTION) {
            return bill.getAmountDue() == null
                    && (bill.getStatus() == BillStatus.UNPAID || bill.getStatus() == BillStatus.PAID);
        }
        return bill.getStatus() == BillStatus.UNPAID;
    }

    @Transactional(readOnly = true)
    public List<PayerOption> voluntaryPayers(long billId, LocalDate paidOn) {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        validatePaidOn(paidOn, today);
        Bill bill = bills.findById(billId).orElseThrow(() -> new IllegalArgumentException("Không tìm thấy khoản thu."));
        if (!canRecordVoluntaryBill(bill)) {
            throw new IllegalStateException("Khoản thu không đủ điều kiện ghi nhận thanh toán trực tiếp.");
        }
        long systemId = systemResident.idOrZero();
        if (bill.getCalculationBasis() == CalculationBasis.OPEN_CONTRIBUTION) {
            if (bill.getHouseholdId() == null) return List.of();
            return memberships.findCurrentResidentsByHouseholdId(bill.getHouseholdId(), paidOn == null ? today : paidOn)
                    .stream().filter(resident -> resident.getId() != systemId)
                    .map(resident -> new PayerOption(resident.getId(), resident.getFullName(), resident.getEmail(), false))
                    .toList();
        }
        // Legacy direct payments accept any existing resident.
        return residents.findAllByOrderByFullNameAscIdAsc().stream().filter(resident -> resident.getId() != systemId)
                .map(resident -> new PayerOption(resident.getId(), resident.getFullName(), resident.getEmail(), false))
                .toList();
    }

    private static void validatePaidOn(LocalDate paidOn, LocalDate today) {
        if (paidOn != null && (paidOn.getYear() < 1000 || paidOn.isAfter(today))) {
            throw new IllegalArgumentException("Ngày nộp phải hợp lệ và không được sau ngày hiện tại tại Việt Nam.");
        }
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
        return Objects.equals(p.getBillId(), r.billId()) && Objects.equals(p.getInvoiceId(), r.invoiceId())
                && Objects.equals(p.getPayerResidentId(), r.payerResidentId()) && p.getAmount().compareTo(r.amount()) == 0
                && p.getMethod() == r.method() && p.getPaymentChannel() == r.channel()
                && Objects.equals(p.getExternalReference(), blankToNull(r.externalReference()))
                && Objects.equals(p.getNote(), blankToNull(r.note()))
                && (r.paidOn() == null || (p.getPaidAt() != null && r.paidOn().equals(p.getPaidAt().toLocalDate())));
    }
    private Payment lockedRetry(RecordPaymentRequest r) {
        Payment old = payments.findLockedByIdempotencyKey(r.idempotencyKey()).orElse(null);
        if (old == null) return null;
        if (matches(old, r)) return old;
        throw new IllegalStateException("Idempotency key đã được dùng cho giao dịch khác");
    }
    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}

package com.example.demo.service;

import com.example.demo.dto.InvoiceDtos.BillItem;
import com.example.demo.dto.InvoiceDtos.AdminBillView;
import com.example.demo.dto.InvoiceDtos.CreateRequest;
import com.example.demo.dto.InvoiceDtos.InvoiceView;
import com.example.demo.dto.InvoiceDtos.BillCancellation;
import com.example.demo.entity.*;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InvoiceService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private final InvoiceRepository invoices;
    private final BillRepository bills;
    private final HouseholdRepository households;
    private final ApartmentRepository apartments;
    private final FeeCampaignRepository campaigns;
    private final NotificationService notificationService;
    private final CancelledInvoiceLines cancelledLines;
    private final PaymentRepository payments;

    public InvoiceService(InvoiceRepository invoices, BillRepository bills, HouseholdRepository households,
                          ApartmentRepository apartments, FeeCampaignRepository campaigns,
                          NotificationService notificationService, CancelledInvoiceLines cancelledLines,
                          PaymentRepository payments) {
        this.invoices = invoices;
        this.bills = bills;
        this.households = households;
        this.apartments = apartments;
        this.campaigns = campaigns;
        this.notificationService = notificationService;
        this.cancelledLines = cancelledLines;
        this.payments = payments;
    }

    @Transactional(readOnly = true)
    public List<BillItem> listBills(YearMonth month, Long householdId, Long apartmentId,
                                    String feeTypeCode, BillStatus status) {
        LocalDate billingMonth = month == null ? null : month.atDay(1);
        return billViews(bills.filterBillingBills(billingMonth, householdId, apartmentId,
                blankToNull(feeTypeCode), status));
    }

    @Transactional(readOnly = true)
    public List<AdminBillView> listAdminBills(YearMonth month, Long householdId, String apartmentNumber,
                                              String feeTypeCode, BillStatus status) {
        LocalDate billingMonth = month == null ? null : month.atDay(1);
        List<Bill> rows = bills.searchAdminBills(billingMonth, householdId, blankToNull(apartmentNumber),
                blankToNull(feeTypeCode), status);
        Map<Long, FeeCampaign> campaignById = campaigns.findAllById(rows.stream().map(Bill::getCampaignId)
                .filter(Objects::nonNull).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(FeeCampaign::getId, c -> c));
        Map<Long, Household> householdById = households.findAllById(rows.stream().map(Bill::getHouseholdId)
                .filter(Objects::nonNull).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Household::getId, h -> h));
        return rows.stream().map(b -> {
            FeeCampaign campaign = campaignById.get(b.getCampaignId());
            Household household = householdById.get(b.getHouseholdId());
            return new AdminBillView(b.getId(), b.getHouseholdId(),
                    household == null ? null : household.getHouseholdCode(), b.getApartmentNumber(),
                    b.getCampaignId(), campaign == null ? null : campaign.getCampaignCode(),
                    campaign == null ? null : campaign.getFeeTypeCode(),
                    campaign == null || campaign.getBillingMonth() == null ? null : YearMonth.from(campaign.getBillingMonth()).toString(),
                    b.getAmountDue(), b.getStatus(), b.getBillingInvoiceId(), b.getDescription(), b.getDueDate(),
                    PaymentLedgerService.canRecordVoluntaryBill(b), canCancel(b), b.getCancelledAt(),
                    b.getCancelledByUserId(), b.getCancellationReason());
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<BillItem> availableBills(long householdId, YearMonth month) {
        if (!households.existsById(householdId)) throw notFound("Không tìm thấy hộ gia đình.");
        return billViews(bills.findAvailableMandatory(householdId, month == null ? null : month.atDay(1)));
    }

    @Transactional(readOnly = true)
    public List<InvoiceView> list(Long householdId, Long apartmentId, InvoiceStatus status,
                                  YearMonth month, String q) {
        return invoices.search(householdId, apartmentId, status == null ? null : status.name(), month == null ? null : month.atDay(1),
                blankToNull(q)).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public InvoiceView get(long id) {
        return view(invoices.findById(id).orElseThrow(() -> notFound("Không tìm thấy hóa đơn.")));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InvoiceView create(CreateRequest request) {
        return savePrepared(prepareCreate(request));
    }

    public record BulkInvoicePreview(Long householdId, Long apartmentId, BigDecimal total, List<BillItem> bills) {}

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<BulkInvoicePreview> createMany(List<CreateRequest> requests, boolean preview, boolean issue) {
        var prepared = BulkRows.prepare(requests, this::prepareCreate);
        var summaries = prepared.stream().map(plan -> {
            if (plan.replay() != null) {
                var replay = plan.replay();
                return new BulkInvoicePreview(replay.householdId(), replay.apartmentId(),
                        new BigDecimal(replay.totalAmount()), replay.bills());
            }
            var invoice = plan.invoice();
            return new BulkInvoicePreview(invoice.getHouseholdId(), invoice.getApartmentId(),
                    invoice.getTotalAmount(), billViews(plan.selected()));
        }).toList();
        if (issue && summaries.stream().anyMatch(item -> item.total().signum() <= 0))
            throw badRequest("Chỉ phát hành hóa đơn có tổng tiền lớn hơn 0 đồng.");
        if (!preview) BulkRows.persist(prepared, plan -> {
            var invoice = savePrepared(plan);
            return issue && invoice.status() == InvoiceStatus.DRAFT
                    ? transition(invoice.id(), InvoiceStatus.ISSUED) : invoice;
        });
        return summaries;
    }

    private record InvoicePlan(Invoice invoice, List<Bill> selected, InvoiceView replay) {}

    private InvoicePlan prepareCreate(CreateRequest request) {
        String invoiceNumber = invoiceNumber(request.idempotencyKey());
        String description = blankToNull(request.description());
        List<Long> requestedIds = request.billIds().stream().distinct().sorted().toList();
        if (requestedIds.size() != request.billIds().size()) throw badRequest("Danh sách khoản thu bị trùng.");

        Household household = households.lockInvoiceHousehold(request.householdId())
                .orElseThrow(() -> notFound("Không tìm thấy hộ gia đình."));
        if (!Objects.equals(household.getApartmentId(), request.apartmentId()))
            throw badRequest("Hộ gia đình không thuộc căn hộ đã chọn.");

        Optional<Invoice> prior = invoices.findByInvoiceNumber(invoiceNumber);
        if (prior.isPresent()) {
            Invoice old = prior.get();
            List<Long> oldIds = old.getStatus() == InvoiceStatus.CANCELLED ? cancelledLines.billIds(old.getId())
                    : bills.findByBillingInvoiceIdOrderById(old.getId()).stream().map(Bill::getId).toList();
            if (!Objects.equals(old.getHouseholdId(), request.householdId())
                    || !Objects.equals(old.getApartmentId(), request.apartmentId()) || !oldIds.equals(requestedIds)
                    || !Objects.equals(blankToNull(old.getDescription()), description)
                    || !Objects.equals(old.getDueDate(), request.dueDate()))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Mã yêu cầu đã được dùng cho hóa đơn có nội dung khác.");
            return new InvoicePlan(null, List.of(), view(old));
        }

        Apartment apartment = apartments.findById(request.apartmentId())
                .orElseThrow(() -> notFound("Không tìm thấy căn hộ."));

        // Lock every selected bill in a stable order before validating or assigning any of them.
        List<Bill> selected = bills.lockByIdsAscending(requestedIds);
        if (selected.size() != requestedIds.size()) throw badRequest("Một hoặc nhiều khoản thu không tồn tại.");
        BigDecimal total = BigDecimal.ZERO;
        for (Bill bill : selected) {
            if (!Objects.equals(bill.getHouseholdId(), household.getId())
                    || !Objects.equals(apartment.getApartmentNumber(), bill.getApartmentNumber()))
                throw badRequest("Tất cả khoản thu phải thuộc cùng hộ và căn hộ với hóa đơn.");
            if (bill.getBillingInvoiceId() != null || bill.getInvoiceId() != null)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Khoản thu đã được gắn với hóa đơn.");
            if (bill.getObligation() != FeeObligation.MANDATORY || bill.getAmountDue() == null)
                throw badRequest("Chỉ được chọn khoản thu bắt buộc đã xác định số tiền.");
            if (bill.getStatus() != BillStatus.UNPAID)
                throw badRequest("Chỉ được lập hóa đơn từ khoản thu chưa thanh toán.");
            total = total.add(bill.getAmountDue());
        }

        Invoice invoice = new Invoice();
        if (total.compareTo(new BigDecimal("999999999999999")) > 0) {
            throw badRequest("Tổng tiền hóa đơn vượt giới hạn 15 chữ số.");
        }
        invoice.setInvoiceNumber(invoiceNumber);
        invoice.setHouseholdId(household.getId());
        invoice.setApartmentId(apartment.getId());
        invoice.setTotalAmount(total);
        invoice.setDescription(description);
        invoice.setDueDate(request.dueDate());
        invoice.setCreatedAt(LocalDateTime.now());
        invoice.setStatus(InvoiceStatus.DRAFT);
        return new InvoicePlan(invoice, selected, null);
    }

    private InvoiceView savePrepared(InvoicePlan plan) {
        if (plan.replay() != null) return plan.replay();
        var invoice = plan.invoice();
        var selected = plan.selected();
        invoices.saveAndFlush(invoice);
        for (Bill bill : selected) bill.setBillingInvoiceId(invoice.getId());
        bills.saveAllAndFlush(selected);
        return view(invoice);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InvoiceView transition(long id, InvoiceStatus target) {
        Invoice invoice = invoices.findLockedById(id).orElseThrow(() -> notFound("Không tìm thấy hóa đơn."));
        InvoiceStatus previous = invoice.getStatus();
        if (target == InvoiceStatus.CANCELLED && previous == InvoiceStatus.CANCELLED) {
            return view(invoice);
        }
        List<Bill> children = bills.findLockedByBillingInvoiceIdOrderById(invoice.getId());
        if (target == InvoiceStatus.PAID)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hóa đơn chỉ được đánh dấu đã thanh toán khi ghi nhận giao dịch.");
        if (target == InvoiceStatus.ISSUED) {
            if (invoice.getStatus() != InvoiceStatus.DRAFT || children.isEmpty())
                throw badRequest("Chỉ phát hành hóa đơn nháp có khoản thu.");
            BigDecimal total = BigDecimal.ZERO;
            for (Bill bill : children) {
                if (bill.getObligation() != FeeObligation.MANDATORY || bill.getAmountDue() == null
                        || !Objects.equals(bill.getHouseholdId(), invoice.getHouseholdId())
                        || bill.getBillingInvoiceId() == null || bill.getStatus() != BillStatus.UNPAID)
                    throw badRequest("Chi tiết hóa đơn không còn hợp lệ để phát hành.");
                total = total.add(bill.getAmountDue());
            }
            if (total.compareTo(invoice.getTotalAmount()) != 0 || total.signum() <= 0)
                throw badRequest("Tổng tiền không khớp với khoản thu.");
        } else if (target == InvoiceStatus.CANCELLED) {
            if (invoice.getStatus() != InvoiceStatus.DRAFT && invoice.getStatus() != InvoiceStatus.ISSUED)
                throw badRequest("Không thể hủy hóa đơn ở trạng thái hiện tại.");
            if (payments.existsByInvoiceId(id) || children.stream().anyMatch(b -> b.getStatus() != BillStatus.UNPAID)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Hóa đơn đã có giao dịch hoặc khoản thu đã được xử lý.");
            }
            cancelledLines.capture(id);
            children.forEach(bill -> bill.setBillingInvoiceId(null));
        } else {
            throw badRequest("Chuyển trạng thái không hợp lệ.");
        }
        invoice.setStatus(target);
        invoices.save(invoice);
        if (target == InvoiceStatus.ISSUED && notificationService != null) {
            String apartmentNumber = apartments.findById(invoice.getApartmentId())
                    .map(Apartment::getApartmentNumber)
                    .orElse(null);
            notificationService.notifyInvoiceIssued(invoice, apartmentNumber);
        }
        if (target == InvoiceStatus.CANCELLED && previous == InvoiceStatus.ISSUED && notificationService != null) {
            notificationService.notifyInvoiceCancelled(invoice);
        }
        return view(invoice);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BillCancellation cancelBill(long id, String reason, long actorId) {
        String normalized = blankToNull(reason);
        if (normalized == null || normalized.length() > 500) throw badRequest("Cần lý do hủy, tối đa 500 ký tự.");
        Bill bill = bills.findLockedById(id).orElseThrow(() -> notFound("Không tìm thấy khoản thu."));
        if (bill.getStatus() == BillStatus.CANCELLED) {
            if (!Objects.equals(normalized, bill.getCancellationReason())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Khoản thu đã được hủy với lý do khác.");
            }
            return cancellationView(bill);
        }
        if (!canCancel(bill) || payments.existsByBillId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Chỉ được hủy khoản thu chưa thanh toán, không còn thuộc hóa đơn và chưa có giao dịch.");
        }
        bill.setStatus(BillStatus.CANCELLED);
        bill.setCancelledAt(LocalDateTime.now(BUSINESS_ZONE).truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        bill.setCancelledByUserId(actorId);
        bill.setCancellationReason(normalized);
        bills.saveAndFlush(bill);
        notificationService.notifyBillCancelled(bill);
        return cancellationView(bill);
    }

    private static boolean canCancel(Bill bill) {
        return bill.getCampaignId() != null && bill.getHouseholdId() != null && bill.getStatus() == BillStatus.UNPAID
                && bill.getBillingInvoiceId() == null && bill.getInvoiceId() == null;
    }

    private static BillCancellation cancellationView(Bill bill) {
        return new BillCancellation(bill.getId(), bill.getStatus(), bill.getCancelledByUserId(),
                bill.getCancelledAt(), bill.getCancellationReason());
    }

    private InvoiceView view(Invoice invoice) {
        Household household = households.findById(invoice.getHouseholdId()).orElse(null);
        Apartment apartment = apartments.findById(invoice.getApartmentId()).orElse(null);
        return new InvoiceView(invoice.getId(), invoice.getInvoiceNumber(), invoice.getHouseholdId(),
                household == null ? null : household.getHouseholdCode(), invoice.getApartmentId(),
                apartment == null ? null : apartment.getApartmentNumber(), invoice.getStatus(),
                invoice.getTotalAmount().toPlainString(), invoice.getPayerResidentId(), invoice.getResidentNameSnapshot(),
                invoice.getDescription(), invoice.getCreatedAt(), invoice.getDueDate(),
                invoice.getStatus() == InvoiceStatus.CANCELLED ? cancelledLines.adminView(invoice.getId())
                        : billViews(bills.findByBillingInvoiceIdOrderById(invoice.getId())),
                InvoiceTransferReference.forInvoice(invoice.getId()));
    }

    private List<BillItem> billViews(List<Bill> rows) {
        Map<Long, FeeCampaign> byId = campaigns.findAllById(rows.stream().map(Bill::getCampaignId)
                .filter(Objects::nonNull).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(FeeCampaign::getId, c -> c));
        return rows.stream().map(b -> {
            FeeCampaign campaign = byId.get(b.getCampaignId());
            return new BillItem(b.getId(), b.getApartmentNumber(), b.getBillType().name(), b.getDescription(),
                    b.getDueDate(), b.getStatus(), b.getAmountDue() == null ? null : b.getAmountDue().toPlainString(), campaign == null ? null : campaign.getFeeTypeCode(),
                    campaign == null ? null : campaign.getBillingMonth());
        }).toList();
    }

    private static String invoiceNumber(String key) {
        if (key == null || key.isBlank() || key.length() > 128) throw badRequest("idempotencyKey không hợp lệ.");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.trim().getBytes(StandardCharsets.UTF_8));
            return "INV-" + HexFormat.of().formatHex(digest, 0, 24);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static ResponseStatusException badRequest(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private static ResponseStatusException notFound(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
}

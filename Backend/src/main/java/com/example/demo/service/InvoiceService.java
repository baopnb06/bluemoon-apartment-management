package com.example.demo.service;

import com.example.demo.dto.InvoiceDtos.BillItem;
import com.example.demo.dto.InvoiceDtos.AdminBillView;
import com.example.demo.dto.InvoiceDtos.CreateRequest;
import com.example.demo.dto.InvoiceDtos.InvoiceView;
import com.example.demo.entity.*;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InvoiceService {
    private final InvoiceRepository invoices;
    private final BillRepository bills;
    private final HouseholdRepository households;
    private final ApartmentRepository apartments;
    private final FeeCampaignRepository campaigns;
    private final NotificationService notificationService;

    public InvoiceService(InvoiceRepository invoices, BillRepository bills, HouseholdRepository households,
                          ApartmentRepository apartments, FeeCampaignRepository campaigns,
                          NotificationService notificationService) {
        this.invoices = invoices;
        this.bills = bills;
        this.households = households;
        this.apartments = apartments;
        this.campaigns = campaigns;
        this.notificationService = notificationService;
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
                    PaymentLedgerService.canRecordVoluntaryBill(b));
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
        return invoices.search(householdId, apartmentId, status, month == null ? null : month.atDay(1),
                blankToNull(q)).stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public InvoiceView get(long id) {
        return view(invoices.findById(id).orElseThrow(() -> notFound("Không tìm thấy hóa đơn.")));
    }

    @Transactional
    public InvoiceView create(CreateRequest request) {
        String invoiceNumber = invoiceNumber(request.idempotencyKey());
        List<Long> requestedIds = request.billIds().stream().distinct().sorted().toList();
        if (requestedIds.size() != request.billIds().size()) throw badRequest("Danh sách khoản thu bị trùng.");

        Household household = households.lockInvoiceHousehold(request.householdId())
                .orElseThrow(() -> notFound("Không tìm thấy hộ gia đình."));
        if (!Objects.equals(household.getApartmentId(), request.apartmentId()))
            throw badRequest("Hộ gia đình không thuộc căn hộ đã chọn.");

        Optional<Invoice> prior = invoices.findByInvoiceNumber(invoiceNumber);
        if (prior.isPresent()) {
            Invoice old = prior.get();
            List<Long> oldIds = bills.findByBillingInvoiceIdOrderById(old.getId()).stream().map(Bill::getId).toList();
            if (!Objects.equals(old.getHouseholdId(), request.householdId())
                    || !Objects.equals(old.getApartmentId(), request.apartmentId()) || !oldIds.equals(requestedIds))
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Idempotency key đã được dùng cho yêu cầu khác.");
            return view(old);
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
            if (bill.getBillingInvoiceId() != null)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Khoản thu đã được gắn với hóa đơn.");
            if (bill.getObligation() != FeeObligation.MANDATORY || bill.getAmountDue() == null)
                throw badRequest("Chỉ được chọn khoản thu bắt buộc có amount_due.");
            if (bill.getStatus() != BillStatus.UNPAID)
                throw badRequest("Chỉ được lập hóa đơn từ khoản thu chưa thanh toán.");
            total = total.add(bill.getAmountDue());
        }

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(invoiceNumber);
        invoice.setHouseholdId(household.getId());
        invoice.setApartmentId(apartment.getId());
        invoice.setTotalAmount(total);
        invoice.setDescription(request.description());
        invoice.setDueDate(request.dueDate());
        invoice.setCreatedAt(LocalDateTime.now());
        invoice.setStatus(InvoiceStatus.DRAFT);
        invoices.saveAndFlush(invoice);
        for (Bill bill : selected) bill.setBillingInvoiceId(invoice.getId());
        bills.saveAllAndFlush(selected);
        return view(invoice);
    }

    @Transactional
    public InvoiceView transition(long id, InvoiceStatus target) {
        Invoice invoice = invoices.findById(id).orElseThrow(() -> notFound("Không tìm thấy hóa đơn."));
        List<Bill> children = bills.findByBillingInvoiceIdOrderById(invoice.getId());
        if (target == InvoiceStatus.PAID)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chỉ Payment Service được chuyển hóa đơn sang PAID.");
        if (target == InvoiceStatus.ISSUED) {
            if (invoice.getStatus() != InvoiceStatus.DRAFT || children.isEmpty())
                throw badRequest("Chỉ phát hành hóa đơn DRAFT có khoản thu.");
            BigDecimal total = BigDecimal.ZERO;
            for (Bill bill : children) {
                if (bill.getObligation() != FeeObligation.MANDATORY || bill.getAmountDue() == null
                        || !Objects.equals(bill.getHouseholdId(), invoice.getHouseholdId())
                        || bill.getBillingInvoiceId() == null || bill.getStatus() == BillStatus.PAID)
                    throw badRequest("Chi tiết hóa đơn không còn hợp lệ để phát hành.");
                total = total.add(bill.getAmountDue());
            }
            if (total.compareTo(invoice.getTotalAmount()) != 0 || total.signum() <= 0)
                throw badRequest("Tổng tiền không khớp với khoản thu.");
        } else if (target == InvoiceStatus.CANCELLED) {
            if (invoice.getStatus() != InvoiceStatus.DRAFT && invoice.getStatus() != InvoiceStatus.ISSUED)
                throw badRequest("Không thể hủy hóa đơn ở trạng thái hiện tại.");
            // Keep billing_invoice_id: the cancelled invoice remains an auditable historical grouping.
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
        return view(invoice);
    }

    private InvoiceView view(Invoice invoice) {
        Household household = households.findById(invoice.getHouseholdId()).orElse(null);
        Apartment apartment = apartments.findById(invoice.getApartmentId()).orElse(null);
        return new InvoiceView(invoice.getId(), invoice.getInvoiceNumber(), invoice.getHouseholdId(),
                household == null ? null : household.getHouseholdCode(), invoice.getApartmentId(),
                apartment == null ? null : apartment.getApartmentNumber(), invoice.getStatus(),
                invoice.getTotalAmount().toPlainString(), invoice.getPayerResidentId(), invoice.getResidentNameSnapshot(),
                invoice.getDescription(), invoice.getCreatedAt(), invoice.getDueDate(),
                billViews(bills.findByBillingInvoiceIdOrderById(invoice.getId())),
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

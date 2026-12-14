package com.example.demo.service;

import com.example.demo.dto.ResidentBillingDtos.HouseholdScope;
import com.example.demo.dto.ResidentBillingDtos.NotificationItem;
import com.example.demo.dto.ResidentBillingDtos.PortalOverview;
import com.example.demo.dto.ResidentBillingDtos.ResidentBillView;
import com.example.demo.dto.ResidentBillingDtos.ResidentInvoiceView;
import com.example.demo.dto.ResidentBillingDtos.ResidentPaymentView;
import com.example.demo.dto.ResidentBillingDtos.VoluntaryCampaignView;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.FeeType;
import com.example.demo.entity.Household;
import com.example.demo.entity.Invoice;
import com.example.demo.entity.Notification;
import com.example.demo.entity.Payment;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.CancelledInvoiceLines;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.InvoiceRepository;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.security.AccountPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ResidentBillingService {
    private final ResidentAccountAccess access;
    private final BillRepository bills;
    private final InvoiceRepository invoices;
    private final PaymentRepository payments;
    private final FeeCampaignRepository campaigns;
    private final FeeTypeRepository feeTypes;
    private final HouseholdRepository households;
    private final ApartmentRepository apartments;
    private final NotificationService notificationService;
    private final CancelledInvoiceLines cancelledLines;

    public ResidentBillingService(
            ResidentAccountAccess access,
            BillRepository bills,
            InvoiceRepository invoices,
            PaymentRepository payments,
            FeeCampaignRepository campaigns,
            FeeTypeRepository feeTypes,
            HouseholdRepository households,
            ApartmentRepository apartments,
            NotificationService notificationService, CancelledInvoiceLines cancelledLines
    ) {
        this.access = access;
        this.bills = bills;
        this.invoices = invoices;
        this.payments = payments;
        this.campaigns = campaigns;
        this.feeTypes = feeTypes;
        this.households = households;
        this.apartments = apartments;
        this.notificationService = notificationService;
        this.cancelledLines = cancelledLines;
    }

    @Transactional(readOnly = true)
    public PortalOverview overview(AccountPrincipal principal, Long filterHouseholdId) {
        ResidentContext context = resolveResidentContext(principal);
        List<HouseholdScope> scopes = context.currentAccess().stream()
                .map(item -> new HouseholdScope(item.getHouseholdId(), item.getApartmentNumber()))
                .toList();

        Set<Long> allowedHouseholdIds = validateRequestedHouseholdFilter(context, filterHouseholdId);
        List<ResidentBillView> billViews = loadBills(context, allowedHouseholdIds);
        List<ResidentInvoiceView> invoiceViews = loadInvoices(allowedHouseholdIds);
        List<ResidentPaymentView> paymentViews = loadPayments(context.residentId(), allowedHouseholdIds);
        List<VoluntaryCampaignView> voluntaryViews = allowedHouseholdIds.isEmpty() ? List.of() : campaigns
                .findByObligationAndStatusOrderByBillingMonthDescIdDesc(FeeObligation.VOLUNTARY, FeeCampaignStatus.OPEN)
                .stream()
                .map(ResidentBillingService::toVoluntaryView)
                .toList();

        List<Notification> notificationRows = notificationService.listForResident(context.residentId());
        List<NotificationItem> notificationItems = notificationRows.stream()
                .map(ResidentBillingService::toNotificationItem)
                .toList();
        int unreadCount = (int) notificationRows.stream().filter(n -> !n.isRead()).count();

        return new PortalOverview(
                scopes,
                billViews,
                invoiceViews,
                paymentViews,
                voluntaryViews,
                notificationItems,
                unreadCount
        );
    }

    @Transactional(readOnly = true)
    public List<ResidentBillView> listBills(AccountPrincipal principal, Long filterHouseholdId) {
        ResidentContext context = resolveResidentContext(principal);
        Set<Long> allowedHouseholdIds = validateRequestedHouseholdFilter(context, filterHouseholdId);
        return loadBills(context, allowedHouseholdIds);
    }

    @Transactional(readOnly = true)
    public ResidentBillView getBill(AccountPrincipal principal, long billId) {
        ResidentContext context = resolveResidentContext(principal);
        Bill bill = bills.findById(billId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy khoản thu."));
        if (!context.residence().canSeeBill(bill.getApartmentNumber(), bill.getHouseholdId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem khoản thu này.");
        }
        return toBillViews(List.of(bill)).get(0);
    }

    @Transactional(readOnly = true)
    public List<ResidentInvoiceView> listInvoices(AccountPrincipal principal, Long filterHouseholdId) {
        ResidentContext context = resolveResidentContext(principal);
        Set<Long> allowedHouseholdIds = validateRequestedHouseholdFilter(context, filterHouseholdId);
        return loadInvoices(allowedHouseholdIds);
    }

    @Transactional(readOnly = true)
    public ResidentInvoiceView getInvoice(AccountPrincipal principal, long invoiceId) {
        Invoice invoice = requireOwnedInvoice(principal, invoiceId);
        if (invoice.getStatus() == InvoiceStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Hóa đơn chưa được phát hành.");
        }
        return invoiceView(invoice);
    }

    ResidentInvoiceView invoiceView(Invoice invoice) {
        return toInvoiceViews(List.of(invoice)).get(0);
    }

    String requireOwnedHousehold(AccountPrincipal principal, long householdId) {
        return resolveResidentContext(principal).currentAccess().stream()
                .filter(item -> Objects.equals(item.getHouseholdId(), householdId))
                .findFirst().map(MembershipRepository.ResidenceAccess::getApartmentNumber)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập hộ gia đình này."));
    }

    Invoice requireOwnedInvoice(AccountPrincipal principal, long invoiceId) {
        ResidentContext context = resolveResidentContext(principal);
        Invoice invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hóa đơn."));
        if (!context.householdIds().contains(invoice.getHouseholdId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem hóa đơn này.");
        }
        return invoice;
    }

    @Transactional(readOnly = true)
    public List<ResidentPaymentView> listPayments(AccountPrincipal principal, Long filterHouseholdId) {
        ResidentContext context = resolveResidentContext(principal);
        Set<Long> allowedHouseholdIds = validateRequestedHouseholdFilter(context, filterHouseholdId);
        return loadPayments(context.residentId(), allowedHouseholdIds);
    }

    @Transactional(readOnly = true)
    public ResidentPaymentView getPayment(AccountPrincipal principal, long paymentId) {
        ResidentContext context = resolveResidentContext(principal);
        Payment payment = payments.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy giao dịch thanh toán."));

        boolean ownPayment = Objects.equals(payment.getPayerResidentId(), context.residentId());
        boolean householdInvoicePayment = false;
        if (!ownPayment && payment.getInvoiceId() != null && !context.householdIds().isEmpty()) {
            Invoice invoice = invoices.findById(payment.getInvoiceId()).orElse(null);
            householdInvoicePayment = invoice != null && context.householdIds().contains(invoice.getHouseholdId());
        }
        if (!ownPayment && !householdInvoicePayment) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem giao dịch này.");
        }
        return toPaymentView(payment);
    }

    public static NotificationItem toNotificationItem(Notification n) {
        return new NotificationItem(
                n.getId(),
                n.getTitle(),
                n.getMessage(),
                n.getLinkHeader(),
                n.getLinkAPI(),
                n.isRead(),
                n.getCreatedAt(),
                n.getReadAt(),
                n.getBillId(),
                n.getCampaignId(),
                n.getDeliveryStatus()
        );
    }

    private ResidentContext resolveResidentContext(AccountPrincipal principal) {
        if (principal == null || !principal.active()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Tài khoản chưa được xác thực hoặc đã bị vô hiệu.");
        }
        if (principal.residentId() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản không gắn hồ sơ cư dân.");
        }
        ResidentAccountAccess.Residence residence = access.scope(principal);
        if (residence.profile() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Không tìm thấy hồ sơ cư dân hợp lệ.");
        }
        Set<Long> householdIds = residence.current().stream()
                .map(MembershipRepository.ResidenceAccess::getHouseholdId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return new ResidentContext(principal.residentId(), residence, residence.current(), householdIds);
    }

    private Set<Long> validateRequestedHouseholdFilter(ResidentContext context, Long filterHouseholdId) {
        if (filterHouseholdId == null) {
            return context.householdIds();
        }
        if (!context.householdIds().contains(filterHouseholdId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập hộ gia đình này.");
        }
        return Set.of(filterHouseholdId);
    }

    private List<ResidentBillView> loadBills(ResidentContext context, Set<Long> householdIds) {
        List<Bill> rows;
        if (context.residence().hasMemberships()) {
            if (householdIds.isEmpty()) {
                return List.of();
            }
            rows = bills.findByHouseholdIdInOrderByIdDesc(householdIds);
        } else {
            Set<String> apartmentNumbers = context.residence().apartmentNumbers();
            if (apartmentNumbers.isEmpty()) {
                return List.of();
            }
            rows = bills.findByApartmentNumberInAndCampaignIdIsNullOrderByIdDesc(apartmentNumbers).stream()
                    .filter(bill -> context.residence().canSeeBill(bill.getApartmentNumber(), bill.getHouseholdId()))
                    .toList();
        }
        return toBillViews(rows);
    }

    private List<ResidentInvoiceView> loadInvoices(Set<Long> householdIds) {
        if (householdIds.isEmpty()) {
            return List.of();
        }
        List<Invoice> rows = invoices.findByHouseholdIdInOrderByCreatedAtDescIdDesc(householdIds).stream()
                .filter(invoice -> invoice.getStatus() != InvoiceStatus.DRAFT)
                .toList();
        return toInvoiceViews(rows);
    }

    private List<ResidentPaymentView> loadPayments(Long residentId, Set<Long> householdIds) {
        Map<Long, Payment> merged = new LinkedHashMap<>();
        if (!householdIds.isEmpty()) {
            List<Long> invoiceIds = invoices.findByHouseholdIdInOrderByCreatedAtDescIdDesc(householdIds).stream()
                    .map(Invoice::getId)
                    .toList();
            if (!invoiceIds.isEmpty()) {
                for (Payment p : payments.findByInvoiceIdInOrderByPaidAtDescIdDesc(invoiceIds)) {
                    merged.put(p.getId(), p);
                }
            }
        }
        for (Payment p : payments.findByPayerResidentIdOrderByPaidAtDescIdDesc(residentId)) {
            merged.putIfAbsent(p.getId(), p);
        }
        return merged.values().stream()
                .sorted(Comparator.comparing(Payment::getRecordedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(Payment::getId, Comparator.reverseOrder()))
                .map(ResidentBillingService::toPaymentView)
                .toList();
    }

    private List<ResidentBillView> toBillViews(List<Bill> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<Long> campaignIds = rows.stream()
                .map(Bill::getCampaignId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, FeeCampaign> campaignById = campaignIds.isEmpty()
                ? Map.of()
                : campaigns.findAllById(campaignIds).stream()
                        .collect(Collectors.toMap(FeeCampaign::getId, Function.identity()));

        Set<String> typeCodes = campaignById.values().stream()
                .map(FeeCampaign::getFeeTypeCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<String, FeeType> feeTypeByCode = typeCodes.isEmpty()
                ? Map.of()
                : feeTypes.findAllById(typeCodes).stream()
                        .collect(Collectors.toMap(FeeType::getCode, Function.identity()));

        List<ResidentBillView> views = new ArrayList<>(rows.size());
        for (Bill bill : rows) {
            FeeCampaign campaign = bill.getCampaignId() == null ? null : campaignById.get(bill.getCampaignId());
            String feeTypeCode = campaign != null ? campaign.getFeeTypeCode()
                    : (bill.getBillType() != null ? bill.getBillType().name() : null);
            FeeType feeType = feeTypeCode != null ? feeTypeByCode.get(feeTypeCode) : null;
            BigDecimal amountDue = bill.getAmountDue() != null
                    ? bill.getAmountDue()
                    : (bill.getAmount() != null ? BigDecimal.valueOf(bill.getAmount()).setScale(0) : null);

            views.add(new ResidentBillView(
                    bill.getId(),
                    bill.getHouseholdId(),
                    bill.getApartmentNumber(),
                    bill.getCampaignId(),
                    feeTypeCode,
                    feeType != null ? feeType.getName() : feeTypeCode,
                    campaign != null && campaign.getBillingMonth() != null ? YearMonth.from(campaign.getBillingMonth()) : null,
                    bill.getObligation(),
                    bill.getCalculationBasis(),
                    bill.getQuantity(),
                    bill.getAreaM2(),
                    bill.getUnitPriceSnapshot(),
                    amountDue,
                    bill.getDueDate(),
                    bill.getStatus(),
                    bill.getDescription(),
                    bill.getBillingInvoiceId(),
                    bill.getCreatedAt()
            ));
        }
        return views;
    }

    private List<ResidentInvoiceView> toInvoiceViews(List<Invoice> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<Long> householdIds = rows.stream().map(Invoice::getHouseholdId).collect(Collectors.toSet());
        Map<Long, Household> householdById = households.findAllById(householdIds).stream()
                .collect(Collectors.toMap(Household::getId, Function.identity()));
        Set<Long> apartmentIds = rows.stream().map(Invoice::getApartmentId).collect(Collectors.toSet());
        Map<Long, Apartment> apartmentById = apartments.findAllById(apartmentIds).stream()
                .collect(Collectors.toMap(Apartment::getId, Function.identity()));

        List<ResidentInvoiceView> result = new ArrayList<>(rows.size());
        for (Invoice invoice : rows) {
            Household hh = householdById.get(invoice.getHouseholdId());
            Apartment apt = apartmentById.get(invoice.getApartmentId());
            List<ResidentBillView> childBills = invoice.getStatus() == InvoiceStatus.CANCELLED
                    ? cancelledLines.residentView(invoice.getId())
                    : toBillViews(bills.findByBillingInvoiceIdOrderById(invoice.getId()));
            result.add(new ResidentInvoiceView(
                    invoice.getId(),
                    invoice.getInvoiceNumber(),
                    invoice.getHouseholdId(),
                    hh != null ? hh.getHouseholdCode() : null,
                    apt != null ? apt.getApartmentNumber() : null,
                    invoice.getStatus(),
                    invoice.getTotalAmount(),
                    invoice.getDueDate(),
                    invoice.getDescription(),
                    invoice.getPayerResidentId(),
                    invoice.getResidentNameSnapshot(),
                    invoice.getCreatedAt(),
                    childBills
            ));
        }
        return result;
    }

    private static ResidentPaymentView toPaymentView(Payment p) {
        return new ResidentPaymentView(
                p.getId(),
                p.getReceiptNumber(),
                p.getInvoiceId(),
                p.getBillId(),
                p.getPayerResidentId(),
                p.getAmount(),
                p.getMethod(),
                p.getPaymentChannel(),
                p.getProviderCode(),
                p.getStatus(),
                p.getPaidAt(),
                p.getRecordedAt(),
                p.getNote()
        );
    }

    private static VoluntaryCampaignView toVoluntaryView(FeeCampaign c) {
        return new VoluntaryCampaignView(
                c.getId(),
                c.getFeeTypeCode(),
                c.getCampaignCode(),
                c.getName(),
                YearMonth.from(c.getBillingMonth()),
                c.getStartsOn(),
                c.getEndsOn(),
                c.getTargetAmount(),
                c.getStatus(),
                c.getDescription()
        );
    }

    private record ResidentContext(
            Long residentId,
            ResidentAccountAccess.Residence residence,
            List<MembershipRepository.ResidenceAccess> currentAccess,
            Set<Long> householdIds
    ) {}
}

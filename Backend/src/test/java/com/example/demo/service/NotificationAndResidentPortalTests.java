package com.example.demo.service;

import com.example.demo.controller.FeeExceptionHandler;
import com.example.demo.controller.NotificationController;
import com.example.demo.controller.ResidentBillingController;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Invoice;
import com.example.demo.entity.Notification;
import com.example.demo.entity.Payment;
import com.example.demo.entity.Resident;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.NotificationDeliveryStatus;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.InvoiceRepository;
import com.example.demo.repository.MembershipRepository;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.PaymentRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.AccountPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationAndResidentPortalTests {
    private NotificationRepository notificationRepo;
    private ResidentRepository residentRepo;
    private UserRepository userRepo;
    private MembershipRepository membershipRepo;
    private NotificationService notificationService;
    private SystemResident systemResident;

    private ResidentAccountAccess access;
    private BillRepository billRepo;
    private InvoiceRepository invoiceRepo;
    private PaymentRepository paymentRepo;
    private FeeCampaignRepository campaignRepo;
    private FeeTypeRepository feeTypeRepo;
    private HouseholdRepository householdRepo;
    private ApartmentRepository apartmentRepo;
    private ResidentBillingService residentBillingService;

    @BeforeEach
    void setUp() {
        notificationRepo = mock(NotificationRepository.class);
        residentRepo = mock(ResidentRepository.class);
        userRepo = mock(UserRepository.class);
        membershipRepo = mock(MembershipRepository.class);

        notificationService = new NotificationService();
        ReflectionTestUtils.setField(notificationService, "notificationRepository", notificationRepo);
        ReflectionTestUtils.setField(notificationService, "residentRepository", residentRepo);
        ReflectionTestUtils.setField(notificationService, "userRepository", userRepo);
        ReflectionTestUtils.setField(notificationService, "membershipRepository", membershipRepo);
        systemResident = mock(SystemResident.class);
        ReflectionTestUtils.setField(notificationService, "systemResident", systemResident);

        access = mock(ResidentAccountAccess.class);
        billRepo = mock(BillRepository.class);
        invoiceRepo = mock(InvoiceRepository.class);
        paymentRepo = mock(PaymentRepository.class);
        campaignRepo = mock(FeeCampaignRepository.class);
        feeTypeRepo = mock(FeeTypeRepository.class);
        householdRepo = mock(HouseholdRepository.class);
        apartmentRepo = mock(ApartmentRepository.class);

        residentBillingService = new ResidentBillingService(
                access, billRepo, invoiceRepo, paymentRepo, campaignRepo,
                feeTypeRepo, householdRepo, apartmentRepo, notificationService,
                mock(com.example.demo.repository.CancelledInvoiceLines.class)
        );
    }

    @Test
    void notifyBillIssuedCreatesPendingNotificationsPerResidentAndDeduplicatesRetries() {
        Bill bill = new Bill();
        bill.setId(100L);
        bill.setHouseholdId(10L);
        bill.setCampaignId(20L);
        bill.setApartmentNumber("A101");
        bill.setAmountDue(new BigDecimal("500000"));
        bill.setDueDate(LocalDate.of(2026, 12, 20));

        FeeCampaign campaign = new FeeCampaign();
        campaign.setId(20L);
        campaign.setName("Phí dịch vụ T12/2026");

        var member1 = memberOption(1L, "Nguyễn Văn A");
        var member2 = memberOption(2L, "Trần Thị B");
        when(membershipRepo.findCurrentResidentsByHouseholdId(eq(10L), any(LocalDate.class)))
                .thenReturn(List.of(member1, member2));
        when(residentRepo.getReferenceById(1L)).thenReturn(resident(1L));
        when(residentRepo.getReferenceById(2L)).thenReturn(resident(2L));

        when(notificationRepo.findResidentIdsByBillId(100L)).thenReturn(Set.of());
        int createdFirst = notificationService.notifyBillIssued(bill, campaign);
        assertThat(createdFirst).isEqualTo(2);

        @SuppressWarnings("unchecked")
        var captor = org.mockito.ArgumentCaptor.forClass((Class<List<Notification>>) (Class<?>) List.class);
        verify(notificationRepo).saveAll(captor.capture());
        assertThat(captor.getValue()).hasSize(2).allSatisfy(n -> {
            assertThat(n.getBillId()).isEqualTo(100L);
            assertThat(n.getCampaignId()).isEqualTo(20L);
            assertThat(n.isRead()).isFalse();
            assertThat(n.getReadAt()).isNull();
            assertThat(n.getDeliveryStatus()).isEqualTo(NotificationDeliveryStatus.PENDING);
            assertThat(n.getSentAt()).isNull();
        });

        when(notificationRepo.findResidentIdsByBillId(100L)).thenReturn(Set.of(1L, 2L));
        int createdRetry = notificationService.notifyBillIssued(bill, campaign);
        assertThat(createdRetry).isZero();
    }

    @Test
    void invoiceCancellationNotifiesResidentsAndExcludesSystemProfile() {
        Invoice invoice = new Invoice();
        invoice.setId(8L);
        invoice.setHouseholdId(10L);
        invoice.setInvoiceNumber("INV-QA");
        when(systemResident.idOrZero()).thenReturn(2L);
        when(membershipRepo.findCurrentResidentsByHouseholdId(eq(10L), any(LocalDate.class)))
                .thenReturn(List.of(memberOption(1L, "Cư dân thật"), memberOption(2L, "Hồ sơ hệ thống")));
        when(residentRepo.getReferenceById(1L)).thenReturn(resident(1L));
        when(notificationRepo.findResidentIdsByLinkHeader("Hủy hóa đơn #8"))
                .thenReturn(Set.of(), Set.of(1L));
        assertThat(notificationService.notifyInvoiceCancelled(invoice)).isEqualTo(1);
        assertThat(notificationService.notifyInvoiceCancelled(invoice)).isZero();
        verify(residentRepo, never()).getReferenceById(2L);
        verify(notificationRepo).saveAll(any());
    }

    @Test
    void markAsReadUpdatesReadAtIndependentlyAndBlocksOtherResidents() {
        Notification notifA = new Notification();
        notifA.setId(55L);
        notifA.setResident(resident(1L));
        notifA.setRead(false);
        notifA.setCreatedAt(LocalDateTime.of(2026, 12, 7, 10, 0));

        when(notificationRepo.findById(55L)).thenReturn(Optional.of(notifA));
        when(notificationRepo.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> notificationService.markAsReadForResident(55L, 2L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(FORBIDDEN));

        Notification updated = notificationService.markAsReadForResident(55L, 1L);
        assertThat(updated.isRead()).isTrue();
        assertThat(updated.getReadAt()).isNotNull();
    }

    @Test
    void blocksCrossHouseholdIdorOnBillInvoicePaymentAndFilter() {
        AccountPrincipal residentA = new AccountPrincipal(101L, 1L, "resA", "USER", true);
        var scopeA = new ResidentAccountAccess.Residence(
                new ResidentAccountAccess.Profile(1L, "Res A", "a@test.local", "090", 30L, null, Set.of("A101")),
                Set.of("A101"),
                List.of(residenceAccess(10L, "A101")),
                true
        );
        when(access.scope(residentA)).thenReturn(scopeA);

        Bill billB = new Bill();
        billB.setId(900L);
        billB.setHouseholdId(99L);
        billB.setApartmentNumber("B202");
        when(billRepo.findById(900L)).thenReturn(Optional.of(billB));

        Invoice invoiceB = new Invoice();
        invoiceB.setId(800L);
        invoiceB.setHouseholdId(99L);
        when(invoiceRepo.findById(800L)).thenReturn(Optional.of(invoiceB));

        Payment paymentB = new Payment();
        paymentB.setId(700L);
        paymentB.setPayerResidentId(2L);
        paymentB.setInvoiceId(800L);
        when(paymentRepo.findById(700L)).thenReturn(Optional.of(paymentB));

        assertThatThrownBy(() -> residentBillingService.getBill(residentA, 900L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(FORBIDDEN));

        assertThatThrownBy(() -> residentBillingService.getInvoice(residentA, 800L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(FORBIDDEN));

        assertThatThrownBy(() -> residentBillingService.getPayment(residentA, 700L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(FORBIDDEN));

        assertThatThrownBy(() -> residentBillingService.overview(residentA, 99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode()).isEqualTo(FORBIDDEN));
        verify(billRepo, never()).findByHouseholdIdInOrderByIdDesc(anyList());
    }

    @Test
    void mockMvcReturnsNotificationFeedAndRejectsAdminWithoutResidentOnPortal() throws Exception {
        MockMvc mvc = MockMvcBuilders
                .standaloneSetup(
                        new NotificationController(notificationService),
                        new ResidentBillingController(residentBillingService)
                )
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .setControllerAdvice(new FeeExceptionHandler())
                .build();

        AccountPrincipal admin = new AccountPrincipal(1L, null, "admin", "ADMIN", true);
        Authentication adminAuth = new TestingAuthenticationToken(admin, null, "ROLE_ADMIN");

        try {
            SecurityContextHolder.getContext().setAuthentication(adminAuth);
            mvc.perform(get("/api/notifications/check"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.unreadCount").value(0));

            mvc.perform(get("/api/user/billing/overview"))
                    .andExpect(status().isForbidden());

            AccountPrincipal residentA = new AccountPrincipal(101L, 1L, "resA", "USER", true);
            Authentication resAuth = new TestingAuthenticationToken(residentA, null, "ROLE_USER");
            SecurityContextHolder.getContext().setAuthentication(resAuth);
            when(notificationRepo.findByResidentIdOrderByCreatedAtDescIdDesc(1L)).thenReturn(List.of());
            mvc.perform(post("/api/user/notifications/read-all"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.updatedCount").value(0));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static Resident resident(long id) {
        Resident r = new Resident();
        r.setId(id);
        return r;
    }

    private static MembershipRepository.HouseholdResidentOption memberOption(long id, String name) {
        return new MembershipRepository.HouseholdResidentOption() {
            @Override public Long getId() { return id; }
            @Override public String getFullName() { return name; }
            @Override public String getEmail() { return null; }
            @Override public boolean getPrimaryResidence() { return true; }
            @Override public boolean getHead() { return true; }
        };
    }

    private static MembershipRepository.ResidenceAccess residenceAccess(long householdId, String apartmentNumber) {
        return new MembershipRepository.ResidenceAccess() {
            @Override public Long getHouseholdId() { return householdId; }
            @Override public String getApartmentNumber() { return apartmentNumber; }
        };
    }
}

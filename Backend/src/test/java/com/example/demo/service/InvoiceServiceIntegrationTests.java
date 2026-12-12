package com.example.demo.service;

import com.example.demo.dto.InvoiceDtos.CreateRequest;
import com.example.demo.dto.InvoiceDtos.InvoiceView;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Household;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.InvoiceRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
class InvoiceServiceIntegrationTests {
    @Autowired private InvoiceService service;
    @Autowired private InvoiceRepository invoices;
    @Autowired private BillRepository bills;
    @Autowired private HouseholdRepository households;
    @Autowired private ApartmentRepository apartments;
    @Autowired private JdbcTemplate jdbc;
    @SpyBean private BillRepository billRepositorySpy;

    private final String fixture = "FEE03-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    private final List<Long> apartmentIds = new ArrayList<>();
    private final List<Long> householdIds = new ArrayList<>();
    private final List<Long> campaignIds = new ArrayList<>();
    private final List<Long> billIds = new ArrayList<>();
    private Long apartmentId;
    private Long householdId;
    private Long otherApartmentId;
    private Long otherHouseholdId;

    @BeforeEach
    void createSyntheticFixtures() {
        YearMonth month = YearMonth.of(2300 + Math.floorMod(fixture.hashCode(), 500),
                Math.floorMod(fixture.hashCode() >>> 4, 12) + 1);
        apartmentId = createApartment("A");
        householdId = createHousehold(apartmentId, "H1");
        otherApartmentId = createApartment("B");
        otherHouseholdId = createHousehold(otherApartmentId, "H2");
        long mandatoryCampaign = createCampaign("SERVICE", "MANDATORY", "AREA", month, "CM");
        long secondMandatoryCampaign = createCampaign("MANAGEMENT", "MANDATORY", "AREA", month, "CM2");
        long providerCampaign = createCampaign("ELECTRICITY", "MANDATORY", "PROVIDER_AMOUNT", month, "CP");
        long voluntaryCampaign = createCampaign("CONTRIBUTION", "VOLUNTARY", "OPEN_CONTRIBUTION", month, "CV");
        billIds.add(createBill(householdId, apartmentId, mandatoryCampaign, "MANDATORY", "AREA", "B1", 100000L));
        billIds.add(createBill(householdId, apartmentId, secondMandatoryCampaign, "MANDATORY", "AREA", "B2", 250000L));
        billIds.add(createBill(otherHouseholdId, otherApartmentId, mandatoryCampaign, "MANDATORY", "AREA", "B3", 300000L));
        billIds.add(createBill(householdId, apartmentId, voluntaryCampaign, "VOLUNTARY", "OPEN_CONTRIBUTION", "BV", null));
        billIds.add(createBill(householdId, apartmentId, providerCampaign, "MANDATORY", "PROVIDER_AMOUNT", "B4", 400000L));
    }

    @AfterEach
    void removeSyntheticFixtures() {
        if (!householdIds.isEmpty()) {
            jdbc.update("DELETE FROM bills WHERE household_id IN (" + marks(householdIds.size()) + ")", householdIds.toArray());
            jdbc.update("DELETE FROM invoices WHERE household_id IN (" + marks(householdIds.size()) + ")", householdIds.toArray());
        }
        if (!campaignIds.isEmpty()) jdbc.update("DELETE FROM fee_campaigns WHERE id IN (" + marks(campaignIds.size()) + ")", campaignIds.toArray());
        for (Long id : householdIds) households.deleteById(id);
        for (Long id : apartmentIds) apartments.deleteById(id);
    }

    @Test
    void computesInvoiceTotalAndRejectsMixedHouseholdsVoluntaryAndAlreadyAssignedBills() {
        InvoiceView created = service.create(request(householdId, apartmentId, List.of(billIds.get(0), billIds.get(1)), "create-total"));
        assertThat(created.status()).isEqualTo(InvoiceStatus.DRAFT);
        assertThat(created.totalAmount()).isEqualTo("350000");
        assertThat(jdbc.queryForObject("SELECT SUM(amount_due) FROM bills WHERE billing_invoice_id = ?",
                BigDecimal.class, created.id())).isEqualByComparingTo("350000");

        assertThatThrownBy(() -> service.create(request(householdId, apartmentId,
                List.of(billIds.get(2), billIds.get(4)), "mixed-households")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(400));
        assertThatThrownBy(() -> service.create(request(householdId, apartmentId,
                List.of(billIds.get(3)), "voluntary-bill")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(400));
        assertThatThrownBy(() -> service.create(request(householdId, apartmentId,
                List.of(billIds.get(0)), "already-invoiced")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(error -> assertThat(((ResponseStatusException) error).getStatusCode().value()).isEqualTo(409));
    }

    @Test
    void simultaneousRequestsForSameBillSetReturnOneInvoice() throws Exception {
        CreateRequest request = request(householdId, apartmentId, List.of(billIds.get(0), billIds.get(1)), "same-retry-key");
        var pool = Executors.newFixedThreadPool(2);
        var gate = new CyclicBarrier(2);
        try {
            var first = pool.submit(() -> { gate.await(10, TimeUnit.SECONDS); return service.create(request); });
            var second = pool.submit(() -> { gate.await(10, TimeUnit.SECONDS); return service.create(request); });
            InvoiceView firstResult = first.get(30, TimeUnit.SECONDS);
            InvoiceView secondResult = second.get(30, TimeUnit.SECONDS);
            assertThat(firstResult.id()).isEqualTo(secondResult.id());
            assertThat(invoices.findByHouseholdIdOrderByCreatedAtDesc(householdId)).hasSize(1);
            assertThat(bills.findByBillingInvoiceIdOrderById(firstResult.id())).hasSize(2);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void rollsBackInvoiceWhenChildBillAssignmentFails() {
        String key = "rollback-key";
        doThrow(new IllegalStateException("forced bill assignment failure"))
                .when(billRepositorySpy).saveAllAndFlush(anyList());

        assertThatThrownBy(() -> service.create(request(householdId, apartmentId,
                List.of(billIds.get(0), billIds.get(1)), key)))
                .hasRootCauseMessage("forced bill assignment failure");
        assertThat(invoices.findByInvoiceNumber(invoiceNumberForTest(key))).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM bills WHERE id IN (?,?) AND billing_invoice_id IS NOT NULL",
                Long.class, billIds.get(0), billIds.get(1))).isZero();
    }

    private Long createApartment(String suffix) {
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber(fixture + "-APT-" + suffix);
        apartment.setRoomNumber(suffix);
        apartment.setArea(80.0);
        apartment.setStatus(ApartmentStatus.OCCUPIED);
        apartment.setType(ApartmentType.STANDARD);
        Apartment saved = apartments.saveAndFlush(apartment);
        apartmentIds.add(saved.getId());
        return saved.getId();
    }

    private Long createHousehold(Long apartment, String suffix) {
        Household household = new Household();
        household.setApartmentId(apartment);
        household.setHouseholdCode(fixture + "-HH-" + suffix);
        household.setStartDate(LocalDate.of(2300, 1, 1));
        Household saved = households.saveAndFlush(household);
        householdIds.add(saved.getId());
        return saved.getId();
    }

    private Long createCampaign(String feeType, String obligation, String basis, YearMonth month, String suffix) {
        String code = fixture + "-" + suffix;
        jdbc.update("""
                INSERT INTO fee_campaigns (fee_type_code, campaign_code, name, billing_month, starts_on, ends_on,
                    due_date, obligation, calculation_basis, unit_price, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'OPEN')
                """, feeType, code, "FEE03 synthetic " + suffix, month.atDay(1), month.atDay(1), month.atEndOfMonth(),
                month.atEndOfMonth(), obligation, basis, "AREA".equals(basis) ? 1 : null);
        Long id = jdbc.queryForObject("SELECT id FROM fee_campaigns WHERE campaign_code = ?", Long.class, code);
        campaignIds.add(id);
        return id;
    }

    private Long createBill(Long household, Long apartment, Long campaign, String obligation, String basis,
                            String suffix, Long amount) {
        String apartmentNumber = jdbc.queryForObject("SELECT apartment_number FROM apartments WHERE id = ?", String.class, apartment);
        LocalDate due = LocalDate.of(2800, 1, 1);
        Long amountForLegacy = amount == null ? 0L : amount;
        BigDecimal area = "AREA".equals(basis) ? new BigDecimal("100.00") : null;
        BigDecimal unitPrice = "AREA".equals(basis) ? BigDecimal.valueOf(amount / 100) : null;
        jdbc.update("""
                INSERT INTO bills (apartment_number, bill_type, amount, due_date, description, status, created_at,
                    household_id, campaign_id, obligation, calculation_basis, area_m2, unit_price_snapshot,
                    amount_due, source_key)
                VALUES (?, 'OTHER', ?, ?, ?, 'UNPAID', NOW(6), ?, ?, ?, ?, ?, ?, ?, ?)
                """, apartmentNumber, amountForLegacy, "MANDATORY".equals(obligation) ? due : null,
                "Synthetic FEE03 " + suffix, household, campaign, obligation, basis, area, unitPrice, amount,
                fixture + "-SRC-" + suffix);
        Long id = jdbc.queryForObject("SELECT id FROM bills WHERE source_key = ?", Long.class, fixture + "-SRC-" + suffix);
        return id;
    }

    @Test
    void rejectsRetryThatChangesInvoiceDescriptionOrDueDate() {
        var original = request(householdId, apartmentId, List.of(billIds.get(0)), "metadata-retry");
        var invoice = service.create(original);
        assertThat(service.create(original).id()).isEqualTo(invoice.id());
        var changedDescription = new CreateRequest(original.householdId(), original.apartmentId(), original.billIds(),
                original.idempotencyKey(), "Mô tả khác", original.dueDate());
        var changedDueDate = new CreateRequest(original.householdId(), original.apartmentId(), original.billIds(),
                original.idempotencyKey(), original.description(), original.dueDate().plusDays(1));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.create(changedDescription))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class).hasMessageContaining("409");
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.create(changedDueDate))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class).hasMessageContaining("409");
    }

    private CreateRequest request(Long household, Long apartment, List<Long> ids, String key) {
        return new CreateRequest(household, apartment, ids, fixture + ":" + key, "Synthetic FEE03 test", LocalDate.of(2800, 1, 10));
    }

    private String invoiceNumberForTest(String key) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest((fixture + ":" + key).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return "INV-" + java.util.HexFormat.of().formatHex(digest, 0, 24);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static String marks(int count) { return String.join(",", java.util.Collections.nCopies(count, "?")); }
}

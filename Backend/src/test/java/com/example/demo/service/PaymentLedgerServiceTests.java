package com.example.demo.service;

import com.example.demo.dto.RecordPaymentRequest;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Invoice;
import com.example.demo.entity.Payment;
import com.example.demo.enums.*;
import com.example.demo.repository.*;
import com.example.demo.security.AccountPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PaymentLedgerServiceTests {
    PaymentRepository payments = mock(PaymentRepository.class);
    InvoiceRepository invoices = mock(InvoiceRepository.class);
    BillRepository bills = mock(BillRepository.class);
    ResidentRepository residents = mock(ResidentRepository.class);
    MembershipRepository memberships = mock(MembershipRepository.class);
    NotificationService notifications = mock(NotificationService.class);
    SystemResident systemResident = mock(SystemResident.class);
    PaymentLedgerService ledger = new PaymentLedgerService(payments, invoices, bills, residents, memberships, notifications, systemResident);
    AccountPrincipal admin = new AccountPrincipal(7L, null, "admin", "ADMIN", true);

    @BeforeEach void setup() {
        when(payments.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(residents.existsById(11L)).thenReturn(true);
        when(payments.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test void directVoluntaryBillCreatesPaidLedgerEntry() {
        Bill bill = new Bill(); bill.setId(3L); bill.setAmount(125d); bill.setStatus(BillStatus.UNPAID); bill.setObligation(FeeObligation.VOLUNTARY);
        when(bills.findLockedById(3L)).thenReturn(Optional.of(bill));
        Payment payment = ledger.record(new RecordPaymentRequest(3L, null, 11L, new BigDecimal("125"), PaymentMethod.CASH,
                PaymentChannel.CASH, "key-1", null, null), admin);
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertEquals(3L, payment.getBillId());
        assertNull(payment.getInvoiceId());
        assertEquals(BillStatus.PAID, bill.getStatus());
        assertNotNull(payment.getPaidAt()); assertNotNull(payment.getRecordedAt());
        assertEquals(7L, payment.getRecordedByUserId());
    }

    @Test void voluntaryPayersUseThePaymentDateAndExcludeSystemProfile() {
        LocalDate paidOn = LocalDate.of(2026, 1, 10);
        Bill bill = new Bill();
        bill.setHouseholdId(42L);
        bill.setStatus(BillStatus.PAID);
        bill.setObligation(FeeObligation.VOLUNTARY);
        bill.setCalculationBasis(CalculationBasis.OPEN_CONTRIBUTION);
        var member = mock(MembershipRepository.HouseholdResidentOption.class);
        var technical = mock(MembershipRepository.HouseholdResidentOption.class);
        when(member.getId()).thenReturn(11L);
        when(technical.getId()).thenReturn(92L);
        when(systemResident.idOrZero()).thenReturn(92L);
        when(bills.findById(3L)).thenReturn(Optional.of(bill));
        when(memberships.findCurrentResidentsByHouseholdId(42L, paidOn)).thenReturn(List.of(member, technical));
        assertEquals(List.of(11L), ledger.voluntaryPayers(3L, paidOn).stream().map(option -> option.id()).toList());
        bill.setObligation(FeeObligation.MANDATORY);
        assertThrows(IllegalStateException.class, () -> ledger.voluntaryPayers(3L, paidOn));
    }

    @Test void rejectsNewPaymentsFromSystemProfileBeforeChangingLedger() {
        var request = new RecordPaymentRequest(3L, null, 11L, BigDecimal.ONE, PaymentMethod.CASH,
                PaymentChannel.CASH, "system-guard", null, null);
        doThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST))
                .when(systemResident).requireResident(11L);
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> ledger.record(request, admin));
        verify(bills, never()).findLockedById(any());
        verify(payments, never()).save(any());
    }

    @Test void rejectsNonAdminAndMismatchedAmountWithoutChangingBill() {
        Bill bill = new Bill(); bill.setId(3L); bill.setAmount(125d); bill.setStatus(BillStatus.UNPAID); bill.setObligation(FeeObligation.VOLUNTARY);
        when(bills.findLockedById(3L)).thenReturn(Optional.of(bill));
        var request = new RecordPaymentRequest(3L, null, 11L, new BigDecimal("124"), PaymentMethod.CASH, PaymentChannel.CASH, "key-2", null, null);
        assertThrows(SecurityException.class, () -> ledger.record(request, new AccountPrincipal(8L, null, "user", "USER", true)));
        assertThrows(IllegalArgumentException.class, () -> ledger.record(request, admin));
        assertEquals(BillStatus.UNPAID, bill.getStatus());
        verify(payments, never()).save(any());
    }

    @Test void sameIdempotencyKeyReturnsOriginalPayment() {
        Payment original = new Payment(); original.setBillId(3L); original.setInvoiceId(null); original.setPayerResidentId(11L);
        original.setAmount(new BigDecimal("125")); original.setMethod(PaymentMethod.CASH); original.setPaymentChannel(PaymentChannel.CASH);
        when(payments.findByIdempotencyKey("key-3")).thenReturn(Optional.of(original));
        var request = new RecordPaymentRequest(3L, null, 11L, new BigDecimal("125"), PaymentMethod.CASH, PaymentChannel.CASH, "key-3", null, null);
        assertSame(original, ledger.record(request, admin));
        verify(payments, never()).save(any());
    }

    @Test void refusesQrWithoutProviderVerification() {
        var request = new RecordPaymentRequest(3L, null, 11L, BigDecimal.ONE, PaymentMethod.BANK_TRANSFER, PaymentChannel.QR, "key-4", null, null);
        assertThrows(IllegalArgumentException.class, () -> ledger.record(request, admin));
    }

    @Test void mandatoryInvoicePaysInvoiceAndEveryLockedBill() {
        Invoice invoice = new Invoice(); invoice.setId(9L); invoice.setStatus(InvoiceStatus.ISSUED);
        invoice.setTotalAmount(new BigDecimal("300")); invoice.setPayerResidentId(11L);
        Bill first = mandatoryBill(4L, 9L, 100L);
        Bill second = mandatoryBill(5L, 9L, 200L);
        when(invoices.findLockedById(9L)).thenReturn(Optional.of(invoice));
        when(bills.findLockedByBillingInvoiceIdOrderById(9L)).thenReturn(List.of(first, second));
        var request = new RecordPaymentRequest(null, 9L, 11L, new BigDecimal("300"), PaymentMethod.BANK_TRANSFER,
                PaymentChannel.TRANSFER, "key-invoice", "BANK-REF", null);
        Payment payment = ledger.record(request, admin);
        assertEquals(InvoiceStatus.PAID, invoice.getStatus());
        assertEquals(BillStatus.PAID, first.getStatus()); assertEquals(BillStatus.PAID, second.getStatus());
        assertEquals(9L, payment.getInvoiceId()); assertNull(payment.getBillId());
        verify(notifications).createNotification(eq(11L), contains("BMHD9"), anyString(), eq("/user/billing"));
    }

    private Bill mandatoryBill(Long id, Long invoiceId, long amount) {
        Bill bill = new Bill(); bill.setId(id); bill.setBillingInvoiceId(invoiceId);
        bill.setAmount((double) amount); bill.setAmountDue(BigDecimal.valueOf(amount));
        bill.setStatus(BillStatus.UNPAID); bill.setObligation(FeeObligation.MANDATORY); return bill;
    }
}

package com.example.demo.dto;

import com.example.demo.enums.BillStatus;
import com.example.demo.enums.InvoiceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;

public final class InvoiceDtos {
    private InvoiceDtos() {}

    public record CreateRequest(@NotNull Long householdId, @NotNull Long apartmentId,
                                @NotEmpty List<@NotNull Long> billIds,
                                @NotBlank String idempotencyKey, String description, LocalDate dueDate) {}

    public record CancelBillRequest(@NotBlank @Size(max = 500) String reason) {}

    public record BillCancellation(Long id, BillStatus status, Long cancelledByUserId,
                                   LocalDateTime cancelledAt, String cancellationReason) {}

    public record BillItem(Long id, String apartmentNumber, String billType, String description,
                           LocalDate dueDate, BillStatus status, String amountDue,
                           String feeTypeCode, LocalDate billingMonth) {}

    public record AdminBillView(Long id, Long householdId, String householdCode, String apartmentNumber,
                                Long campaignId, String campaignCode, String feeTypeCode, String billingMonth,
                                BigDecimal amountDue, BillStatus status, Long billingInvoiceId,
                                String description, LocalDate dueDate, boolean directPaymentEligible,
                                boolean cancellationEligible, LocalDateTime cancelledAt, Long cancelledByUserId,
                                String cancellationReason) {}

    public record InvoiceView(Long id, String invoiceNumber, Long householdId, String householdCode,
                              Long apartmentId, String apartmentNumber, InvoiceStatus status,
                              String totalAmount, Long payerResidentId, String payerResidentName,
                              String description, LocalDateTime createdAt,
                              LocalDate dueDate, List<BillItem> bills, String transferReference) {}
    public record HouseholdOption(Long id, Long apartmentId, String householdCode, String apartmentNumber) {}
    public record PayerOption(Long id, String fullName, String email, boolean defaultPayer) {}
}

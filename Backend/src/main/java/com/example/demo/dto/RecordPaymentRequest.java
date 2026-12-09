package com.example.demo.dto;

import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record RecordPaymentRequest(Long billId, Long invoiceId,
        @NotNull Long payerResidentId, @NotNull @Positive @Digits(integer = 15, fraction = 0) BigDecimal amount,
        @NotNull PaymentMethod method, @NotNull PaymentChannel channel,
        @NotBlank @Size(max = 128) String idempotencyKey, @Size(max = 128) String externalReference,
        @Size(max = 500) String note, LocalDate paidOn) {
    public RecordPaymentRequest(Long billId, Long invoiceId, Long payerResidentId, BigDecimal amount,
                                PaymentMethod method, PaymentChannel channel, String idempotencyKey,
                                String externalReference, String note) {
        this(billId, invoiceId, payerResidentId, amount, method, channel, idempotencyKey,
                externalReference, note, null);
    }
}

package com.example.demo.dto;

import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record RecordPaymentRequest(Long billId, Long invoiceId,
        @NotNull Long payerResidentId, @NotNull @Positive BigDecimal amount,
        @NotNull PaymentMethod method, @NotNull PaymentChannel channel,
        @NotBlank String idempotencyKey, String externalReference, String note) {}

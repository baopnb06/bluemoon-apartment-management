package com.example.demo.dto;

import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentHistoryItem(String receiptNumber, String targetType, Long targetId,
                                 BigDecimal amount, PaymentMethod method,
                                 PaymentChannel channel, LocalDateTime paidAt, LocalDateTime recordedAt,
                                 String providerCode) {}

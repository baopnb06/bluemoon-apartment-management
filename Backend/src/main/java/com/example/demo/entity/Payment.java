package com.example.demo.entity;

import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments")
@Getter
@Setter
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bill_id")
    private Long billId;

    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "payer_resident_id")
    private Long payerResidentId;

    @Column(name = "recorded_by_user_id")
    private Long recordedByUserId;

    @Column(name = "receipt_number", nullable = false, length = 64)
    private String receiptNumber;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "method", nullable = false, length = 24)
    private PaymentMethod method;

    @Column(name = "external_reference", length = 128)
    private String externalReference;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "payment_channel", length = 16)
    private PaymentChannel paymentChannel;

    @Column(name = "provider_code", length = 32)
    private String providerCode;

    @Column(name = "provider_transaction_id", length = 128)
    private String providerTransactionId;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(length = 500)
    private String note;

    @Setter(lombok.AccessLevel.NONE)
    @Column(name = "ledger_version", nullable = false, insertable = false, updatable = false)
    private Short ledgerVersion;

    @Column(name = "amount", nullable = false, precision = 15, scale = 0)
    private BigDecimal amount;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 16)
    private PaymentStatus status;
}

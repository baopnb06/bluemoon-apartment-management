package com.example.demo.entity;

import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeObligation;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bills")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class Bill {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "apartment_number", nullable = false)
    private String apartmentNumber;

    @Column(name = "bill_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private BillType billType;

    @Column(name = "amount", nullable = false)
    private Double amount;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "description")
    private String description;

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private BillStatus status;

    @Column(name = "ad_hoc", nullable = false)
    private boolean adHoc;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @Column(name = "cancelled_by_user_id")
    private Long cancelledByUserId;

    @Column(name = "cancellation_reason", length = 500)
    private String cancellationReason;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    
    @Column(name = "qr_code_url")
    private String qrCodeUrl;
    
    @Column(name = "transaction_id")
    private String transactionId;
    
    @Column(name = "last_check_time")
    private LocalDateTime lastCheckTime;
    
    @Column(name = "payment_error")
    private String paymentError;

    @Column(name = "payment_reference_code")
    private String paymentReferenceCode;

    public boolean isPaid() {
        return this.status == BillStatus.PAID;
    }

    @Column(name = "invoice_id")
    private Long invoiceId;

    @JsonIgnore
    @Column(name = "billing_invoice_id")
    private Long billingInvoiceId;

    @JsonIgnore
    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @JsonIgnore
    @Column(name = "household_id")
    private Long householdId;

    @JsonIgnore
    @Column(name = "campaign_id")
    private Long campaignId;

    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 16)
    private FeeObligation obligation;

    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "calculation_basis", length = 24)
    private CalculationBasis calculationBasis;

    @JsonIgnore
    private Integer quantity;

    @JsonIgnore
    @Column(name = "area_m2", precision = 10, scale = 2)
    private BigDecimal areaM2;

    @JsonIgnore
    @Column(name = "unit_price_snapshot", precision = 15, scale = 0)
    private BigDecimal unitPriceSnapshot;

    @JsonIgnore
    @Column(name = "amount_due", precision = 15, scale = 0)
    private BigDecimal amountDue;

    @JsonIgnore
    @Column(name = "source_key", length = 128)
    private String sourceKey;

    public void markAsPaid() {
        this.status = BillStatus.PAID;
    }
}

package com.example.demo.dto;

import com.example.demo.enums.BillStatus;
import com.example.demo.enums.CalculationBasis;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.FeeObligation;
import com.example.demo.enums.InvoiceStatus;
import com.example.demo.enums.NotificationDeliveryStatus;
import com.example.demo.enums.PaymentChannel;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

public final class ResidentBillingDtos {
    private ResidentBillingDtos() {}

    public record HouseholdScope(
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String apartmentNumber
    ) {}

    public record NotificationItem(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String title,
            String message,
            String linkHeader,
            String linkAPI,
            boolean read,
            LocalDateTime createdAt,
            LocalDateTime readAt,
            @JsonSerialize(using = ToStringSerializer.class) Long billId,
            @JsonSerialize(using = ToStringSerializer.class) Long campaignId,
            NotificationDeliveryStatus deliveryStatus
    ) {}

    public record NotificationFeed(
            List<NotificationItem> unreadNotifications,
            List<NotificationItem> readNotifications,
            int unreadCount
    ) {}

    public record ResidentBillView(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String apartmentNumber,
            @JsonSerialize(using = ToStringSerializer.class) Long campaignId,
            String feeTypeCode,
            String feeTypeName,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth billingMonth,
            FeeObligation obligation,
            CalculationBasis calculationBasis,
            Integer quantity,
            BigDecimal areaM2,
            BigDecimal unitPriceSnapshot,
            BigDecimal amountDue,
            LocalDate dueDate,
            BillStatus status,
            String description,
            @JsonSerialize(using = ToStringSerializer.class) Long billingInvoiceId,
            LocalDateTime createdAt
    ) {}

    public record ResidentInvoiceView(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String invoiceNumber,
            @JsonSerialize(using = ToStringSerializer.class) Long householdId,
            String householdCode,
            String apartmentNumber,
            InvoiceStatus status,
            BigDecimal totalAmount,
            LocalDate dueDate,
            String description,
            @JsonSerialize(using = ToStringSerializer.class) Long payerResidentId,
            String residentNameSnapshot,
            LocalDateTime createdAt,
            List<ResidentBillView> bills
    ) {}

    public record ResidentPaymentView(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String receiptNumber,
            @JsonSerialize(using = ToStringSerializer.class) Long invoiceId,
            @JsonSerialize(using = ToStringSerializer.class) Long billId,
            @JsonSerialize(using = ToStringSerializer.class) Long payerResidentId,
            BigDecimal amount,
            PaymentMethod method,
            PaymentChannel paymentChannel,
            String providerCode,
            PaymentStatus status,
            LocalDateTime paidAt,
            LocalDateTime recordedAt,
            String note
    ) {}

    public record VoluntaryCampaignView(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String feeTypeCode,
            String campaignCode,
            String name,
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM") YearMonth billingMonth,
            LocalDate startsOn,
            LocalDate endsOn,
            BigDecimal targetAmount,
            FeeCampaignStatus status,
            String description
    ) {}

    public record PortalOverview(
            List<HouseholdScope> households,
            List<ResidentBillView> bills,
            List<ResidentInvoiceView> invoices,
            List<ResidentPaymentView> payments,
            List<VoluntaryCampaignView> voluntaryCampaigns,
            List<NotificationItem> notifications,
            int unreadNotificationCount
    ) {}
}

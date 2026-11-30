package com.example.demo.entity;

import com.example.demo.enums.NotificationDeliveryStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;


@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resident_id", nullable = false)
    private Resident resident;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(nullable = false, columnDefinition = "TEXT")
    private String message;

    @Column
    private String linkHeader;
    @Column
    private String linkAPI;


    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @JsonIgnore
    @Column(name = "bill_id")
    private Long billId;

    @JsonIgnore
    @Column(name = "read_at")
    private LocalDateTime readAt;

    @JsonIgnore
    @Column(name = "campaign_id")
    private Long campaignId;

    @JsonIgnore
    @Column(length = 255)
    private String title;

    @JsonIgnore
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "delivery_status", length = 16)
    private NotificationDeliveryStatus deliveryStatus;

    @JsonIgnore
    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    public void setRead(boolean read) {
        if (read && !this.read) {
            readAt = LocalDateTime.now();
        } else if (!read) {
            readAt = null;
        }
        this.read = read;
    }
}

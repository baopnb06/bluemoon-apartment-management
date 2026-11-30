package com.example.demo.entity;

import com.example.demo.enums.ResidentRequestStatus;
import com.example.demo.enums.ResidentRequestType;
import com.fasterxml.jackson.databind.JsonNode;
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

import java.time.LocalDateTime;

@Entity
@Table(name = "resident_requests")
@Getter
@Setter
public class ResidentRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "request_key", nullable = false, length = 128)
    private String requestKey;

    @Column(name = "resident_id", nullable = false)
    private Long residentId;

    @Column(name = "household_id")
    private Long householdId;

    @Column(name = "apartment_id")
    private Long apartmentId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "request_type", nullable = false, length = 24)
    private ResidentRequestType requestType;

    @Column(name = "subject", nullable = false, length = 255)
    private String subject;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "proposed_change", columnDefinition = "JSON")
    private JsonNode proposedChange;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 16)
    private ResidentRequestStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "reviewed_by_user_id")
    private Long reviewedByUserId;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @JdbcTypeCode(SqlTypes.LONGVARCHAR)
    @Column(name = "response", columnDefinition = "TEXT")
    private String response;
}

package com.example.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "apartment_rooms")
@Getter
@Setter
public class ApartmentRoom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "apartment_id", nullable = false)
    private Long apartmentId;

    @Column(name = "room_code", nullable = false, length = 32)
    private String roomCode;

    @Column(name = "kind", nullable = false, length = 40)
    private String kind;

    @Column(name = "area_m2", precision = 10, scale = 2)
    private BigDecimal areaM2;
}

package com.example.demo.controller;

import com.example.demo.dto.ParkingDtos.Lot;
import com.example.demo.dto.ParkingDtos.LotRequest;
import com.example.demo.dto.ParkingDtos.PageResult;
import com.example.demo.enums.ParkingLotStatus;
import com.example.demo.enums.VehicleType;
import com.example.demo.service.ParkingService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.LocalDate;

import static org.springframework.format.annotation.DateTimeFormat.ISO.DATE;

@RestController
@RequestMapping("/api/admin/parking-lots")
public class AdminParkingLotController {
    private final ParkingService parking;

    public AdminParkingLotController(ParkingService parking) {
        this.parking = parking;
    }

    @GetMapping
    public PageResult<Lot> list(@RequestParam(required = false) String q,
                                @RequestParam(required = false) VehicleType vehicleType,
                                @RequestParam(required = false) ParkingLotStatus status,
                                @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate from,
                                @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate until,
                                @RequestParam(defaultValue = "false") boolean freeOnly,
                                @RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "20") int size) {
        return parking.listLots(q, vehicleType, status, from, until, freeOnly, page, size);
    }

    @GetMapping("/{id}")
    public Lot get(@PathVariable long id) {
        return parking.getLot(id);
    }

    @PostMapping
    public ResponseEntity<Lot> create(@Valid @RequestBody LotRequest request) {
        Lot lot = parking.saveLot(null, request);
        var uri = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(lot.id()).toUri();
        return ResponseEntity.created(uri).body(lot);
    }

    @PutMapping("/{id}")
    public Lot update(@PathVariable long id, @Valid @RequestBody LotRequest request) {
        return parking.saveLot(id, request);
    }
}

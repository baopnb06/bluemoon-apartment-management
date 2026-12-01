package com.example.demo.controller;

import com.example.demo.dto.ParkingDtos.EndRental;
import com.example.demo.dto.ParkingDtos.PageResult;
import com.example.demo.dto.ParkingDtos.Rental;
import com.example.demo.dto.ParkingDtos.RentalRequest;
import com.example.demo.dto.ParkingDtos.VehicleOption;
import com.example.demo.enums.ParkingRentalStatus;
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
@RequestMapping("/api/admin/parking-rentals")
public class AdminParkingRentalController {
    private final ParkingService parking;

    public AdminParkingRentalController(ParkingService parking) {
        this.parking = parking;
    }

    @GetMapping
    public PageResult<Rental> list(@RequestParam(required = false) String q,
                                   @RequestParam(required = false) Long lotId,
                                   @RequestParam(required = false) Long householdId,
                                   @RequestParam(required = false) ParkingRentalStatus status,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "20") int size) {
        return parking.listRentals(q, lotId, householdId, status, page, size);
    }

    @GetMapping("/eligible-vehicles")
    public PageResult<VehicleOption> eligibleVehicles(
            @RequestParam long householdId,
            @RequestParam(required = false) VehicleType vehicleType,
            @RequestParam(required = false) String licensePlate,
            @RequestParam @DateTimeFormat(iso = DATE) LocalDate startsOn,
            @RequestParam(required = false) @DateTimeFormat(iso = DATE) LocalDate endsOn,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return parking.eligibleVehicles(householdId, vehicleType, licensePlate, startsOn, endsOn, page, size);
    }

    @GetMapping("/{id}")
    public Rental get(@PathVariable long id) {
        return parking.getRental(id);
    }

    @PostMapping
    public ResponseEntity<Rental> reserve(@Valid @RequestBody RentalRequest request) {
        var rental = parking.reserve(request);
        var uri = ServletUriComponentsBuilder.fromCurrentRequestUri().path("/{id}").buildAndExpand(rental.id()).toUri();
        return ResponseEntity.created(uri).body(rental);
    }

    @PutMapping("/{id}/activate")
    public Rental activate(@PathVariable long id) {
        return parking.activate(id);
    }

    @PutMapping("/{id}/end")
    public Rental end(@PathVariable long id, @Valid @RequestBody EndRental request) {
        return parking.end(id, request.endsOn());
    }

    @PutMapping("/{id}/cancel")
    public Rental cancel(@PathVariable long id) {
        return parking.cancel(id);
    }
}

package com.example.demo.controller;

import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.security.AccountPrincipal;
import com.example.demo.service.ApartmentService;
import com.example.demo.service.BillService;
import com.example.demo.service.ResidentAccountAccess;
import com.example.demo.service.ResidentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/user/apartment-detail")
@CrossOrigin
public class UserApartmentDetailController {
    private final ApartmentService apartments;
    private final BillService bills;
    private final ResidentService residents;
    private final ResidentAccountAccess access;

    public UserApartmentDetailController(ApartmentService apartments, BillService bills,
                                         ResidentService residents, ResidentAccountAccess access) {
        this.apartments = apartments;
        this.bills = bills;
        this.residents = residents;
        this.access = access;
    }

    @GetMapping
    public ResponseEntity<?> getApartmentDetail(@AuthenticationPrincipal AccountPrincipal account,
                                                @RequestParam String apartmentNumber) {
        var allowed = access.scope(account);
        if (!account.isAdmin() && !allowed.apartmentNumbers().contains(apartmentNumber)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        var apartment = apartments.getApartmentByNumber(apartmentNumber);
        if (apartment == null) {
            return ResponseEntity.notFound().build();
        }

        var apartmentBills = bills.findByIdIn(apartment.getBillIds() == null ? Set.of() : apartment.getBillIds());
        if (account.isAdmin()) {
            return ResponseEntity.ok(Map.of("apartment", apartment, "bills", apartmentBills, "residents",
                    residents.findByIdIn(apartment.getResidentIds() == null ? Set.of() : apartment.getResidentIds())));
        }
        var ownBills = apartmentBills.stream()
                .filter(bill -> apartmentNumber.equals(bill.getApartmentNumber())
                        && allowed.canSeeBill(apartmentNumber, bill.getHouseholdId()))
                .toList();
        return ResponseEntity.ok(Map.of("apartment", new ApartmentView(apartment.getApartmentNumber(),
                apartment.getRoomNumber(), apartment.getFloor(), apartment.getArea(), apartment.getStatus(), apartment.getType()),
                "bills", ownBills, "residents", List.of(allowed.profile())));
    }

    public record ApartmentView(String apartmentNumber, String roomNumber, Integer floor, Double area,
                                ApartmentStatus status, ApartmentType type) {}
}

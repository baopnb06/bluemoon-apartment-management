package com.example.demo.repository;

import com.example.demo.entity.ParkingRental;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ParkingRentalRepository extends JpaRepository<ParkingRental, Long> {
    List<ParkingRental> findByParkingLotIdOrderByStartsOnDesc(Long parkingLotId);

    List<ParkingRental> findByHouseholdIdOrderByStartsOnDesc(Long householdId);
}

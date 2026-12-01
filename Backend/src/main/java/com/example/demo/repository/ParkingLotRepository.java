package com.example.demo.repository;

import com.example.demo.entity.ParkingLot;
import com.example.demo.enums.ParkingLotStatus;
import com.example.demo.enums.VehicleType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;

public interface ParkingLotRepository extends JpaRepository<ParkingLot, Long> {
    Optional<ParkingLot> findByLotCode(String lotCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ParkingLot p where p.id = :id")
    Optional<ParkingLot> findForUpdate(long id);

    @Query("""
            select p from ParkingLot p
            where (:query is null or locate(:query, p.lotCode) > 0 or locate(:query, p.location) > 0)
              and (:type is null or p.vehicleType = :type)
              and (:status is null or p.status = :status)
              and (:freeOnly = false or (
                p.status = com.example.demo.enums.ParkingLotStatus.AVAILABLE
                and not exists (select 1 from ParkingRental r where r.parkingLotId = p.id
                  and r.status <> com.example.demo.enums.ParkingRentalStatus.CANCELLED
                  and (:until is null or r.startsOn < :until)
                  and (r.endsOn is null or r.endsOn > :from))))
            order by p.lotCode, p.id
            """)
    Page<ParkingLot> search(String query, VehicleType type, ParkingLotStatus status,
                            LocalDate from, LocalDate until, boolean freeOnly, Pageable page);
}

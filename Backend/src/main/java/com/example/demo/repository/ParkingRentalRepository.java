package com.example.demo.repository;

import com.example.demo.entity.ParkingRental;
import com.example.demo.enums.ParkingRentalStatus;
import com.example.demo.enums.VehicleType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ParkingRentalRepository extends JpaRepository<ParkingRental, Long> {
    List<ParkingRental> findByParkingLotIdOrderByStartsOnDesc(Long parkingLotId);

    List<ParkingRental> findByHouseholdIdOrderByStartsOnDesc(Long householdId);

    interface Context {
        Long getVehicleId();
        Long getParkingLotId();
    }

    interface Row {
        ParkingRental getRental();
        String getLotCode();
        String getLicensePlate();
        String getHouseholdCode();
    }

    String DISPLAY = """
            select r as rental, p.lotCode as lotCode, v.licensePlate as licensePlate, h.householdCode as householdCode
            from ParkingRental r join ParkingLot p on p.id = r.parkingLotId
            join Vehicle v on v.id = r.vehicleId join Household h on h.id = r.householdId
            """;

    @Query(DISPLAY + " where r.id = :id")
    Optional<Row> detail(long id);

    @Query(value = DISPLAY + """
            where (:query is null or locate(:query, p.lotCode) > 0 or locate(:query, h.householdCode) > 0
                or locate(:plate, v.licensePlate) > 0)
              and (:lot is null or r.parkingLotId = :lot)
              and (:household is null or r.householdId = :household)
              and (:status is null or r.status = :status)
            order by r.startsOn desc, r.id desc
            """, countQuery = """
            select count(r) from ParkingRental r join ParkingLot p on p.id = r.parkingLotId
            join Vehicle v on v.id = r.vehicleId join Household h on h.id = r.householdId
            where (:query is null or locate(:query, p.lotCode) > 0 or locate(:query, h.householdCode) > 0
                or locate(:plate, v.licensePlate) > 0)
              and (:lot is null or r.parkingLotId = :lot)
              and (:household is null or r.householdId = :household)
              and (:status is null or r.status = :status)
            """)
    Page<Row> search(String query, String plate, Long lot, Long household, ParkingRentalStatus status, Pageable page);

    @Query("""
            select r.vehicleId as vehicleId, r.parkingLotId as parkingLotId
            from ParkingRental r where r.id = :id
            """)
    Optional<Context> context(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ParkingRental r where r.id = :id")
    Optional<ParkingRental> findForUpdate(long id);

    @Query("""
            select distinct r.parkingLotId from ParkingRental r where r.parkingLotId in :lots
              and r.status <> com.example.demo.enums.ParkingRentalStatus.CANCELLED
              and (:until is null or r.startsOn < :until) and (r.endsOn is null or r.endsOn > :from)
            """)
    List<Long> occupiedLots(Collection<Long> lots, LocalDate from, LocalDate until);

    interface FeeVehicleCount {
        Long getHouseholdId();
        String getHouseholdCode();
        Long getApartmentId();
        String getApartmentNumber();
        VehicleType getVehicleType();
        long getQuantity();
    }

    @Query("""
            select h.id as householdId, h.householdCode as householdCode, a.id as apartmentId,
                a.apartmentNumber as apartmentNumber, v.vehicleType as vehicleType, count(v) as quantity
            from Vehicle v join Household h on h.id = v.householdId
            join Apartment a on a.id = h.apartmentId
            where h.startDate <= :cutoff and (h.endDate is null or h.endDate > :cutoff)
              and v.registeredFrom <= :cutoff and (v.registeredUntil is null or v.registeredUntil > :cutoff)
              and exists (
                select 1 from ParkingRental r
                where r.vehicleId = v.id and r.householdId = h.id and r.vehicleType = v.vehicleType
                  and r.status in (com.example.demo.enums.ParkingRentalStatus.ACTIVE,
                                   com.example.demo.enums.ParkingRentalStatus.ENDED)
                  and r.startsOn <= :cutoff and (r.endsOn is null or r.endsOn > :cutoff)
              )
            group by h.id, h.householdCode, a.id, a.apartmentNumber, v.vehicleType
            order by h.householdCode, h.id, v.vehicleType
            """)
    List<FeeVehicleCount> countFeeVehiclesByHousehold(LocalDate cutoff);

    String OVERLAP = """
             AND id <> ?4 AND status <> 'CANCELLED' AND (?3 IS NULL OR starts_on < ?3)
                AND (ends_on IS NULL OR ends_on > ?2) ORDER BY id LIMIT 1 FOR UPDATE
            """;

    @Query(value = "SELECT id FROM parking_rentals FORCE INDEX (ix_parking_rentals_lot_dates) WHERE parking_lot_id = ?1" + OVERLAP,
            nativeQuery = true)
    List<Long> lockLotOverlap(long lotId, LocalDate from, LocalDate until, long excludingId);

    @Query(value = "SELECT id FROM parking_rentals FORCE INDEX (ix_parking_rentals_vehicle_dates) WHERE vehicle_id = ?1" + OVERLAP,
            nativeQuery = true)
    List<Long> lockVehicleOverlap(long vehicleId, LocalDate from, LocalDate until, long excludingId);

    @Query(value = """
            SELECT id FROM parking_rentals WHERE parking_lot_id = :lotId ORDER BY id LIMIT 1 FOR UPDATE
            """, nativeQuery = true)
    List<Long> lockLotHistory(long lotId);

    @Query(value = """
            SELECT id FROM parking_rentals FORCE INDEX (ix_parking_rentals_household_dates)
            WHERE household_id = :householdId AND status <> 'CANCELLED'
              AND (starts_on < :newStart
                   OR (:newEnd IS NOT NULL AND (ends_on IS NULL OR ends_on > :newEnd)))
            ORDER BY id LIMIT 1 FOR UPDATE
            """, nativeQuery = true)
    List<Long> lockConflictingForHousehold(long householdId, LocalDate newStart, LocalDate newEnd);
}

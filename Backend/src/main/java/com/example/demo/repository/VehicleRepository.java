package com.example.demo.repository;

import com.example.demo.dto.VehicleDtos.HouseholdOption;
import com.example.demo.dto.VehicleDtos.MembershipOption;
import com.example.demo.entity.Vehicle;
import com.example.demo.enums.VehicleType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    List<Vehicle> findByHouseholdIdOrderByRegisteredFromDesc(Long householdId);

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
              and not exists (
                select 1 from Vehicle newer join Household owner on owner.id = newer.householdId
                where newer.licensePlate = v.licensePlate and newer.registeredFrom > v.registeredFrom
                  and newer.registeredFrom <= :cutoff and (newer.registeredUntil is null or newer.registeredUntil > :cutoff)
                  and owner.startDate <= :cutoff and (owner.endDate is null or owner.endDate > :cutoff)
              )
            group by h.id, h.householdCode, a.id, a.apartmentNumber, v.vehicleType
            order by h.householdCode, h.id, v.vehicleType
            """)
    List<FeeVehicleCount> countFeeVehiclesByHousehold(LocalDate cutoff);

    @Query("""
            select v from Vehicle v
            where (:plate is null or v.licensePlate like concat('%', :plate, '%'))
              and (:type is null or v.vehicleType = :type)
              and (:household is null or v.householdId = :household)
              and (:status is null
                or (:status = 'SCHEDULED' and v.registeredFrom > :today)
                or (:status = 'ACTIVE' and v.registeredFrom <= :today
                    and (v.registeredUntil is null or v.registeredUntil > :today))
                or (:status = 'ENDED' and v.registeredUntil <= :today))
            order by v.registeredFrom desc, v.id desc
            """)
    Page<Vehicle> search(String plate, VehicleType type, Long household, String status, LocalDate today, Pageable page);

    // At REPEATABLE READ this locks the entire plate prefix, including gaps for a plate with no rows.
    @Query(value = """
            SELECT v.* FROM vehicles v FORCE INDEX (uq_vehicles_plate_from)
            WHERE v.license_plate = :plate FOR UPDATE
            """, nativeQuery = true)
    List<Vehicle> lockPlateRegistrations(String plate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = :id")
    Optional<Vehicle> findForUpdate(long id);

    @Query("""
            select v from Vehicle v join Household h on h.id = v.householdId
            left join Membership m on m.id = v.registeredByMembershipId and m.householdId = h.id
            where v.householdId = :householdId and (:type is null or v.vehicleType = :type)
              and (:plate is null or locate(:plate, v.licensePlate) > 0)
              and v.registeredFrom <= :from and (v.registeredUntil is null or v.registeredUntil >= :until)
              and h.startDate <= :from and (h.endDate is null or h.endDate >= :until)
              and (v.registeredByMembershipId is null
                or (m.startDate <= :from and (m.endDate is null or m.endDate >= :until)))
            order by v.licensePlate, v.registeredFrom desc, v.id
            """)
    Page<Vehicle> eligibleForRental(long householdId, VehicleType type, String plate,
                                    LocalDate from, LocalDate until, Pageable page);

    // Locking read sees current rentals even at REPEATABLE READ.
    @Query(value = """
            SELECT id FROM parking_rentals FORCE INDEX (ix_parking_rentals_vehicle_dates)
            WHERE vehicle_id = :vehicleId AND status <> 'CANCELLED'
              AND (ends_on IS NULL OR ends_on > :registrationEnd)
            FOR UPDATE
            """, nativeQuery = true)
    List<Long> lockRentalsBeyondEnd(long vehicleId, LocalDate registrationEnd);

    @Query(value = """
            SELECT id FROM vehicles FORCE INDEX (ix_vehicles_household_dates)
            WHERE household_id = :householdId
              AND (registered_from < :newStart
                   OR (:newEnd IS NOT NULL AND (registered_until IS NULL OR registered_until > :newEnd)))
            ORDER BY id LIMIT 1 FOR UPDATE
            """, nativeQuery = true)
    List<Long> lockConflictingForHousehold(long householdId, LocalDate newStart, LocalDate newEnd);

    @Query(value = """
            SELECT id FROM vehicles
            WHERE registered_by_membership_id = :membershipId
              AND (registered_from < :newStart
                   OR (:newEnd IS NOT NULL AND (registered_until IS NULL OR registered_until > :newEnd)))
            ORDER BY id LIMIT 1 FOR UPDATE
            """, nativeQuery = true)
    List<Long> lockConflictingForMembership(long membershipId, LocalDate newStart, LocalDate newEnd);

    @Query("""
            select new com.example.demo.dto.VehicleDtos$HouseholdOption(h.id, h.householdCode,
                a.apartmentNumber, h.startDate, h.endDate)
            from Household h join Apartment a on a.id = h.apartmentId
            order by h.householdCode, h.id
            """)
    List<HouseholdOption> householdOptions();

    @Query("""
            select new com.example.demo.dto.VehicleDtos$MembershipOption(m.id, r.fullName, m.startDate, m.endDate)
            from Membership m join Resident r on r.id = m.residentId
            where m.householdId = :householdId
            order by r.fullName, m.startDate desc, m.id
            """)
    List<MembershipOption> membershipOptions(long householdId);
}

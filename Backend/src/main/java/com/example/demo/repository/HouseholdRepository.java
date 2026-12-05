package com.example.demo.repository;

import com.example.demo.entity.Household;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HouseholdRepository extends JpaRepository<Household, Long> {
    Optional<Household> findByHouseholdCode(String householdCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> lockInvoiceHousehold(@Param("id") Long id);

    interface UtilityHouseholdOption {
        Long getId();
        Long getApartmentId();
        String getHouseholdCode();
        String getApartmentNumber();
        LocalDate getStartDate();
        LocalDate getEndDate();
    }

    @Query("""
            select h.id as id, h.apartmentId as apartmentId, h.householdCode as householdCode, a.apartmentNumber as apartmentNumber,
                h.startDate as startDate, h.endDate as endDate
            from Household h join Apartment a on a.id = h.apartmentId
            where (:firstDay is null or (h.startDate <= :lastDay and (h.endDate is null or h.endDate > :firstDay)))
            order by h.householdCode, h.id
            """)
    List<UtilityHouseholdOption> utilityOptions(@Param("firstDay") LocalDate firstDay,
                                                @Param("lastDay") LocalDate lastDay);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> findForUtilityEntry(@Param("id") Long id);

    @Query("SELECT h FROM Household h WHERE h.startDate <= :effectiveDate "
            + "AND (h.endDate IS NULL OR h.endDate >= :effectiveDate) ORDER BY h.id")
    List<Household> findEffectiveOn(@Param("effectiveDate") LocalDate effectiveDate);
}

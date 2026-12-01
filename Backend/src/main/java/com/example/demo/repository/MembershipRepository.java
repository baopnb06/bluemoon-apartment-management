package com.example.demo.repository;

import com.example.demo.entity.Membership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface MembershipRepository extends JpaRepository<Membership, Long> {
    List<Membership> findByResidentIdOrderByStartDateDesc(Long residentId);

    boolean existsByResidentId(Long residentId);

    @Query("""
            SELECT DISTINCT h.id AS householdId, a.apartmentNumber AS apartmentNumber
            FROM Membership m JOIN Household h ON h.id = m.householdId
            JOIN Apartment a ON a.id = h.apartmentId
            WHERE m.residentId = :residentId
              AND m.startDate <= :today AND (m.endDate IS NULL OR m.endDate > :today)
              AND h.startDate <= :today AND (h.endDate IS NULL OR h.endDate > :today)
            """)
    List<ResidenceAccess> findCurrentAccess(Long residentId, LocalDate today);

    interface ResidenceAccess {
        Long getHouseholdId();
        String getApartmentNumber();
    }
}

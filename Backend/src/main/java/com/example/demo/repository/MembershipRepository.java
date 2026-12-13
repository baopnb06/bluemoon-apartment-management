package com.example.demo.repository;

import com.example.demo.entity.Membership;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MembershipRepository extends JpaRepository<Membership, Long> {
    List<Membership> findByResidentIdOrderByStartDateDesc(Long residentId);

    @Query("""
            SELECT r.id AS id, r.fullName AS fullName, r.email AS email,
                   m.primaryResidence AS primaryResidence, m.head AS head
            FROM Membership m JOIN Resident r ON r.id = m.residentId
            WHERE m.householdId = :householdId
              AND m.startDate <= :today AND (m.endDate IS NULL OR m.endDate > :today)
            ORDER BY m.primaryResidence DESC, m.head DESC, r.fullName ASC
            """)
    List<HouseholdResidentOption> findCurrentResidentsByHouseholdId(Long householdId, LocalDate today);

    @Query("""
            SELECT COUNT(m) > 0 FROM Membership m JOIN Household h ON h.id = m.householdId
            WHERE m.householdId = :householdId AND m.residentId = :residentId
              AND m.startDate <= :today AND (m.endDate IS NULL OR m.endDate > :today)
              AND h.startDate <= :today AND (h.endDate IS NULL OR h.endDate > :today)
            """)
    boolean existsCurrentMembership(Long householdId, Long residentId, LocalDate today);

    interface HouseholdResidentOption {
        Long getId();
        String getFullName();
        String getEmail();
        boolean getPrimaryResidence();
        boolean getHead();
    }

    boolean existsByResidentId(Long residentId);

    @Query("select m.householdId from Membership m where m.id = :id")
    Optional<Long> findHouseholdId(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Membership m WHERE m.id = :id")
    Optional<Membership> findLockedById(@Param("id") Long id);

    List<Membership> findByHouseholdIdOrderByStartDateAscIdAsc(Long householdId);

    @Query("SELECT m FROM Membership m WHERE m.residentId = :residentId AND m.primaryResidence = true ORDER BY m.startDate ASC, m.id ASC")
    List<Membership> findPrimaryByResidentId(@Param("residentId") Long residentId);

    interface MemberRow {
        Membership getMembership();
        String getFullName();
        String getPhone();
        String getEmail();
    }

    @Query("""
            SELECT m AS membership, r.fullName AS fullName, r.phone AS phone, r.email AS email
            FROM Membership m JOIN Resident r ON r.id = m.residentId
            WHERE m.householdId IN :householdIds
            ORDER BY CASE WHEN m.endDate IS NULL THEN 0 ELSE 1 END,
                     CASE WHEN m.head = true THEN 0 ELSE 1 END,
                     m.startDate DESC, m.id DESC
            """)
    List<MemberRow> findRowsByHouseholdIdIn(@Param("householdIds") Collection<Long> householdIds);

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

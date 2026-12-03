package com.example.demo.repository;

import com.example.demo.entity.Household;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.time.LocalDate;
import java.util.List;

public interface HouseholdRepository extends JpaRepository<Household, Long> {
    Optional<Household> findByHouseholdCode(String householdCode);

    @Query("SELECT h FROM Household h WHERE h.startDate <= :effectiveDate "
            + "AND (h.endDate IS NULL OR h.endDate >= :effectiveDate) ORDER BY h.id")
    List<Household> findEffectiveOn(@Param("effectiveDate") LocalDate effectiveDate);
}

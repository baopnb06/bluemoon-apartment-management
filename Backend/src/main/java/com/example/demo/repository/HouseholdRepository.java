package com.example.demo.repository;

import com.example.demo.entity.Household;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HouseholdRepository extends JpaRepository<Household, Long> {
    Optional<Household> findByHouseholdCode(String householdCode);

    Optional<Household> findByHouseholdCodeIgnoreCase(String householdCode);

    @Query("select h.apartmentId from Household h where h.id = :id")
    Optional<Long> findApartmentId(@Param("id") long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> findLockedById(@Param("id") Long id);

    List<Household> findByApartmentIdOrderByStartDateAscIdAsc(Long apartmentId);

    interface HouseholdRow {
        Household getHousehold();
        String getApartmentNumber();
    }

    String SEARCH_BASE = """
            from Household h join Apartment a on a.id = h.apartmentId
            where (:apartmentId is null or h.apartmentId = :apartmentId)
              and (:status is null
                   or (:status = 'SCHEDULED' and h.startDate > :today)
                   or (:status = 'ACTIVE' and h.startDate <= :today
                       and (h.endDate is null or h.endDate > :today))
                   or (:status = 'ENDED' and h.endDate is not null and h.endDate <= :today))
              and (:query is null
                   or locate(lower(:query), lower(h.householdCode)) > 0
                   or locate(lower(:query), lower(a.apartmentNumber)) > 0
                   or locate(lower(:query), lower(coalesce(h.contactPhone, ''))) > 0
                   or exists (
                       select 1 from Membership m join Resident r on r.id = m.residentId
                       where m.householdId = h.id and locate(lower(:query), lower(r.fullName)) > 0
                   ))
            """;

    @Query(value = "select h as household, a.apartmentNumber as apartmentNumber " + SEARCH_BASE
            + " order by case when h.endDate is null then 0 else 1 end, h.startDate desc, h.id desc",
            countQuery = "select count(h) " + SEARCH_BASE)
    Page<HouseholdRow> search(@Param("query") String query,
                              @Param("apartmentId") Long apartmentId,
                              @Param("status") String status,
                              @Param("today") LocalDate today,
                              Pageable page);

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

    String EFFECTIVE_ON = "h.startDate <= :effectiveDate AND (h.endDate IS NULL OR h.endDate > :effectiveDate)";

    @Query("SELECT h FROM Household h WHERE " + EFFECTIVE_ON + " ORDER BY h.id")
    List<Household> findEffectiveOn(@Param("effectiveDate") LocalDate effectiveDate);

    @Query("select count(h) > 0 from Household h where h.apartmentId = :apartmentId and " + EFFECTIVE_ON)
    boolean hasEffectiveHousehold(@Param("apartmentId") Long apartmentId, @Param("effectiveDate") LocalDate effectiveDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.apartmentId = :apartmentId and " + EFFECTIVE_ON)
    List<Household> findEffectiveForApartment(Long apartmentId, LocalDate effectiveDate);
}

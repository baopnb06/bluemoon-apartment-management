package com.example.demo.repository;
import com.example.demo.entity.Apartment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
    boolean existsByApartmentNumber(String apartmentNumber);
    @Query("SELECT a FROM Apartment a WHERE a.apartmentNumber = :apartmentNumber")
    Apartment findByApartmentNumber(@Param("apartmentNumber") String apartmentNumber);
    Optional<Apartment> findById(Long apartmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Apartment a WHERE a.id = :id")
    Optional<Apartment> findLockedById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Apartment a where a.apartmentNumber = :number")
    Optional<Apartment> findLockedByNumber(@Param("number") String number);

    List<Apartment> findAllByOrderByApartmentNumberAscIdAsc();
    List<Apartment> findByFloor(Integer floorNumber);
    List<Apartment> findByFloorIn(List<Integer> floors);
}

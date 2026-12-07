package com.example.demo.repository;

import com.example.demo.entity.ApartmentRoom;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApartmentRoomRepository extends JpaRepository<ApartmentRoom, Long> {
    List<ApartmentRoom> findByApartmentIdOrderByRoomCode(Long apartmentId);
    boolean existsByApartmentId(Long apartmentId);
    boolean existsByApartmentIdAndRoomCodeIgnoreCase(Long apartmentId, String roomCode);
    boolean existsByApartmentIdAndRoomCodeIgnoreCaseAndIdNot(Long apartmentId, String roomCode, Long id);
}

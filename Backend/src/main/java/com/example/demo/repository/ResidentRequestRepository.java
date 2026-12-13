package com.example.demo.repository;

import com.example.demo.entity.ResidentRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ResidentRequestRepository extends JpaRepository<ResidentRequest, Long> {
    Optional<ResidentRequest> findByIdAndResidentId(Long id, Long residentId);

    Optional<ResidentRequest> findByRequestKeyAndResidentId(String requestKey, Long residentId);

    List<ResidentRequest> findByResidentIdOrderByCreatedAtDescIdDesc(Long residentId);
}

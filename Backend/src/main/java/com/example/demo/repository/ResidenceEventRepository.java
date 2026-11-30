package com.example.demo.repository;

import com.example.demo.entity.ResidenceEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ResidenceEventRepository extends JpaRepository<ResidenceEvent, Long> {
    List<ResidenceEvent> findByMembershipIdOrderByEffectiveFromDesc(Long membershipId);
}

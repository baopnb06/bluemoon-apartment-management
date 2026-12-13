package com.example.demo.repository;

import com.example.demo.entity.ResidenceEvent;
import com.example.demo.enums.ResidenceEventType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ResidenceEventRepository extends JpaRepository<ResidenceEvent, Long> {
    List<ResidenceEvent> findByMembershipIdOrderByEffectiveFromDesc(Long membershipId);

    @Query("""
            select distinct e.membershipId from ResidenceEvent e
            where e.membershipId in :ids and e.eventType in :types
            """)
    List<Long> findMembershipIdsWithEvents(Collection<Long> ids, Collection<ResidenceEventType> types);

    @Query(value = """
            SELECT id FROM residence_events FORCE INDEX (ix_residence_events_membership_date)
            WHERE membership_id = :membershipId
              AND (effective_from < :newStart
                   OR (:newEnd IS NOT NULL AND (effective_from >= :newEnd
                       OR (effective_to IS NOT NULL AND effective_to > :newEnd))))
            ORDER BY id LIMIT 1 FOR UPDATE
            """, nativeQuery = true)
    List<Long> lockConflictingForMembership(long membershipId, LocalDate newStart, LocalDate newEnd);
}

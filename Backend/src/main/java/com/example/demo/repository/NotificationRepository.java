package com.example.demo.repository;

import com.example.demo.entity.Notification;
import com.example.demo.entity.Resident;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByResidentOrderByCreatedAtDesc(Resident resident);
    int countByResidentAndReadFalse(Resident resident);

    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.read = true, n.readAt = :readAt WHERE n.resident = :resident AND n.read = false")
    void markAllAsRead(@Param("resident") Resident resident, @Param("readAt") LocalDateTime readAt);

    List<Notification> findByResidentAndReadFalse(Resident resident);

    List<Notification> findByResidentIdOrderByCreatedAtDescIdDesc(Long residentId);

    int countByResidentIdAndReadFalse(Long residentId);

    Optional<Notification> findByIdAndResidentId(Long id, Long residentId);

    boolean existsByResidentIdAndBillId(Long residentId, Long billId);

    boolean existsByResidentIdAndLinkHeader(Long residentId, String linkHeader);

    @Query("SELECT n.resident.id FROM Notification n WHERE n.billId = :billId")
    Set<Long> findResidentIdsByBillId(@Param("billId") Long billId);

    @Query("SELECT n.resident.id FROM Notification n WHERE n.linkHeader = :linkHeader")
    Set<Long> findResidentIdsByLinkHeader(@Param("linkHeader") String linkHeader);

    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.read = true, n.readAt = :readAt WHERE n.resident.id = :residentId AND n.read = false")
    int markAllAsReadByResidentId(@Param("residentId") Long residentId, @Param("readAt") LocalDateTime readAt);

}

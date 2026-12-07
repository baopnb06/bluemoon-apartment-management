package com.example.demo.repository;

import com.example.demo.entity.Invoice;
import com.example.demo.enums.InvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

    List<Invoice> findByHouseholdIdOrderByCreatedAtDesc(Long householdId);

    List<Invoice> findByHouseholdIdInOrderByCreatedAtDescIdDesc(java.util.Collection<Long> householdIds);

    @Query("""
            SELECT i FROM Invoice i JOIN Household h ON h.id = i.householdId
            JOIN Apartment a ON a.id = i.apartmentId
            WHERE (:householdId IS NULL OR i.householdId = :householdId)
              AND (:apartmentId IS NULL OR i.apartmentId = :apartmentId)
              AND (:status IS NULL OR i.status = :status)
              AND (:billingMonth IS NULL OR EXISTS (
                  SELECT b.id FROM Bill b JOIN FeeCampaign c ON c.id = b.campaignId
                  WHERE b.billingInvoiceId = i.id AND c.billingMonth = :billingMonth))
              AND (:q IS NULL OR LOWER(i.invoiceNumber) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(h.householdCode) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(a.apartmentNumber) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY i.createdAt DESC, i.id DESC
            """)
    List<Invoice> search(@Param("householdId") Long householdId, @Param("apartmentId") Long apartmentId,
                         @Param("status") InvoiceStatus status, @Param("billingMonth") java.time.LocalDate billingMonth,
                         @Param("q") String q);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Invoice i WHERE i.id = :id")
    Optional<Invoice> findLockedById(@Param("id") Long id);
}

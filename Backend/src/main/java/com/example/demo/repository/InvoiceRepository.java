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

    @Query(value = """
            SELECT i.* FROM invoices i JOIN households h ON h.id = i.household_id
            JOIN apartments a ON a.id = i.apartment_id
            WHERE (:householdId IS NULL OR i.household_id = :householdId)
              AND (:apartmentId IS NULL OR i.apartment_id = :apartmentId)
              AND (:status IS NULL OR i.status = :status)
              AND (:billingMonth IS NULL OR EXISTS (
                  SELECT 1 FROM bills b JOIN fee_campaigns c ON c.id = b.campaign_id
                  WHERE b.billing_invoice_id = i.id AND c.billing_month = :billingMonth
              ) OR EXISTS (
                  SELECT 1 FROM cancelled_invoice_lines l WHERE l.invoice_id = i.id AND l.billing_month = :billingMonth))
              AND (:q IS NULL OR LOWER(i.invoice_number) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(h.household_code) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(a.apartment_number) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY i.created_at DESC, i.id DESC
            """, nativeQuery = true)
    List<Invoice> search(@Param("householdId") Long householdId, @Param("apartmentId") Long apartmentId,
                         @Param("status") String status, @Param("billingMonth") java.time.LocalDate billingMonth,
                         @Param("q") String q);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Invoice i WHERE i.id = :id")
    Optional<Invoice> findLockedById(@Param("id") Long id);
}

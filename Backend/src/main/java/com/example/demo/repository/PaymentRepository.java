package com.example.demo.repository;

import com.example.demo.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    boolean existsByBillId(Long billId);

    boolean existsByInvoiceId(Long invoiceId);

    List<Payment> findByBillIdOrderById(Long billId);

    List<Payment> findByBillIdInOrderByBillIdAscIdAsc(List<Long> billIds);

    List<Payment> findByInvoiceIdOrderById(Long invoiceId);

    List<Payment> findByPayerResidentIdOrderByPaidAtDesc(Long payerResidentId);

    List<Payment> findByPayerResidentIdOrderByPaidAtDescIdDesc(Long payerResidentId);

    List<Payment> findByInvoiceIdInOrderByPaidAtDescIdDesc(java.util.Collection<Long> invoiceIds);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.idempotencyKey = :key")
    Optional<Payment> findLockedByIdempotencyKey(@Param("key") String key);

    List<Payment> findByStatusOrderByPaidAtDescIdDesc(com.example.demo.enums.PaymentStatus status, Pageable pageable);
}

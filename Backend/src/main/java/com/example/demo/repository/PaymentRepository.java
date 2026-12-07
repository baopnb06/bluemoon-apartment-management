package com.example.demo.repository;

import com.example.demo.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByBillIdOrderById(Long billId);

    List<Payment> findByBillIdInOrderByBillIdAscIdAsc(List<Long> billIds);

    List<Payment> findByInvoiceIdOrderById(Long invoiceId);

    List<Payment> findByPayerResidentIdOrderByPaidAtDesc(Long payerResidentId);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
}

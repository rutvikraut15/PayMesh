package com.paymesh.payment;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByTransactionId(String transactionId);

    List<Payment> findByStatusAndRetryableTrueOrderByNextRetryAtAsc(PaymentStatus status);

    List<Payment> findByStatus(PaymentStatus status);

    List<Payment> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);

    List<Payment> findByCreatedAtBetweenOrderByCreatedAtAsc(Instant from, Instant to);

    long countByStatus(PaymentStatus status);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status IN :statuses")
    BigDecimal sumAmountByStatusIn(@Param("statuses") List<PaymentStatus> statuses);

    @Query("SELECT COALESCE(SUM(p.refundedAmount), 0) FROM Payment p")
    BigDecimal sumRefundedAmount();

    @Query("""
            SELECT p FROM Payment p JOIN p.customer c
            WHERE (:status IS NULL OR p.status = :status)
              AND (:method IS NULL OR p.paymentMethod = :method)
              AND (:customerId IS NULL OR c.id = :customerId)
              AND (:from IS NULL OR p.createdAt >= :from)
              AND (:to IS NULL OR p.createdAt <= :to)
              AND (:search IS NULL OR LOWER(p.transactionId) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.idempotencyKey) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.email) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.description) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Payment> search(
            @Param("status") PaymentStatus status,
            @Param("method") Payment.PaymentMethod method,
            @Param("customerId") UUID customerId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("search") String search,
            Pageable pageable
    );
}

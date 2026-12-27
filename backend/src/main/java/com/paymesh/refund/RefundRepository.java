package com.paymesh.refund;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefundRepository extends JpaRepository<Refund, UUID> {
    Optional<Refund> findByIdempotencyKey(String idempotencyKey);
    List<Refund> findByPaymentIdOrderByCreatedAtDesc(UUID paymentId);

    @Query("SELECT COALESCE(SUM(r.amount), 0) FROM Refund r WHERE r.status = 'SUCCEEDED'")
    BigDecimal sumSucceededRefunds();

    @Query("""
            SELECT r FROM Refund r JOIN r.payment p JOIN p.customer c
            WHERE (:status IS NULL OR r.status = :status)
              AND (:paymentId IS NULL OR p.id = :paymentId)
              AND (:search IS NULL OR LOWER(r.refundRef) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(p.transactionId) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(r.reason) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<Refund> search(
            @Param("status") Refund.Status status,
            @Param("paymentId") UUID paymentId,
            @Param("search") String search,
            Pageable pageable
    );
}

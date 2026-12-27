package com.paymesh.events;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, UUID> {
    List<PaymentEvent> findTop50ByStatusOrderByCreatedAtAsc(PaymentEvent.Status status);
    List<PaymentEvent> findByAggregateIdOrderByCreatedAtAsc(UUID aggregateId);
    long countByStatus(PaymentEvent.Status status);
}

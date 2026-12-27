package com.paymesh.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.lang.Nullable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OutboxService {

    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);

    private final PaymentEventRepository repository;
    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final boolean kafkaEnabled;
    private final boolean publisherEnabled;
    private final String topic;

    public OutboxService(
            PaymentEventRepository repository,
            ObjectMapper objectMapper,
            @Nullable KafkaTemplate<String, String> kafkaTemplate,
            @Value("${paymesh.kafka.enabled:false}") boolean kafkaEnabled,
            @Value("${paymesh.simulation.outbox-publisher-enabled:true}") boolean publisherEnabled,
            @Value("${paymesh.kafka.topics.payment-events:paymesh.payment.events}") String topic
    ) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.kafkaEnabled = kafkaEnabled;
        this.publisherEnabled = publisherEnabled;
        this.topic = topic;
    }

    @Transactional
    public PaymentEvent enqueue(String aggregateType, UUID aggregateId, String eventType, Map<String, Object> payload) {
        PaymentEvent event = new PaymentEvent();
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setEventType(eventType);
        event.setStatus(PaymentEvent.Status.PENDING);
        try {
            event.setPayloadJson(objectMapper.writeValueAsString(payload));
        } catch (Exception ex) {
            event.setPayloadJson("{\"error\":\"serialization_failed\"}");
        }
        return repository.save(event);
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void publishPending() {
        if (!publisherEnabled) return;
        List<PaymentEvent> pending = repository.findTop50ByStatusOrderByCreatedAtAsc(PaymentEvent.Status.PENDING);
        for (PaymentEvent event : pending) {
            try {
                if (kafkaEnabled && kafkaTemplate != null) {
                    kafkaTemplate.send(topic, event.getAggregateId().toString(), event.getPayloadJson()).get();
                } else {
                    log.debug("[SIMULATION OUTBOX] Dispatched {} for {} {}", event.getEventType(), event.getAggregateType(), event.getAggregateId());
                }
                event.setStatus(PaymentEvent.Status.PUBLISHED);
                event.setPublishedAt(Instant.now());
            } catch (Exception ex) {
                log.warn("Failed to publish outbox event {}: {}", event.getId(), ex.getMessage());
                event.setPublishAttempts(event.getPublishAttempts() + 1);
                if (event.getPublishAttempts() >= 5) {
                    event.setStatus(PaymentEvent.Status.FAILED);
                }
            }
            repository.save(event);
        }
    }
}

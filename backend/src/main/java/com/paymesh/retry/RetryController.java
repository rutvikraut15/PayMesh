package com.paymesh.retry;

import com.paymesh.payment.Payment;
import com.paymesh.payment.PaymentRepository;
import com.paymesh.payment.PaymentService;
import com.paymesh.payment.PaymentStatus;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/retries")
@Tag(name = "Retries", description = "Failed payment monitoring and retry operations")
public class RetryController {

    private static final Logger log = LoggerFactory.getLogger(RetryController.class);

    public record RetryOverviewDto(
            long totalFailed,
            long retryEligible,
            long permanentlyFailed,
            List<PaymentService.PaymentDto> failedPayments
    ) {}

    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;
    private final boolean schedulerEnabled;

    public RetryController(
            PaymentRepository paymentRepository,
            PaymentService paymentService,
            @Value("${paymesh.simulation.retry-scheduler-enabled:true}") boolean schedulerEnabled
    ) {
        this.paymentRepository = paymentRepository;
        this.paymentService = paymentService;
        this.schedulerEnabled = schedulerEnabled;
    }

    @GetMapping
    public RetryOverviewDto overview() {
        List<Payment> failed = paymentRepository.findByStatus(PaymentStatus.FAILED);
        long eligible = failed.stream()
                .filter(p -> p.isRetryable() && p.getRetryCount() < p.getMaxRetries())
                .count();
        long permanent = failed.size() - eligible;
        List<PaymentService.PaymentDto> dtos = failed.stream()
                .sorted((a, b) -> b.getUpdatedAt().compareTo(a.getUpdatedAt()))
                .map(PaymentService.PaymentDto::from)
                .toList();
        return new RetryOverviewDto(failed.size(), eligible, permanent, dtos);
    }

    /**
     * Background scheduler for exponential backoff retry recovery.
     * Safe across restarts because nextRetryAt is persisted in the database.
     */
    @Scheduled(fixedDelay = 30000)
    public void processDueRetries() {
        if (!schedulerEnabled) return;
        List<Payment> due = paymentRepository.findByStatusAndRetryableTrueOrderByNextRetryAtAsc(PaymentStatus.FAILED);
        Instant now = Instant.now();
        for (Payment p : due) {
            if (p.getNextRetryAt() != null && p.getNextRetryAt().isBefore(now) && p.getRetryCount() < p.getMaxRetries()) {
                try {
                    log.info("Auto-retrying eligible failed payment {} (attempt {}/{})",
                            p.getTransactionId(), p.getRetryCount() + 1, p.getMaxRetries());
                    paymentService.retryPayment(p.getId());
                } catch (Exception ex) {
                    log.warn("Auto-retry skipped for {}: {}", p.getTransactionId(), ex.getMessage());
                }
            }
        }
    }
}

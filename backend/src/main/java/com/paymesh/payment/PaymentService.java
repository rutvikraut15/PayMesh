package com.paymesh.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymesh.account.Account;
import com.paymesh.account.AccountRepository;
import com.paymesh.account.AccountService;
import com.paymesh.audit.AuditService;
import com.paymesh.common.PageResponse;
import com.paymesh.common.PayMeshException;
import com.paymesh.customer.Customer;
import com.paymesh.customer.CustomerService;
import com.paymesh.events.OutboxService;
import com.paymesh.idempotency.IdempotencyRecord;
import com.paymesh.idempotency.IdempotencyService;
import com.paymesh.ledger.LedgerEntry;
import com.paymesh.ledger.LedgerService;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {

    public record PaymentDto(
            UUID id,
            String transactionId,
            String idempotencyKey,
            UUID customerId,
            String customerName,
            String customerEmail,
            UUID sourceAccountId,
            String sourceAccountNumber,
            BigDecimal amount,
            BigDecimal refundedAmount,
            BigDecimal remainingRefundable,
            String currency,
            Payment.PaymentMethod paymentMethod,
            PaymentStatus status,
            Payment.SimulationOutcome simulationOutcome,
            String description,
            String failureReason,
            String failureCode,
            boolean retryable,
            int retryCount,
            int maxRetries,
            Instant nextRetryAt,
            Instant processedAt,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static PaymentDto from(Payment p) {
            return new PaymentDto(
                    p.getId(),
                    p.getTransactionId(),
                    p.getIdempotencyKey(),
                    p.getCustomer().getId(),
                    p.getCustomer().getName(),
                    p.getCustomer().getEmail(),
                    p.getSourceAccount().getId(),
                    p.getSourceAccount().getAccountNumber(),
                    p.getAmount(),
                    p.getRefundedAmount(),
                    p.getRemainingRefundable(),
                    p.getCurrency(),
                    p.getPaymentMethod(),
                    p.getStatus(),
                    p.getSimulationOutcome(),
                    p.getDescription(),
                    p.getFailureReason(),
                    p.getFailureCode(),
                    p.isRetryable(),
                    p.getRetryCount(),
                    p.getMaxRetries(),
                    p.getNextRetryAt(),
                    p.getProcessedAt(),
                    p.getCreatedAt(),
                    p.getUpdatedAt()
            );
        }
    }

    public record PaymentAttemptDto(
            UUID id,
            int attemptNumber,
            PaymentStatus outcomeStatus,
            String processorCode,
            String processorMessage,
            long durationMs,
            boolean retryTriggered,
            Instant createdAt
    ) {
        public static PaymentAttemptDto from(PaymentAttempt a) {
            return new PaymentAttemptDto(
                    a.getId(), a.getAttemptNumber(), a.getOutcomeStatus(),
                    a.getProcessorCode(), a.getProcessorMessage(),
                    a.getDurationMs(), a.isRetryTriggered(), a.getCreatedAt()
            );
        }
    }

    public record CreatePaymentRequest(
            @NotNull UUID customerId,
            UUID sourceAccountId,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotBlank @Size(min = 3, max = 3) String currency,
            @NotNull Payment.PaymentMethod paymentMethod,
            @Size(max = 300) String description,
            @NotBlank @Size(min = 4, max = 128) String idempotencyKey,
            Payment.SimulationOutcome simulationOutcome,
            Boolean processImmediately
    ) {}

    public record CreatePaymentResult(PaymentDto payment, boolean replayed) {}

    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final CustomerService customerService;
    private final AccountService accountService;
    private final AccountRepository accountRepository;
    private final IdempotencyService idempotencyService;
    private final PaymentStateTransitionService transitionService;
    private final SimulatedPaymentProcessor processor;
    private final LedgerService ledgerService;
    private final OutboxService outboxService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentAttemptRepository attemptRepository,
            CustomerService customerService,
            AccountService accountService,
            AccountRepository accountRepository,
            IdempotencyService idempotencyService,
            PaymentStateTransitionService transitionService,
            SimulatedPaymentProcessor processor,
            LedgerService ledgerService,
            OutboxService outboxService,
            AuditService auditService,
            ObjectMapper objectMapper
    ) {
        this.paymentRepository = paymentRepository;
        this.attemptRepository = attemptRepository;
        this.customerService = customerService;
        this.accountService = accountService;
        this.accountRepository = accountRepository;
        this.idempotencyService = idempotencyService;
        this.transitionService = transitionService;
        this.processor = processor;
        this.ledgerService = ledgerService;
        this.outboxService = outboxService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CreatePaymentResult createPayment(CreatePaymentRequest req) {
        String key = req.idempotencyKey().trim();
        BigDecimal normalizedAmount = req.amount().setScale(4, RoundingMode.HALF_UP);
        String currency = req.currency().trim().toUpperCase();
        Payment.SimulationOutcome outcome = req.simulationOutcome() != null
                ? req.simulationOutcome()
                : Payment.SimulationOutcome.SUCCESS;

        String canonicalPayload = String.join("|",
                req.customerId().toString(),
                req.sourceAccountId() != null ? req.sourceAccountId().toString() : "AUTO",
                normalizedAmount.toPlainString(),
                currency,
                req.paymentMethod().name(),
                outcome.name(),
                req.description() != null ? req.description().trim() : ""
        );
        String requestHash = idempotencyService.computeHash(canonicalPayload);

        Optional<IdempotencyRecord> existing = idempotencyService.checkExisting(key, requestHash);
        if (existing.isPresent() && existing.get().getResourceId() != null) {
            Payment replayed = requireEntity(existing.get().getResourceId());
            return new CreatePaymentResult(PaymentDto.from(replayed), true);
        }

        IdempotencyRecord idemRecord = idempotencyService.start(key, requestHash, "PAYMENT");

        Customer customer = customerService.requireEntity(req.customerId());
        Account sourceAccount;
        if (req.sourceAccountId() != null) {
            sourceAccount = accountService.requireEntity(req.sourceAccountId());
        } else {
            sourceAccount = accountRepository.findByCustomerId(customer.getId()).stream()
                    .filter(a -> a.getStatus() == Account.Status.ACTIVE && a.getCurrency().equalsIgnoreCase(currency))
                    .findFirst()
                    .orElseThrow(() -> PayMeshException.badRequest("NO_SOURCE_ACCOUNT",
                            "Customer has no active " + currency + " account. Please create or specify an account."));
        }

        if (!sourceAccount.getCurrency().equalsIgnoreCase(currency)) {
            throw PayMeshException.badRequest("CURRENCY_MISMATCH",
                    "Source account currency (" + sourceAccount.getCurrency() + ") does not match payment currency (" + currency + ").");
        }
        if (sourceAccount.getStatus() != Account.Status.ACTIVE) {
            throw PayMeshException.unprocessable("ACCOUNT_INACTIVE", "Source account is not active.");
        }

        Payment payment = new Payment();
        payment.setTransactionId("tx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14).toUpperCase());
        payment.setIdempotencyKey(key);
        payment.setCustomer(customer);
        payment.setSourceAccount(sourceAccount);
        payment.setAmount(normalizedAmount);
        payment.setRefundedAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        payment.setCurrency(currency);
        payment.setPaymentMethod(req.paymentMethod());
        payment.setStatus(PaymentStatus.CREATED);
        payment.setSimulationOutcome(outcome);
        payment.setDescription(req.description() != null ? req.description().trim() : null);
        payment.setMaxRetries(3);
        payment = paymentRepository.saveAndFlush(payment);

        auditService.record("PAYMENT_CREATED", "PAYMENT", payment.getId().toString(),
                "Created payment " + payment.getTransactionId() + " for " + normalizedAmount + " " + currency
                        + " (" + customer.getName() + ")", "INFO");

        outboxService.enqueue("PAYMENT", payment.getId(), "PAYMENT_CREATED", Map.of(
                "paymentId", payment.getId().toString(),
                "transactionId", payment.getTransactionId(),
                "amount", normalizedAmount.toPlainString(),
                "currency", currency,
                "status", payment.getStatus().name()
        ));

        if (Boolean.TRUE.equals(req.processImmediately())) {
            payment = executeProcessing(payment, false);
        }

        PaymentDto dto = PaymentDto.from(payment);
        try {
            idempotencyService.complete(idemRecord, payment.getId(), 201, objectMapper.writeValueAsString(dto));
        } catch (Exception ex) {
            idempotencyService.complete(idemRecord, payment.getId(), 201, "{\"id\":\"" + payment.getId() + "\"}");
        }
        return new CreatePaymentResult(dto, false);
    }

    @Transactional
    public PaymentDto processPayment(UUID id) {
        Payment payment = requireEntity(id);
        return PaymentDto.from(executeProcessing(payment, false));
    }

    @Transactional
    public PaymentDto retryPayment(UUID id) {
        Payment payment = requireEntity(id);
        if (payment.getStatus() != PaymentStatus.FAILED) {
            throw PayMeshException.unprocessable("NOT_FAILED", "Only FAILED payments can be retried.");
        }
        if (!payment.isRetryable()) {
            throw PayMeshException.unprocessable("NON_RETRYABLE",
                    "This failure (" + payment.getFailureCode() + ") is classified as non-retryable.");
        }
        if (payment.getRetryCount() >= payment.getMaxRetries()) {
            throw PayMeshException.unprocessable("MAX_RETRIES_EXCEEDED",
                    "Maximum retry attempts (" + payment.getMaxRetries() + ") reached.");
        }
        payment.setRetryCount(payment.getRetryCount() + 1);
        payment.setNextRetryAt(null);
        return PaymentDto.from(executeProcessing(payment, true));
    }

    @Transactional
    public PaymentDto cancelPayment(UUID id) {
        Payment payment = requireEntity(id);
        transitionService.validateTransition(payment.getStatus(), PaymentStatus.CANCELLED);
        payment.setStatus(PaymentStatus.CANCELLED);
        payment.setRetryable(false);
        payment.setNextRetryAt(null);
        payment = paymentRepository.save(payment);
        auditService.record("PAYMENT_CANCELLED", "PAYMENT", payment.getId().toString(),
                "Cancelled payment " + payment.getTransactionId(), "WARN");
        outboxService.enqueue("PAYMENT", payment.getId(), "PAYMENT_CANCELLED", Map.of(
                "paymentId", payment.getId().toString(),
                "transactionId", payment.getTransactionId(),
                "status", payment.getStatus().name()
        ));
        return PaymentDto.from(payment);
    }

    private Payment executeProcessing(Payment payment, boolean isRetry) {
        transitionService.validateTransition(payment.getStatus(), PaymentStatus.PROCESSING);
        payment.setStatus(PaymentStatus.PROCESSING);
        payment = paymentRepository.saveAndFlush(payment);

        Account source = payment.getSourceAccount();
        SimulatedPaymentProcessor.ProcessingResult result = processor.process(payment, source.getBalance(), isRetry);

        int nextAttemptNum = attemptRepository.findByPaymentIdOrderByAttemptNumberAsc(payment.getId()).size() + 1;
        PaymentAttempt attempt = new PaymentAttempt();
        attempt.setPayment(payment);
        attempt.setAttemptNumber(nextAttemptNum);
        attempt.setProcessorCode(result.code());
        attempt.setProcessorMessage(result.message());
        attempt.setDurationMs(result.latencyMs());
        attempt.setRetryTriggered(isRetry);

        if (result.success()) {
            transitionService.validateTransition(PaymentStatus.PROCESSING, PaymentStatus.CAPTURED);
            // Atomic balance movement + double-entry ledger posting
            Account clearing = accountService.getOrCreateClearingAccount(payment.getCurrency());
            source.setBalance(source.getBalance().subtract(payment.getAmount()));
            clearing.setBalance(clearing.getBalance().add(payment.getAmount()));
            accountRepository.save(source);
            accountRepository.save(clearing);

            ledgerService.postDoubleEntry(
                    payment.getTransactionId(),
                    payment.getId(),
                    null,
                    source,
                    clearing,
                    payment.getAmount(),
                    payment.getCurrency(),
                    LedgerEntry.Category.PAYMENT_CAPTURE,
                    "Payment capture for " + payment.getTransactionId() + " (" + payment.getCustomer().getName() + ")"
            );

            payment.setStatus(PaymentStatus.CAPTURED);
            payment.setFailureCode(null);
            payment.setFailureReason(null);
            payment.setRetryable(false);
            payment.setNextRetryAt(null);
            payment.setProcessedAt(Instant.now());
            attempt.setOutcomeStatus(PaymentStatus.CAPTURED);

            auditService.record("PAYMENT_CAPTURED", "PAYMENT", payment.getId().toString(),
                    "Captured payment " + payment.getTransactionId() + " (" + payment.getAmount() + " " + payment.getCurrency() + ")", "INFO");
            outboxService.enqueue("PAYMENT", payment.getId(), "PAYMENT_CAPTURED", Map.of(
                    "paymentId", payment.getId().toString(),
                    "transactionId", payment.getTransactionId(),
                    "amount", payment.getAmount().toPlainString(),
                    "currency", payment.getCurrency()
            ));
        } else {
            transitionService.validateTransition(PaymentStatus.PROCESSING, PaymentStatus.FAILED);
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureCode(result.code());
            payment.setFailureReason(result.message());
            boolean canRetry = result.retryable() && payment.getRetryCount() < payment.getMaxRetries();
            payment.setRetryable(canRetry);
            if (canRetry) {
                long backoffSeconds = (long) (30 * Math.pow(2, payment.getRetryCount()));
                payment.setNextRetryAt(Instant.now().plusSeconds(backoffSeconds));
            } else {
                payment.setNextRetryAt(null);
            }
            attempt.setOutcomeStatus(PaymentStatus.FAILED);

            auditService.record("PAYMENT_FAILED", "PAYMENT", payment.getId().toString(),
                    "Payment " + payment.getTransactionId() + " failed: " + result.code() + " — " + result.message(), "ERROR");
            outboxService.enqueue("PAYMENT", payment.getId(), "PAYMENT_FAILED", Map.of(
                    "paymentId", payment.getId().toString(),
                    "transactionId", payment.getTransactionId(),
                    "failureCode", result.code(),
                    "retryable", canRetry
            ));
        }

        attemptRepository.save(attempt);
        return paymentRepository.save(payment);
    }

    @Transactional(readOnly = true)
    public PageResponse<PaymentDto> list(
            PaymentStatus status,
            Payment.PaymentMethod method,
            UUID customerId,
            Instant from,
            Instant to,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir
    ) {
        String safeSort = switch (sortBy != null ? sortBy : "createdAt") {
            case "amount", "status", "transactionId", "createdAt", "updatedAt" -> sortBy;
            default -> "createdAt";
        };
        Sort.Direction dir = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        String normSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<PaymentDto> result = paymentRepository
                .search(status, method, customerId, from, to, normSearch,
                        PageRequest.of(page, Math.min(size, 100), Sort.by(dir, safeSort)))
                .map(PaymentDto::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public PaymentDto get(UUID id) {
        return PaymentDto.from(requireEntity(id));
    }

    @Transactional(readOnly = true)
    public List<PaymentAttemptDto> getAttempts(UUID paymentId) {
        requireEntity(paymentId);
        return attemptRepository.findByPaymentIdOrderByAttemptNumberAsc(paymentId).stream()
                .map(PaymentAttemptDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Payment requireEntity(UUID id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> PayMeshException.notFound("Payment not found: " + id));
    }
}

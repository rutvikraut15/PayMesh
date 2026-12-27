package com.paymesh.refund;

import com.paymesh.account.Account;
import com.paymesh.account.AccountRepository;
import com.paymesh.account.AccountService;
import com.paymesh.audit.AuditService;
import com.paymesh.common.PageResponse;
import com.paymesh.common.PayMeshException;
import com.paymesh.events.OutboxService;
import com.paymesh.idempotency.IdempotencyRecord;
import com.paymesh.idempotency.IdempotencyService;
import com.paymesh.ledger.LedgerEntry;
import com.paymesh.ledger.LedgerService;
import com.paymesh.payment.Payment;
import com.paymesh.payment.PaymentRepository;
import com.paymesh.payment.PaymentStateTransitionService;
import com.paymesh.payment.PaymentStatus;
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
public class RefundService {

    public record RefundDto(
            UUID id,
            String refundRef,
            String idempotencyKey,
            UUID paymentId,
            String transactionId,
            String customerName,
            BigDecimal amount,
            String currency,
            Refund.RefundType refundType,
            Refund.Status status,
            String reason,
            Instant processedAt,
            Instant createdAt
    ) {
        public static RefundDto from(Refund r) {
            return new RefundDto(
                    r.getId(),
                    r.getRefundRef(),
                    r.getIdempotencyKey(),
                    r.getPayment().getId(),
                    r.getPayment().getTransactionId(),
                    r.getPayment().getCustomer().getName(),
                    r.getAmount(),
                    r.getCurrency(),
                    r.getRefundType(),
                    r.getStatus(),
                    r.getReason(),
                    r.getProcessedAt(),
                    r.getCreatedAt()
            );
        }
    }

    public record CreateRefundRequest(
            @NotNull UUID paymentId,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotBlank @Size(min = 3, max = 400) String reason,
            @NotBlank @Size(min = 4, max = 128) String idempotencyKey
    ) {}

    public record CreateRefundResult(RefundDto refund, boolean replayed) {}

    private final RefundRepository refundRepository;
    private final PaymentRepository paymentRepository;
    private final AccountRepository accountRepository;
    private final AccountService accountService;
    private final LedgerService ledgerService;
    private final IdempotencyService idempotencyService;
    private final PaymentStateTransitionService transitionService;
    private final OutboxService outboxService;
    private final AuditService auditService;

    public RefundService(
            RefundRepository refundRepository,
            PaymentRepository paymentRepository,
            AccountRepository accountRepository,
            AccountService accountService,
            LedgerService ledgerService,
            IdempotencyService idempotencyService,
            PaymentStateTransitionService transitionService,
            OutboxService outboxService,
            AuditService auditService
    ) {
        this.refundRepository = refundRepository;
        this.paymentRepository = paymentRepository;
        this.accountRepository = accountRepository;
        this.accountService = accountService;
        this.ledgerService = ledgerService;
        this.idempotencyService = idempotencyService;
        this.transitionService = transitionService;
        this.outboxService = outboxService;
        this.auditService = auditService;
    }

    @Transactional
    public CreateRefundResult createRefund(CreateRefundRequest req) {
        String key = req.idempotencyKey().trim();
        BigDecimal refundAmount = req.amount().setScale(4, RoundingMode.HALF_UP);
        String payloadHash = idempotencyService.computeHash(
                req.paymentId() + "|" + refundAmount.toPlainString() + "|" + req.reason().trim()
        );

        Optional<IdempotencyRecord> existing = idempotencyService.checkExisting(key, payloadHash);
        if (existing.isPresent() && existing.get().getResourceId() != null) {
            Refund prev = refundRepository.findById(existing.get().getResourceId())
                    .orElseThrow(() -> PayMeshException.notFound("Referenced refund not found"));
            return new CreateRefundResult(RefundDto.from(prev), true);
        }

        IdempotencyRecord idem = idempotencyService.start(key, payloadHash, "REFUND");

        Payment payment = paymentRepository.findById(req.paymentId())
                .orElseThrow(() -> PayMeshException.notFound("Payment not found: " + req.paymentId()));

        if (payment.getStatus() != PaymentStatus.CAPTURED && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
            throw PayMeshException.unprocessable("REFUND_NOT_ELIGIBLE",
                    "Payment in status " + payment.getStatus() + " is not eligible for refund.");
        }

        BigDecimal remaining = payment.getRemainingRefundable();
        if (refundAmount.compareTo(payment.getAmount()) > 0) {
            throw PayMeshException.unprocessable("OVER_REFUND",
                    "Refund amount (" + refundAmount + ") exceeds original payment amount (" + payment.getAmount() + ").");
        }
        if (refundAmount.compareTo(remaining) > 0) {
            throw PayMeshException.unprocessable("EXCEEDS_REFUNDABLE_BALANCE",
                    "Refund amount (" + refundAmount + ") exceeds remaining refundable balance (" + remaining + ").");
        }

        Refund.RefundType type = refundAmount.compareTo(remaining) == 0 && payment.getRefundedAmount().compareTo(BigDecimal.ZERO) == 0
                ? Refund.RefundType.FULL
                : Refund.RefundType.PARTIAL;

        PaymentStatus targetStatus = refundAmount.compareTo(remaining) == 0
                ? PaymentStatus.REFUNDED
                : PaymentStatus.PARTIALLY_REFUNDED;

        transitionService.validateTransition(payment.getStatus(), targetStatus);

        Refund refund = new Refund();
        refund.setRefundRef("ref_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        refund.setIdempotencyKey(key);
        refund.setPayment(payment);
        refund.setAmount(refundAmount);
        refund.setCurrency(payment.getCurrency());
        refund.setRefundType(type);
        refund.setStatus(Refund.Status.SUCCEEDED);
        refund.setReason(req.reason().trim());
        refund.setProcessedAt(Instant.now());
        refund = refundRepository.saveAndFlush(refund);

        // Reversal of funds: Debit clearing account, Credit customer source account
        Account source = payment.getSourceAccount();
        Account clearing = accountService.getOrCreateClearingAccount(payment.getCurrency());
        clearing.setBalance(clearing.getBalance().subtract(refundAmount));
        source.setBalance(source.getBalance().add(refundAmount));
        accountRepository.save(clearing);
        accountRepository.save(source);

        ledgerService.postDoubleEntry(
                payment.getTransactionId(),
                payment.getId(),
                refund.getId(),
                clearing,
                source,
                refundAmount,
                payment.getCurrency(),
                LedgerEntry.Category.REFUND_REVERSAL,
                type.name() + " refund " + refund.getRefundRef() + " for " + payment.getTransactionId()
        );

        payment.setRefundedAmount(payment.getRefundedAmount().add(refundAmount));
        payment.setStatus(targetStatus);
        paymentRepository.save(payment);

        auditService.record("REFUND_ISSUED", "REFUND", refund.getId().toString(),
                "Issued " + type + " refund " + refund.getRefundRef() + " (" + refundAmount + " " + payment.getCurrency()
                        + ") for " + payment.getTransactionId(), "INFO");

        outboxService.enqueue("REFUND", refund.getId(), "REFUND_SUCCEEDED", Map.of(
                "refundId", refund.getId().toString(),
                "refundRef", refund.getRefundRef(),
                "paymentId", payment.getId().toString(),
                "amount", refundAmount.toPlainString(),
                "currency", payment.getCurrency(),
                "type", type.name()
        ));

        idempotencyService.complete(idem, refund.getId(), 201, "{\"id\":\"" + refund.getId() + "\"}");
        return new CreateRefundResult(RefundDto.from(refund), false);
    }

    @Transactional(readOnly = true)
    public PageResponse<RefundDto> list(Refund.Status status, UUID paymentId, String search, int page, int size) {
        String normSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<RefundDto> result = refundRepository
                .search(status, paymentId, normSearch,
                        PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(RefundDto::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public RefundDto get(UUID id) {
        return RefundDto.from(refundRepository.findById(id)
                .orElseThrow(() -> PayMeshException.notFound("Refund not found: " + id)));
    }

    @Transactional(readOnly = true)
    public List<RefundDto> listByPayment(UUID paymentId) {
        return refundRepository.findByPaymentIdOrderByCreatedAtDesc(paymentId).stream()
                .map(RefundDto::from)
                .toList();
    }
}

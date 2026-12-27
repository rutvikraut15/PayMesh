package com.paymesh.reconciliation;

import com.paymesh.audit.AuditService;
import com.paymesh.common.PayMeshException;
import com.paymesh.ledger.LedgerEntry;
import com.paymesh.ledger.LedgerEntryRepository;
import com.paymesh.payment.Payment;
import com.paymesh.payment.PaymentRepository;
import com.paymesh.payment.PaymentStatus;
import com.paymesh.security.CurrentUserProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ReconciliationService {

    public record ReconciliationItemDto(
            UUID id,
            UUID paymentId,
            String transactionRef,
            ReconciliationItem.IssueType issueType,
            BigDecimal expectedAmount,
            BigDecimal actualAmount,
            String details
    ) {
        public static ReconciliationItemDto from(ReconciliationItem i) {
            return new ReconciliationItemDto(
                    i.getId(), i.getPaymentId(), i.getTransactionRef(),
                    i.getIssueType(), i.getExpectedAmount(), i.getActualAmount(), i.getDetails()
            );
        }
    }

    public record ReconciliationDto(
            UUID id,
            String runRef,
            Reconciliation.Status status,
            int totalReviewed,
            int matchedCount,
            int unmatchedCount,
            int discrepancyCount,
            boolean ledgerBalanced,
            String triggeredBy,
            Instant completedAt,
            List<ReconciliationItemDto> items
    ) {
        public static ReconciliationDto from(Reconciliation r, List<ReconciliationItem> items) {
            return new ReconciliationDto(
                    r.getId(), r.getRunRef(), r.getStatus(), r.getTotalReviewed(),
                    r.getMatchedCount(), r.getUnmatchedCount(), r.getDiscrepancyCount(),
                    r.isLedgerBalanced(), r.getTriggeredBy(), r.getCompletedAt(),
                    items.stream().map(ReconciliationItemDto::from).toList()
            );
        }
    }

    private final ReconciliationRepository reconciliationRepository;
    private final ReconciliationItemRepository itemRepository;
    private final PaymentRepository paymentRepository;
    private final LedgerEntryRepository ledgerRepository;
    private final CurrentUserProvider currentUserProvider;
    private final AuditService auditService;

    public ReconciliationService(
            ReconciliationRepository reconciliationRepository,
            ReconciliationItemRepository itemRepository,
            PaymentRepository paymentRepository,
            LedgerEntryRepository ledgerRepository,
            CurrentUserProvider currentUserProvider,
            AuditService auditService
    ) {
        this.reconciliationRepository = reconciliationRepository;
        this.itemRepository = itemRepository;
        this.paymentRepository = paymentRepository;
        this.ledgerRepository = ledgerRepository;
        this.currentUserProvider = currentUserProvider;
        this.auditService = auditService;
    }

    @Transactional
    public ReconciliationDto runReconciliation() {
        List<Payment> payments = paymentRepository.findAll();
        List<ReconciliationItem> discrepancies = new ArrayList<>();
        int matched = 0;
        int unmatched = 0;

        Reconciliation run = new Reconciliation();
        run.setRunRef("rec_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        run.setTriggeredBy(currentUserProvider.getCurrentActor());
        run.setCompletedAt(Instant.now());
        run.setStatus(Reconciliation.Status.COMPLETED);
        run = reconciliationRepository.saveAndFlush(run);

        for (Payment p : payments) {
            List<LedgerEntry> entries = ledgerRepository.findByTransactionRefOrderByCreatedAtAsc(p.getTransactionId());
            boolean expectsCapture = p.getStatus() == PaymentStatus.CAPTURED
                    || p.getStatus() == PaymentStatus.PARTIALLY_REFUNDED
                    || p.getStatus() == PaymentStatus.REFUNDED;

            if (expectsCapture) {
                List<LedgerEntry> captureEntries = entries.stream()
                        .filter(e -> e.getCategory() == LedgerEntry.Category.PAYMENT_CAPTURE)
                        .toList();

                if (captureEntries.isEmpty()) {
                    unmatched++;
                    discrepancies.add(buildItem(run, p, ReconciliationItem.IssueType.MISSING_LEDGER_ENTRY,
                            p.getAmount(), BigDecimal.ZERO,
                            "Captured payment " + p.getTransactionId() + " has no corresponding double-entry capture records."));
                    continue;
                }

                BigDecimal debits = captureEntries.stream()
                        .filter(e -> e.getEntryType() == LedgerEntry.EntryType.DEBIT)
                        .map(LedgerEntry::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                BigDecimal credits = captureEntries.stream()
                        .filter(e -> e.getEntryType() == LedgerEntry.EntryType.CREDIT)
                        .map(LedgerEntry::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                if (debits.compareTo(credits) != 0) {
                    unmatched++;
                    discrepancies.add(buildItem(run, p, ReconciliationItem.IssueType.UNBALANCED_TRANSACTION,
                            debits, credits,
                            "Unbalanced ledger entries for " + p.getTransactionId() + ": debits=" + debits + ", credits=" + credits));
                    continue;
                }

                if (debits.compareTo(p.getAmount()) != 0) {
                    unmatched++;
                    discrepancies.add(buildItem(run, p, ReconciliationItem.IssueType.AMOUNT_MISMATCH,
                            p.getAmount(), debits,
                            "Ledger capture amount (" + debits + ") differs from payment amount (" + p.getAmount() + ")."));
                    continue;
                }

                // Check refund reversals match refundedAmount
                BigDecimal refundDebits = entries.stream()
                        .filter(e -> e.getCategory() == LedgerEntry.Category.REFUND_REVERSAL
                                && e.getEntryType() == LedgerEntry.EntryType.DEBIT)
                        .map(LedgerEntry::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);

                if (refundDebits.compareTo(p.getRefundedAmount()) != 0) {
                    unmatched++;
                    discrepancies.add(buildItem(run, p, ReconciliationItem.IssueType.AMOUNT_MISMATCH,
                            p.getRefundedAmount(), refundDebits,
                            "Ledger refund reversals (" + refundDebits + ") do not match payment refundedAmount (" + p.getRefundedAmount() + ")."));
                    continue;
                }

                matched++;
            } else {
                // Non-captured payments should not have capture ledger postings
                boolean hasCapture = entries.stream().anyMatch(e -> e.getCategory() == LedgerEntry.Category.PAYMENT_CAPTURE);
                if (hasCapture) {
                    unmatched++;
                    discrepancies.add(buildItem(run, p, ReconciliationItem.IssueType.STATUS_MISMATCH,
                            BigDecimal.ZERO, p.getAmount(),
                            "Payment in status " + p.getStatus() + " unexpectedly has PAYMENT_CAPTURE ledger entries."));
                } else {
                    matched++;
                }
            }
        }

        BigDecimal totalDebits = ledgerRepository.sumByEntryType(LedgerEntry.EntryType.DEBIT);
        BigDecimal totalCredits = ledgerRepository.sumByEntryType(LedgerEntry.EntryType.CREDIT);
        boolean balanced = totalDebits.compareTo(totalCredits) == 0;

        run.setTotalReviewed(payments.size());
        run.setMatchedCount(matched);
        run.setUnmatchedCount(unmatched);
        run.setDiscrepancyCount(discrepancies.size());
        run.setLedgerBalanced(balanced);
        run.setStatus(discrepancies.isEmpty() && balanced
                ? Reconciliation.Status.COMPLETED
                : Reconciliation.Status.COMPLETED_WITH_DISCREPANCIES);
        run = reconciliationRepository.save(run);

        if (!discrepancies.isEmpty()) {
            itemRepository.saveAll(discrepancies);
        }

        auditService.record("RECONCILIATION_RUN", "RECONCILIATION", run.getId().toString(),
                "Reconciliation " + run.getRunRef() + " reviewed " + payments.size() + " payments: "
                        + matched + " matched, " + discrepancies.size() + " discrepancies, ledgerBalanced=" + balanced,
                discrepancies.isEmpty() ? "INFO" : "WARN");

        return ReconciliationDto.from(run, discrepancies);
    }

    private ReconciliationItem buildItem(
            Reconciliation run, Payment p, ReconciliationItem.IssueType type,
            BigDecimal expected, BigDecimal actual, String details
    ) {
        ReconciliationItem item = new ReconciliationItem();
        item.setReconciliation(run);
        item.setPaymentId(p.getId());
        item.setTransactionRef(p.getTransactionId());
        item.setIssueType(type);
        item.setExpectedAmount(expected);
        item.setActualAmount(actual);
        item.setDetails(details);
        return item;
    }

    @Transactional(readOnly = true)
    public List<ReconciliationDto> list() {
        return reconciliationRepository.findAllByOrderByCompletedAtDesc().stream()
                .map(r -> ReconciliationDto.from(r, itemRepository.findByReconciliationIdOrderByCreatedAtAsc(r.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public ReconciliationDto get(UUID id) {
        Reconciliation r = reconciliationRepository.findById(id)
                .orElseThrow(() -> PayMeshException.notFound("Reconciliation run not found: " + id));
        return ReconciliationDto.from(r, itemRepository.findByReconciliationIdOrderByCreatedAtAsc(r.getId()));
    }
}

package com.paymesh.ledger;

import com.paymesh.account.Account;
import com.paymesh.common.PageResponse;
import com.paymesh.common.PayMeshException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class LedgerService {

    public record LedgerEntryDto(
            UUID id,
            String entryRef,
            String transactionRef,
            UUID paymentId,
            UUID refundId,
            UUID accountId,
            String accountNumber,
            String accountName,
            LedgerEntry.EntryType entryType,
            LedgerEntry.Category category,
            BigDecimal debit,
            BigDecimal credit,
            BigDecimal amount,
            String currency,
            String description,
            Instant createdAt
    ) {
        public static LedgerEntryDto from(LedgerEntry l) {
            return new LedgerEntryDto(
                    l.getId(),
                    l.getEntryRef(),
                    l.getTransactionRef(),
                    l.getPaymentId(),
                    l.getRefundId(),
                    l.getAccount().getId(),
                    l.getAccount().getAccountNumber(),
                    l.getAccount().getAccountName(),
                    l.getEntryType(),
                    l.getCategory(),
                    l.getEntryType() == LedgerEntry.EntryType.DEBIT ? l.getAmount() : BigDecimal.ZERO,
                    l.getEntryType() == LedgerEntry.EntryType.CREDIT ? l.getAmount() : BigDecimal.ZERO,
                    l.getAmount(),
                    l.getCurrency(),
                    l.getDescription(),
                    l.getCreatedAt()
            );
        }
    }

    public record LedgerSummaryDto(
            BigDecimal totalDebits,
            BigDecimal totalCredits,
            BigDecimal netBalance,
            boolean balanced,
            long totalEntries
    ) {}

    private final LedgerEntryRepository repository;

    public LedgerService(LedgerEntryRepository repository) {
        this.repository = repository;
    }

    /**
     * Posts a strictly balanced double-entry journal pair (DEBIT and CREDIT of identical amount).
     * Posting keys guarantee idempotency so historical entries are never duplicated.
     */
    @Transactional
    public List<LedgerEntry> postDoubleEntry(
            String transactionRef,
            UUID paymentId,
            UUID refundId,
            Account debitAccount,
            Account creditAccount,
            BigDecimal amount,
            String currency,
            LedgerEntry.Category category,
            String description
    ) {
        BigDecimal normalizedAmount = amount.setScale(4, RoundingMode.HALF_UP);
        if (normalizedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw PayMeshException.badRequest("INVALID_AMOUNT", "Ledger entry amount must be positive.");
        }

        String prefix = category.name() + ":" + transactionRef + ":" + (refundId != null ? refundId : paymentId);
        String debitKey = prefix + ":DEBIT";
        String creditKey = prefix + ":CREDIT";

        if (repository.existsByPostingKey(debitKey) || repository.existsByPostingKey(creditKey)) {
            throw PayMeshException.conflict("DUPLICATE_LEDGER_POSTING",
                    "Ledger entries have already been posted for " + transactionRef);
        }

        LedgerEntry debit = new LedgerEntry();
        debit.setEntryRef("led_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        debit.setPostingKey(debitKey);
        debit.setTransactionRef(transactionRef);
        debit.setPaymentId(paymentId);
        debit.setRefundId(refundId);
        debit.setAccount(debitAccount);
        debit.setEntryType(LedgerEntry.EntryType.DEBIT);
        debit.setCategory(category);
        debit.setAmount(normalizedAmount);
        debit.setCurrency(currency);
        debit.setDescription(description);

        LedgerEntry credit = new LedgerEntry();
        credit.setEntryRef("led_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        credit.setPostingKey(creditKey);
        credit.setTransactionRef(transactionRef);
        credit.setPaymentId(paymentId);
        credit.setRefundId(refundId);
        credit.setAccount(creditAccount);
        credit.setEntryType(LedgerEntry.EntryType.CREDIT);
        credit.setCategory(category);
        credit.setAmount(normalizedAmount);
        credit.setCurrency(currency);
        credit.setDescription(description);

        return repository.saveAll(List.of(debit, credit));
    }

    @Transactional(readOnly = true)
    public PageResponse<LedgerEntryDto> list(
            LedgerEntry.EntryType entryType,
            LedgerEntry.Category category,
            UUID accountId,
            String search,
            int page,
            int size
    ) {
        String normSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<LedgerEntryDto> result = repository
                .search(entryType, category, accountId, normSearch,
                        PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(LedgerEntryDto::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public LedgerEntryDto get(UUID id) {
        LedgerEntry entry = repository.findById(id)
                .orElseThrow(() -> PayMeshException.notFound("Ledger entry not found: " + id));
        return LedgerEntryDto.from(entry);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryDto> getByPayment(UUID paymentId) {
        return repository.findByPaymentIdOrderByCreatedAtAsc(paymentId).stream()
                .map(LedgerEntryDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public LedgerSummaryDto getSummary() {
        BigDecimal totalDebits = repository.sumByEntryType(LedgerEntry.EntryType.DEBIT);
        BigDecimal totalCredits = repository.sumByEntryType(LedgerEntry.EntryType.CREDIT);
        BigDecimal net = totalCredits.subtract(totalDebits);
        return new LedgerSummaryDto(
                totalDebits,
                totalCredits,
                net,
                totalDebits.compareTo(totalCredits) == 0,
                repository.count()
        );
    }
}

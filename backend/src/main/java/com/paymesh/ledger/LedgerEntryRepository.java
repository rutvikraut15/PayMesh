package com.paymesh.ledger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    List<LedgerEntry> findByPaymentIdOrderByCreatedAtAsc(UUID paymentId);

    List<LedgerEntry> findByTransactionRefOrderByCreatedAtAsc(String transactionRef);

    boolean existsByPostingKey(String postingKey);

    @Query("SELECT COALESCE(SUM(l.amount), 0) FROM LedgerEntry l WHERE l.entryType = :type")
    BigDecimal sumByEntryType(@Param("type") LedgerEntry.EntryType type);

    @Query("""
            SELECT l FROM LedgerEntry l JOIN l.account a
            WHERE (:entryType IS NULL OR l.entryType = :entryType)
              AND (:category IS NULL OR l.category = :category)
              AND (:accountId IS NULL OR a.id = :accountId)
              AND (:search IS NULL OR LOWER(l.transactionRef) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(l.entryRef) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(a.accountNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(l.description) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<LedgerEntry> search(
            @Param("entryType") LedgerEntry.EntryType entryType,
            @Param("category") LedgerEntry.Category category,
            @Param("accountId") UUID accountId,
            @Param("search") String search,
            Pageable pageable
    );
}

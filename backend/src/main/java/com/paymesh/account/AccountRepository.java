package com.paymesh.account;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    Optional<Account> findByAccountNumber(String accountNumber);
    List<Account> findByCustomerId(UUID customerId);
    Optional<Account> findFirstByAccountTypeAndCurrencyAndSystemAccountTrue(Account.AccountType accountType, String currency);

    @Query("""
            SELECT a FROM Account a LEFT JOIN a.customer c
            WHERE (:customerId IS NULL OR c.id = :customerId)
              AND (:currency IS NULL OR UPPER(a.currency) = UPPER(:currency))
              AND (:status IS NULL OR a.status = :status)
              AND (:search IS NULL OR LOWER(a.accountNumber) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(a.accountName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR (c IS NOT NULL AND LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))))
            """)
    Page<Account> search(
            @Param("customerId") UUID customerId,
            @Param("currency") String currency,
            @Param("status") Account.Status status,
            @Param("search") String search,
            Pageable pageable
    );
}

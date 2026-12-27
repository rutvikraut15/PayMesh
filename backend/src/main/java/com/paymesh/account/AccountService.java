package com.paymesh.account;

import com.paymesh.audit.AuditService;
import com.paymesh.common.PageResponse;
import com.paymesh.common.PayMeshException;
import com.paymesh.customer.Customer;
import com.paymesh.customer.CustomerService;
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
import java.util.UUID;

@Service
public class AccountService {

    public record AccountDto(
            UUID id,
            String accountNumber,
            String accountName,
            UUID customerId,
            String customerName,
            Account.AccountType accountType,
            BigDecimal balance,
            String currency,
            Account.Status status,
            boolean systemAccount,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static AccountDto from(Account a) {
            return new AccountDto(
                    a.getId(),
                    a.getAccountNumber(),
                    a.getAccountName(),
                    a.getCustomer() != null ? a.getCustomer().getId() : null,
                    a.getCustomer() != null ? a.getCustomer().getName() : "PayMesh Treasury",
                    a.getAccountType(),
                    a.getBalance(),
                    a.getCurrency(),
                    a.getStatus(),
                    a.isSystemAccount(),
                    a.getCreatedAt(),
                    a.getUpdatedAt()
            );
        }
    }

    public record CreateAccountRequest(
            @NotNull UUID customerId,
            @NotBlank @Size(min = 2, max = 140) String accountName,
            @NotNull @DecimalMin("0.00") BigDecimal initialBalance,
            @NotBlank @Size(min = 3, max = 3) String currency
    ) {}

    public record FundAccountRequest(
            @NotNull @DecimalMin("0.01") BigDecimal amount
    ) {}

    private final AccountRepository accountRepository;
    private final CustomerService customerService;
    private final AuditService auditService;

    public AccountService(AccountRepository accountRepository, CustomerService customerService, AuditService auditService) {
        this.accountRepository = accountRepository;
        this.customerService = customerService;
        this.auditService = auditService;
    }

    @Transactional
    public AccountDto create(CreateAccountRequest req) {
        Customer customer = customerService.requireEntity(req.customerId());
        String currency = req.currency().trim().toUpperCase();
        Account account = new Account();
        account.setAccountNumber("PM-" + currency + "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase());
        account.setAccountName(req.accountName().trim());
        account.setCustomer(customer);
        account.setAccountType(Account.AccountType.CUSTOMER);
        account.setBalance(req.initialBalance().setScale(4, RoundingMode.HALF_UP));
        account.setCurrency(currency);
        account.setStatus(Account.Status.ACTIVE);
        account.setSystemAccount(false);
        account = accountRepository.save(account);

        auditService.record("ACCOUNT_CREATED", "ACCOUNT", account.getId().toString(),
                "Created account " + account.getAccountNumber() + " for " + customer.getName()
                        + " with balance " + account.getBalance() + " " + currency, "INFO");
        return AccountDto.from(account);
    }

    @Transactional
    public Account getOrCreateClearingAccount(String currency) {
        String curr = currency.trim().toUpperCase();
        return accountRepository.findFirstByAccountTypeAndCurrencyAndSystemAccountTrue(
                Account.AccountType.MERCHANT_CLEARING, curr
        ).orElseGet(() -> {
            Account clearing = new Account();
            clearing.setAccountNumber("SYS-CLR-" + curr);
            clearing.setAccountName("PayMesh Clearing House (" + curr + ")");
            clearing.setAccountType(Account.AccountType.MERCHANT_CLEARING);
            clearing.setBalance(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
            clearing.setCurrency(curr);
            clearing.setStatus(Account.Status.ACTIVE);
            clearing.setSystemAccount(true);
            return accountRepository.save(clearing);
        });
    }

    @Transactional
    public AccountDto fundAccount(UUID id, BigDecimal amount) {
        Account account = requireEntity(id);
        if (account.getStatus() != Account.Status.ACTIVE) {
            throw PayMeshException.unprocessable("ACCOUNT_INACTIVE", "Cannot fund a non-active account.");
        }
        account.setBalance(account.getBalance().add(amount.setScale(4, RoundingMode.HALF_UP)));
        account = accountRepository.save(account);
        auditService.record("ACCOUNT_FUNDED", "ACCOUNT", account.getId().toString(),
                "Simulated deposit of " + amount + " " + account.getCurrency() + " to " + account.getAccountNumber(), "INFO");
        return AccountDto.from(account);
    }

    @Transactional(readOnly = true)
    public PageResponse<AccountDto> list(UUID customerId, String currency, Account.Status status, String search, int page, int size) {
        String normCurrency = (currency == null || currency.isBlank()) ? null : currency.trim().toUpperCase();
        String normSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<AccountDto> result = accountRepository
                .search(customerId, normCurrency, status, normSearch,
                        PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(AccountDto::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public List<AccountDto> listByCustomer(UUID customerId) {
        return accountRepository.findByCustomerId(customerId).stream().map(AccountDto::from).toList();
    }

    @Transactional(readOnly = true)
    public AccountDto get(UUID id) {
        return AccountDto.from(requireEntity(id));
    }

    @Transactional(readOnly = true)
    public Account requireEntity(UUID id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> PayMeshException.notFound("Account not found: " + id));
    }
}

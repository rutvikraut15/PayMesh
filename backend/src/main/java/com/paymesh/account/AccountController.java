package com.paymesh.account;

import com.paymesh.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Accounts", description = "Fictional customer accounts and clearing accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DEVELOPER','FINANCE')")
    public ResponseEntity<AccountService.AccountDto> create(@Valid @RequestBody AccountService.CreateAccountRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.create(req));
    }

    @GetMapping
    public PageResponse<AccountService.AccountDto> list(
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) Account.Status status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return accountService.list(customerId, currency, status, search, page, size);
    }

    @GetMapping("/{id}")
    public AccountService.AccountDto get(@PathVariable UUID id) {
        return accountService.get(id);
    }

    @PostMapping("/{id}/fund")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public AccountService.AccountDto fund(@PathVariable UUID id, @Valid @RequestBody AccountService.FundAccountRequest req) {
        return accountService.fundAccount(id, req.amount());
    }
}

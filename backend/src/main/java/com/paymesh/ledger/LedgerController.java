package com.paymesh.ledger;

import com.paymesh.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/ledger")
@Tag(name = "Ledger", description = "Immutable double-entry accounting ledger")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping
    public PageResponse<LedgerService.LedgerEntryDto> list(
            @RequestParam(required = false) LedgerEntry.EntryType entryType,
            @RequestParam(required = false) LedgerEntry.Category category,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ledgerService.list(entryType, category, accountId, search, page, size);
    }

    @GetMapping("/summary")
    public LedgerService.LedgerSummaryDto summary() {
        return ledgerService.getSummary();
    }

    @GetMapping("/{id}")
    public LedgerService.LedgerEntryDto get(@PathVariable UUID id) {
        return ledgerService.get(id);
    }
}

package com.paymesh.reconciliation;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/reconciliation")
@Tag(name = "Reconciliation", description = "Automated ledger vs payment reconciliation engine")
public class ReconciliationController {

    private final ReconciliationService service;

    public ReconciliationController(ReconciliationService service) {
        this.service = service;
    }

    @PostMapping("/run")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public ReconciliationService.ReconciliationDto run() {
        return service.runReconciliation();
    }

    @GetMapping
    public List<ReconciliationService.ReconciliationDto> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public ReconciliationService.ReconciliationDto get(@PathVariable UUID id) {
        return service.get(id);
    }
}

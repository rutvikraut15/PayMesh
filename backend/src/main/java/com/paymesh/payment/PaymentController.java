package com.paymesh.payment;

import com.paymesh.common.PageResponse;
import com.paymesh.ledger.LedgerService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
@Tag(name = "Payments", description = "Payment lifecycle, idempotent creation, processing, and retries")
public class PaymentController {

    private final PaymentService paymentService;
    private final LedgerService ledgerService;

    public PaymentController(PaymentService paymentService, LedgerService ledgerService) {
        this.paymentService = paymentService;
        this.ledgerService = ledgerService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DEVELOPER','FINANCE')")
    public ResponseEntity<PaymentService.PaymentDto> create(@Valid @RequestBody PaymentService.CreatePaymentRequest req) {
        PaymentService.CreatePaymentResult result = paymentService.createPayment(req);
        if (result.replayed()) {
            return ResponseEntity.ok()
                    .header("X-Idempotent-Replay", "true")
                    .body(result.payment());
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("X-Idempotent-Replay", "false")
                .body(result.payment());
    }

    @GetMapping
    public PageResponse<PaymentService.PaymentDto> list(
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) Payment.PaymentMethod method,
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir
    ) {
        return paymentService.list(status, method, customerId, from, to, search, page, size, sortBy, sortDir);
    }

    @GetMapping("/{id}")
    public PaymentService.PaymentDto get(@PathVariable UUID id) {
        return paymentService.get(id);
    }

    @PostMapping("/{id}/process")
    @PreAuthorize("hasAnyRole('ADMIN','DEVELOPER','FINANCE')")
    public PaymentService.PaymentDto process(@PathVariable UUID id) {
        return paymentService.processPayment(id);
    }

    @PostMapping("/{id}/retry")
    @PreAuthorize("hasAnyRole('ADMIN','DEVELOPER','FINANCE')")
    public PaymentService.PaymentDto retry(@PathVariable UUID id) {
        return paymentService.retryPayment(id);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN','DEVELOPER','FINANCE')")
    public PaymentService.PaymentDto cancel(@PathVariable UUID id) {
        return paymentService.cancelPayment(id);
    }

    @GetMapping("/{id}/attempts")
    public List<PaymentService.PaymentAttemptDto> attempts(@PathVariable UUID id) {
        return paymentService.getAttempts(id);
    }

    @GetMapping("/{id}/ledger")
    public List<LedgerService.LedgerEntryDto> ledgerEntries(@PathVariable UUID id) {
        return ledgerService.getByPayment(id);
    }
}

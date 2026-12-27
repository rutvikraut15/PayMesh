package com.paymesh.refund;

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
@RequestMapping("/api/refunds")
@Tag(name = "Refunds", description = "Full and partial refund engine with double-entry reversals")
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public ResponseEntity<RefundService.RefundDto> create(@Valid @RequestBody RefundService.CreateRefundRequest req) {
        RefundService.CreateRefundResult result = refundService.createRefund(req);
        if (result.replayed()) {
            return ResponseEntity.ok()
                    .header("X-Idempotent-Replay", "true")
                    .body(result.refund());
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("X-Idempotent-Replay", "false")
                .body(result.refund());
    }

    @GetMapping
    public PageResponse<RefundService.RefundDto> list(
            @RequestParam(required = false) Refund.Status status,
            @RequestParam(required = false) UUID paymentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return refundService.list(status, paymentId, search, page, size);
    }

    @GetMapping("/{id}")
    public RefundService.RefundDto get(@PathVariable UUID id) {
        return refundService.get(id);
    }
}

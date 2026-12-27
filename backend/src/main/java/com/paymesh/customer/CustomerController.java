package com.paymesh.customer;

import com.paymesh.common.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/customers")
@Tag(name = "Customers", description = "Customer directory and management")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','DEVELOPER','FINANCE')")
    public ResponseEntity<CustomerService.CustomerDto> create(@Valid @RequestBody CustomerService.CreateCustomerRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.create(req));
    }

    @GetMapping
    public PageResponse<CustomerService.CustomerDto> list(
            @RequestParam(required = false) Customer.Status status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return customerService.list(status, search, page, size);
    }

    @GetMapping("/{id}")
    public CustomerService.CustomerDto get(@PathVariable UUID id) {
        return customerService.get(id);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','FINANCE')")
    public CustomerService.CustomerDto updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody CustomerService.UpdateCustomerStatusRequest req
    ) {
        return customerService.updateStatus(id, req.status());
    }
}

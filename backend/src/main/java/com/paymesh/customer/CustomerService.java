package com.paymesh.customer;

import com.paymesh.audit.AuditService;
import com.paymesh.common.PageResponse;
import com.paymesh.common.PayMeshException;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Service
public class CustomerService {

    public record CustomerDto(
            UUID id,
            String externalRef,
            String name,
            String email,
            String company,
            String phone,
            String country,
            Customer.Status status,
            String riskTier,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static CustomerDto from(Customer c) {
            return new CustomerDto(
                    c.getId(), c.getExternalRef(), c.getName(), c.getEmail(),
                    c.getCompany(), c.getPhone(), c.getCountry(), c.getStatus(),
                    c.getRiskTier(), c.getCreatedAt(), c.getUpdatedAt()
            );
        }
    }

    public record CreateCustomerRequest(
            @NotBlank @Size(min = 2, max = 140) String name,
            @NotBlank @Email @Size(max = 160) String email,
            @Size(max = 120) String company,
            @Size(max = 40) String phone,
            @Size(max = 60) String country,
            @Size(max = 20) String riskTier
    ) {}

    public record UpdateCustomerStatusRequest(Customer.Status status) {}

    private final CustomerRepository customerRepository;
    private final AuditService auditService;

    public CustomerService(CustomerRepository customerRepository, AuditService auditService) {
        this.customerRepository = customerRepository;
        this.auditService = auditService;
    }

    @Transactional
    public CustomerDto create(CreateCustomerRequest req) {
        if (customerRepository.existsByEmailIgnoreCase(req.email().trim())) {
            throw PayMeshException.conflict("CUSTOMER_EMAIL_EXISTS", "A customer with this email already exists.");
        }
        Customer c = new Customer();
        c.setExternalRef("cus_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        c.setName(req.name().trim());
        c.setEmail(req.email().trim().toLowerCase());
        c.setCompany(req.company() != null ? req.company().trim() : null);
        c.setPhone(req.phone() != null ? req.phone().trim() : null);
        c.setCountry(req.country() != null && !req.country().isBlank() ? req.country().trim().toUpperCase() : "US");
        c.setRiskTier(req.riskTier() != null && !req.riskTier().isBlank() ? req.riskTier().trim().toUpperCase() : "LOW");
        c.setStatus(Customer.Status.ACTIVE);
        c = customerRepository.save(c);

        auditService.record("CUSTOMER_CREATED", "CUSTOMER", c.getId().toString(),
                "Created customer " + c.getName() + " (" + c.getExternalRef() + ")", "INFO");
        return CustomerDto.from(c);
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerDto> list(Customer.Status status, String search, int page, int size) {
        String normSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<CustomerDto> result = customerRepository
                .search(status, normSearch, PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(CustomerDto::from);
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public CustomerDto get(UUID id) {
        return CustomerDto.from(requireEntity(id));
    }

    @Transactional(readOnly = true)
    public Customer requireEntity(UUID id) {
        return customerRepository.findById(id)
                .orElseThrow(() -> PayMeshException.notFound("Customer not found: " + id));
    }

    @Transactional
    public CustomerDto updateStatus(UUID id, Customer.Status status) {
        Customer c = requireEntity(id);
        Customer.Status prev = c.getStatus();
        c.setStatus(status);
        c = customerRepository.save(c);
        auditService.record("CUSTOMER_STATUS_UPDATED", "CUSTOMER", c.getId().toString(),
                "Updated customer " + c.getExternalRef() + " status from " + prev + " to " + status, "INFO");
        return CustomerDto.from(c);
    }
}

package com.paymesh.customer;

import com.paymesh.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

@Entity
@Table(name = "customers", indexes = {
        @Index(name = "idx_customers_email", columnList = "email", unique = true),
        @Index(name = "idx_customers_external_ref", columnList = "external_ref", unique = true)
})
public class Customer extends BaseEntity {

    public enum Status {
        ACTIVE, SUSPENDED, INACTIVE
    }

    @Column(name = "external_ref", nullable = false, unique = true, length = 40)
    private String externalRef;

    @Column(nullable = false, length = 140)
    private String name;

    @Column(nullable = false, unique = true, length = 160)
    private String email;

    @Column(length = 120)
    private String company;

    @Column(length = 40)
    private String phone;

    @Column(length = 60)
    private String country = "US";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.ACTIVE;

    @Column(name = "risk_tier", length = 20)
    private String riskTier = "LOW";

    public String getExternalRef() { return externalRef; }
    public void setExternalRef(String externalRef) { this.externalRef = externalRef; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getCompany() { return company; }
    public void setCompany(String company) { this.company = company; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getRiskTier() { return riskTier; }
    public void setRiskTier(String riskTier) { this.riskTier = riskTier; }
}

package com.paymesh.ledger;

import com.paymesh.account.Account;
import com.paymesh.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(
        name = "ledger_entries",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_ledger_posting_key", columnNames = {"posting_key"})
        },
        indexes = {
                @Index(name = "idx_ledger_tx_ref", columnList = "transaction_ref"),
                @Index(name = "idx_ledger_account", columnList = "account_id"),
                @Index(name = "idx_ledger_entry_type", columnList = "entry_type"),
                @Index(name = "idx_ledger_payment", columnList = "payment_id"),
                @Index(name = "idx_ledger_created_at", columnList = "created_at")
        }
)
public class LedgerEntry extends BaseEntity {

    public enum EntryType {
        DEBIT,
        CREDIT
    }

    public enum Category {
        PAYMENT_CAPTURE,
        REFUND_REVERSAL,
        FEE,
        ADJUSTMENT
    }

    @Column(name = "entry_ref", nullable = false, unique = true, length = 48)
    private String entryRef;

    @Column(name = "posting_key", nullable = false, unique = true, length = 128)
    private String postingKey;

    @Column(name = "transaction_ref", nullable = false, length = 64)
    private String transactionRef;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "refund_id")
    private UUID refundId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 10)
    private EntryType entryType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Category category;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency = "USD";

    @Column(nullable = false, length = 400)
    private String description;

    public String getEntryRef() { return entryRef; }
    public void setEntryRef(String entryRef) { this.entryRef = entryRef; }
    public String getPostingKey() { return postingKey; }
    public void setPostingKey(String postingKey) { this.postingKey = postingKey; }
    public String getTransactionRef() { return transactionRef; }
    public void setTransactionRef(String transactionRef) { this.transactionRef = transactionRef; }
    public UUID getPaymentId() { return paymentId; }
    public void setPaymentId(UUID paymentId) { this.paymentId = paymentId; }
    public UUID getRefundId() { return refundId; }
    public void setRefundId(UUID refundId) { this.refundId = refundId; }
    public Account getAccount() { return account; }
    public void setAccount(Account account) { this.account = account; }
    public EntryType getEntryType() { return entryType; }
    public void setEntryType(EntryType entryType) { this.entryType = entryType; }
    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}

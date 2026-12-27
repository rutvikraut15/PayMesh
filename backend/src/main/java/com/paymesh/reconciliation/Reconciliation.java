package com.paymesh.reconciliation;

import com.paymesh.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "reconciliations")
public class Reconciliation extends BaseEntity {

    public enum Status {
        COMPLETED,
        COMPLETED_WITH_DISCREPANCIES
    }

    @Column(name = "run_ref", nullable = false, unique = true, length = 48)
    private String runRef;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private Status status;

    @Column(name = "total_reviewed", nullable = false)
    private int totalReviewed;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "unmatched_count", nullable = false)
    private int unmatchedCount;

    @Column(name = "discrepancy_count", nullable = false)
    private int discrepancyCount;

    @Column(name = "ledger_balanced", nullable = false)
    private boolean ledgerBalanced;

    @Column(name = "triggered_by", nullable = false, length = 160)
    private String triggeredBy;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    public String getRunRef() { return runRef; }
    public void setRunRef(String runRef) { this.runRef = runRef; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public int getTotalReviewed() { return totalReviewed; }
    public void setTotalReviewed(int totalReviewed) { this.totalReviewed = totalReviewed; }
    public int getMatchedCount() { return matchedCount; }
    public void setMatchedCount(int matchedCount) { this.matchedCount = matchedCount; }
    public int getUnmatchedCount() { return unmatchedCount; }
    public void setUnmatchedCount(int unmatchedCount) { this.unmatchedCount = unmatchedCount; }
    public int getDiscrepancyCount() { return discrepancyCount; }
    public void setDiscrepancyCount(int discrepancyCount) { this.discrepancyCount = discrepancyCount; }
    public boolean isLedgerBalanced() { return ledgerBalanced; }
    public void setLedgerBalanced(boolean ledgerBalanced) { this.ledgerBalanced = ledgerBalanced; }
    public String getTriggeredBy() { return triggeredBy; }
    public void setTriggeredBy(String triggeredBy) { this.triggeredBy = triggeredBy; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}

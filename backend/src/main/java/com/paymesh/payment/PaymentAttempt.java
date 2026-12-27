package com.paymesh.payment;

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

@Entity
@Table(name = "payment_attempts", indexes = {
        @Index(name = "idx_attempts_payment", columnList = "payment_id")
})
public class PaymentAttempt extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PaymentStatus outcomeStatus;

    @Column(name = "processor_code", length = 60)
    private String processorCode;

    @Column(name = "processor_message", length = 400)
    private String processorMessage;

    @Column(name = "duration_ms", nullable = false)
    private long durationMs;

    @Column(name = "retry_triggered", nullable = false)
    private boolean retryTriggered = false;

    public Payment getPayment() { return payment; }
    public void setPayment(Payment payment) { this.payment = payment; }
    public int getAttemptNumber() { return attemptNumber; }
    public void setAttemptNumber(int attemptNumber) { this.attemptNumber = attemptNumber; }
    public PaymentStatus getOutcomeStatus() { return outcomeStatus; }
    public void setOutcomeStatus(PaymentStatus outcomeStatus) { this.outcomeStatus = outcomeStatus; }
    public String getProcessorCode() { return processorCode; }
    public void setProcessorCode(String processorCode) { this.processorCode = processorCode; }
    public String getProcessorMessage() { return processorMessage; }
    public void setProcessorMessage(String processorMessage) { this.processorMessage = processorMessage; }
    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
    public boolean isRetryTriggered() { return retryTriggered; }
    public void setRetryTriggered(boolean retryTriggered) { this.retryTriggered = retryTriggered; }
}

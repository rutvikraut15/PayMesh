package com.paymesh.payment;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Deterministic simulated payment processor.
 * Never connects to real banks or payment gateways.
 */
@Service
public class SimulatedPaymentProcessor {

    public record ProcessingResult(
            boolean success,
            String code,
            String message,
            boolean retryable,
            long latencyMs
    ) {}

    public ProcessingResult process(Payment payment, BigDecimal availableBalance, boolean isRetry) {
        Payment.SimulationOutcome outcome = payment.getSimulationOutcome();

        // When retrying a TEMPORARY_FAILURE on a subsequent attempt, simulate gateway recovery
        if (isRetry && outcome == Payment.SimulationOutcome.TEMPORARY_FAILURE && payment.getRetryCount() >= 1) {
            if (availableBalance.compareTo(payment.getAmount()) < 0) {
                return new ProcessingResult(false, "INSUFFICIENT_FUNDS",
                        "Source account balance is insufficient to capture payment.", false, 48L);
            }
            return new ProcessingResult(true, "CAPTURED_OK",
                    "Payment captured successfully after transient gateway recovery.", false, 64L);
        }

        return switch (outcome) {
            case INSUFFICIENT_FUNDS -> new ProcessingResult(
                    false, "INSUFFICIENT_FUNDS",
                    "Simulated decline: insufficient available funds in source account.", false, 41L);
            case TEMPORARY_FAILURE -> new ProcessingResult(
                    false, "GATEWAY_TIMEOUT",
                    "Simulated transient error: upstream acquirer timed out (retryable).", true, 128L);
            case PERMANENT_FAILURE -> new ProcessingResult(
                    false, "DO_NOT_HONOR",
                    "Simulated permanent decline: issuer rejected transaction.", false, 52L);
            case SUCCESS -> {
                if (availableBalance.compareTo(payment.getAmount()) < 0) {
                    yield new ProcessingResult(false, "INSUFFICIENT_FUNDS",
                            "Source account balance (" + availableBalance + ") is below payment amount (" + payment.getAmount() + ").",
                            false, 37L);
                }
                yield new ProcessingResult(true, "CAPTURED_OK",
                        "Payment authorized and captured in PayMesh simulation engine.", false, 56L);
            }
        };
    }
}

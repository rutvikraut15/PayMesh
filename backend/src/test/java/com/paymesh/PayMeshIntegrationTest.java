package com.paymesh;

import com.paymesh.account.AccountService;
import com.paymesh.auth.AuthService;
import com.paymesh.common.PayMeshException;
import com.paymesh.customer.CustomerService;
import com.paymesh.ledger.LedgerService;
import com.paymesh.payment.Payment;
import com.paymesh.payment.PaymentService;
import com.paymesh.payment.PaymentStatus;
import com.paymesh.reconciliation.Reconciliation;
import com.paymesh.reconciliation.ReconciliationService;
import com.paymesh.refund.RefundService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class PayMeshIntegrationTest {

    @Autowired private AuthService authService;
    @Autowired private CustomerService customerService;
    @Autowired private AccountService accountService;
    @Autowired private PaymentService paymentService;
    @Autowired private RefundService refundService;
    @Autowired private LedgerService ledgerService;
    @Autowired private ReconciliationService reconciliationService;

    @Test
    void fullPaymentIdempotencyRefundLedgerAndReconciliationFlow() {
        // 1. Register & login user
        String email = "test-" + UUID.randomUUID().toString().substring(0, 8) + "@paymesh.dev";
        AuthService.AuthResponse reg = authService.register(
                new AuthService.RegisterRequest("Test Engineer", email, "StrongPass!2026", "Engineer")
        );
        assertFalse(reg.accessToken().isBlank());

        // 2. Create customer & funded account
        CustomerService.CustomerDto customer = customerService.create(
                new CustomerService.CreateCustomerRequest("Acme Fintech", "billing-" + email, "Acme Inc", null, "US", "LOW")
        );
        AccountService.AccountDto account = accountService.create(
                new AccountService.CreateAccountRequest(customer.id(), "Acme Operating USD", new BigDecimal("5000.00"), "USD")
        );

        // 3. Create & process payment with idempotency key
        String idemKey = "idem-test-" + UUID.randomUUID();
        PaymentService.CreatePaymentRequest payReq = new PaymentService.CreatePaymentRequest(
                customer.id(), account.id(), new BigDecimal("1000.00"), "USD",
                Payment.PaymentMethod.CARD, "Enterprise API Usage", idemKey,
                Payment.SimulationOutcome.SUCCESS, true
        );
        PaymentService.CreatePaymentResult first = paymentService.createPayment(payReq);
        assertFalse(first.replayed());
        assertEquals(PaymentStatus.CAPTURED, first.payment().status());

        // 4. Duplicate idempotency key returns original payment (replayed = true)
        PaymentService.CreatePaymentResult replay = paymentService.createPayment(payReq);
        assertTrue(replay.replayed());
        assertEquals(first.payment().id(), replay.payment().id());

        // 5. Same idempotency key with different payload throws 409 CONFLICT
        PaymentService.CreatePaymentRequest conflictReq = new PaymentService.CreatePaymentRequest(
                customer.id(), account.id(), new BigDecimal("2500.00"), "USD",
                Payment.PaymentMethod.CARD, "Tampered amount", idemKey,
                Payment.SimulationOutcome.SUCCESS, true
        );
        PayMeshException conflict = assertThrows(PayMeshException.class, () -> paymentService.createPayment(conflictReq));
        assertEquals("IDEMPOTENCY_KEY_CONFLICT", conflict.getCode());

        // 6. Verify source account balance reduced by 1000
        assertEquals(0, accountService.get(account.id()).balance().compareTo(new BigDecimal("4000.00")));

        // 7. Partial refund of 400.00
        RefundService.CreateRefundResult partial = refundService.createRefund(
                new RefundService.CreateRefundRequest(first.payment().id(), new BigDecimal("400.00"),
                        "Partial SLA credit", "ref-idem-" + UUID.randomUUID())
        );
        assertEquals(PaymentStatus.PARTIALLY_REFUNDED, paymentService.get(first.payment().id()).status());
        assertEquals(0, paymentService.get(first.payment().id()).remainingRefundable().compareTo(new BigDecimal("600.00")));
        assertFalse(partial.replayed());

        // 8. Over-refund prevention (> remaining 600.00)
        assertThrows(PayMeshException.class, () -> refundService.createRefund(
                new RefundService.CreateRefundRequest(first.payment().id(), new BigDecimal("700.00"),
                        "Excessive refund attempt", "ref-over-" + UUID.randomUUID())
        ));

        // 9. Remaining full refund of 600.00
        refundService.createRefund(
                new RefundService.CreateRefundRequest(first.payment().id(), new BigDecimal("600.00"),
                        "Final balance refund", "ref-final-" + UUID.randomUUID())
        );
        assertEquals(PaymentStatus.REFUNDED, paymentService.get(first.payment().id()).status());
        assertEquals(0, accountService.get(account.id()).balance().compareTo(new BigDecimal("5000.00")));

        // 10. Double-entry ledger strictly balanced
        LedgerService.LedgerSummaryDto summary = ledgerService.getSummary();
        assertTrue(summary.balanced());
        assertEquals(0, summary.totalDebits().compareTo(summary.totalCredits()));

        // 11. Failed temporary payment + retry recovery
        PaymentService.CreatePaymentResult failed = paymentService.createPayment(new PaymentService.CreatePaymentRequest(
                customer.id(), account.id(), new BigDecimal("250.00"), "USD",
                Payment.PaymentMethod.ACH, "Transient retry test", "idem-fail-" + UUID.randomUUID(),
                Payment.SimulationOutcome.TEMPORARY_FAILURE, true
        ));
        assertEquals(PaymentStatus.FAILED, failed.payment().status());
        assertTrue(failed.payment().retryable());

        PaymentService.PaymentDto retried = paymentService.retryPayment(failed.payment().id());
        assertEquals(PaymentStatus.CAPTURED, retried.status());
        assertEquals(1, retried.retryCount());

        // 12. Reconciliation passes with zero discrepancies
        ReconciliationService.ReconciliationDto recon = reconciliationService.runReconciliation();
        assertTrue(recon.ledgerBalanced());
        assertEquals(0, recon.discrepancyCount());
        assertEquals(Reconciliation.Status.COMPLETED, recon.status());
    }
}

package com.paymesh;

import com.paymesh.common.PayMeshException;
import com.paymesh.payment.PaymentStateTransitionService;
import com.paymesh.payment.PaymentStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PaymentStateTransitionServiceTest {

    private final PaymentStateTransitionService service = new PaymentStateTransitionService();

    @Test
    void allowsValidLifecycleTransitions() {
        assertTrue(service.canTransition(PaymentStatus.CREATED, PaymentStatus.PROCESSING));
        assertTrue(service.canTransition(PaymentStatus.PROCESSING, PaymentStatus.CAPTURED));
        assertTrue(service.canTransition(PaymentStatus.PROCESSING, PaymentStatus.FAILED));
        assertTrue(service.canTransition(PaymentStatus.FAILED, PaymentStatus.PROCESSING));
        assertTrue(service.canTransition(PaymentStatus.CAPTURED, PaymentStatus.PARTIALLY_REFUNDED));
        assertTrue(service.canTransition(PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED));
        assertDoesNotThrow(() -> service.validateTransition(PaymentStatus.CREATED, PaymentStatus.CANCELLED));
    }

    @Test
    void rejectsIllegalTransitions() {
        assertFalse(service.canTransition(PaymentStatus.CREATED, PaymentStatus.CAPTURED));
        assertFalse(service.canTransition(PaymentStatus.REFUNDED, PaymentStatus.PROCESSING));
        assertFalse(service.canTransition(PaymentStatus.CANCELLED, PaymentStatus.CAPTURED));
        assertThrows(PayMeshException.class, () -> service.validateTransition(PaymentStatus.REFUNDED, PaymentStatus.CAPTURED));
        assertThrows(PayMeshException.class, () -> service.validateTransition(PaymentStatus.CREATED, PaymentStatus.REFUNDED));
    }
}

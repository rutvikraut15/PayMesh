package com.paymesh.payment;

import com.paymesh.common.PayMeshException;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Enforces the finite state machine for PayMesh payment lifecycles.
 * Arbitrary status mutations are strictly rejected.
 */
@Service
public class PaymentStateTransitionService {

    private static final Map<PaymentStatus, Set<PaymentStatus>> ALLOWED = new EnumMap<>(PaymentStatus.class);

    static {
        ALLOWED.put(PaymentStatus.CREATED, EnumSet.of(PaymentStatus.PROCESSING, PaymentStatus.CANCELLED));
        ALLOWED.put(PaymentStatus.PROCESSING, EnumSet.of(PaymentStatus.AUTHORIZED, PaymentStatus.CAPTURED, PaymentStatus.FAILED));
        ALLOWED.put(PaymentStatus.AUTHORIZED, EnumSet.of(PaymentStatus.CAPTURED, PaymentStatus.CANCELLED, PaymentStatus.FAILED));
        ALLOWED.put(PaymentStatus.CAPTURED, EnumSet.of(PaymentStatus.REFUND_PENDING, PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED));
        ALLOWED.put(PaymentStatus.FAILED, EnumSet.of(PaymentStatus.PROCESSING, PaymentStatus.CANCELLED));
        ALLOWED.put(PaymentStatus.REFUND_PENDING, EnumSet.of(PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED, PaymentStatus.CAPTURED));
        ALLOWED.put(PaymentStatus.PARTIALLY_REFUNDED, EnumSet.of(PaymentStatus.REFUND_PENDING, PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED));
        ALLOWED.put(PaymentStatus.REFUNDED, EnumSet.noneOf(PaymentStatus.class));
        ALLOWED.put(PaymentStatus.CANCELLED, EnumSet.noneOf(PaymentStatus.class));
    }

    public boolean canTransition(PaymentStatus from, PaymentStatus to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public void validateTransition(PaymentStatus from, PaymentStatus to) {
        if (!canTransition(from, to)) {
            throw PayMeshException.unprocessable(
                    "INVALID_STATE_TRANSITION",
                    "Cannot transition payment from " + from + " to " + to
            );
        }
    }
}

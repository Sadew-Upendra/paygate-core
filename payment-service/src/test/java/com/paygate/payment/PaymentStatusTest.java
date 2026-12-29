package com.paygate.payment;

import com.paygate.payment.domain.PaymentStatus;
import org.junit.jupiter.api.Test;

import static com.paygate.payment.domain.PaymentStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class PaymentStatusTest {

    @Test
    void validTransitions() {
        assertTrue(CREATED.canTransitionTo(AUTHORIZED));
        assertTrue(AUTHORIZED.canTransitionTo(CAPTURING));
        assertTrue(CAPTURING.canTransitionTo(CAPTURED));
        assertTrue(CAPTURING.canTransitionTo(AUTHORIZED));
        assertTrue(AUTHORIZED.canTransitionTo(VOIDING));
        assertTrue(CAPTURED.canTransitionTo(PARTIALLY_REFUNDED));
        assertTrue(CAPTURED.canTransitionTo(REFUNDED));
        assertTrue(PARTIALLY_REFUNDED.canTransitionTo(PARTIALLY_REFUNDED));
        assertTrue(PARTIALLY_REFUNDED.canTransitionTo(REFUNDED));
    }

    @Test
    void invalidTransitions() {
        assertFalse(AUTHORIZED.canTransitionTo(CAPTURED));
        assertFalse(AUTHORIZED.canTransitionTo(REFUNDED));
        assertFalse(CAPTURED.canTransitionTo(VOIDING));
        assertFalse(VOIDED.canTransitionTo(CAPTURING));
        assertFalse(REFUNDED.canTransitionTo(PARTIALLY_REFUNDED));
    }

    @Test
    void terminalStatesHaveNoExits() {
        for (PaymentStatus terminal : new PaymentStatus[]{DECLINED, FAILED, VOIDED, REFUNDED}) {
            for (PaymentStatus next : PaymentStatus.values()) {
                assertFalse(terminal.canTransitionTo(next));
            }
        }
    }
}
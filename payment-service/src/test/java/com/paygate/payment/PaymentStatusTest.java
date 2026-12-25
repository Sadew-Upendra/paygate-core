package com.paygate.payment;

import com.paygate.payment.domain.PaymentStatus;
import org.junit.jupiter.api.Test;

import static com.paygate.payment.domain.PaymentStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class PaymentStatusTest {

    @Test
    void validTransitions() {
        assertTrue(CREATED.canTransitionTo(AUTHORIZED));
        assertTrue(CREATED.canTransitionTo(DECLINED));
        assertTrue(AUTHORIZED.canTransitionTo(CAPTURING));
        assertTrue(CAPTURING.canTransitionTo(CAPTURED));
        assertTrue(CAPTURING.canTransitionTo(AUTHORIZED));   // revert after acquirer failure
        assertTrue(AUTHORIZED.canTransitionTo(VOIDING));
        assertTrue(VOIDING.canTransitionTo(VOIDED));
    }

    @Test
    void invalidTransitions() {
        assertFalse(AUTHORIZED.canTransitionTo(CAPTURED));   // must pass through CAPTURING
        assertFalse(CAPTURED.canTransitionTo(VOIDING));
        assertFalse(VOIDED.canTransitionTo(CAPTURING));
        assertFalse(DECLINED.canTransitionTo(AUTHORIZED));
        assertFalse(CREATED.canTransitionTo(CAPTURING));
    }

    @Test
    void terminalStatesHaveNoExits() {
        for (PaymentStatus terminal : new PaymentStatus[]{DECLINED, FAILED, CAPTURED, VOIDED}) {
            for (PaymentStatus next : PaymentStatus.values()) {
                assertFalse(terminal.canTransitionTo(next));
            }
        }
    }
}
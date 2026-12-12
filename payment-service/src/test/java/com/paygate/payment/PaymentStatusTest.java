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
        assertTrue(AUTHORIZED.canTransitionTo(CAPTURED));
        assertTrue(AUTHORIZED.canTransitionTo(VOIDED));
    }

    @Test
    void invalidTransitions() {
        assertFalse(CAPTURED.canTransitionTo(VOIDED));
        assertFalse(VOIDED.canTransitionTo(CAPTURED));
        assertFalse(DECLINED.canTransitionTo(AUTHORIZED));
        assertFalse(CREATED.canTransitionTo(CAPTURED));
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
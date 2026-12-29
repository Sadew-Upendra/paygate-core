package com.paygate.payment;

import com.paygate.payment.domain.OutboxEvent;
import com.paygate.payment.domain.OutboxStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OutboxEventTest {

    @Test
    void failureSchedulesRetryWithBackoff() {
        OutboxEvent e = OutboxEvent.pending(UUID.randomUUID(), "LEDGER_CAPTURE", "{}");
        Instant now = Instant.now();
        e.recordFailure("boom", now);
        assertEquals(1, e.getAttempts());
        assertEquals(OutboxStatus.PENDING, e.getStatus());
        assertTrue(e.getNextAttemptAt().isAfter(now));
    }

    @Test
    void becomesDeadAfterMaxAttempts() {
        OutboxEvent e = OutboxEvent.pending(UUID.randomUUID(), "LEDGER_CAPTURE", "{}");
        for (int i = 0; i < OutboxEvent.MAX_ATTEMPTS; i++) {
            e.recordFailure("boom", Instant.now());
        }
        assertEquals(OutboxStatus.DEAD, e.getStatus());
    }

    @Test
    void markSentClearsError() {
        OutboxEvent e = OutboxEvent.pending(UUID.randomUUID(), "LEDGER_REFUND", "{}");
        e.recordFailure("boom", Instant.now());
        e.markSent();
        assertEquals(OutboxStatus.SENT, e.getStatus());
        assertNull(e.getLastError());
    }
}
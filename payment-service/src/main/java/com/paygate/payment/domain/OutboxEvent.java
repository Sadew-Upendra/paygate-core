package com.paygate.payment.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxEvent {

    public static final int MAX_ATTEMPTS = 20;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "aggregate_id", nullable = false, updatable = false)
    private UUID aggregateId;

    @Column(nullable = false, updatable = false)
    private String type;

    @Column(nullable = false, updatable = false, length = 2000)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OutboxStatus status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    public static OutboxEvent pending(UUID aggregateId, String type, String payload) {
        OutboxEvent e = new OutboxEvent();
        e.aggregateId = aggregateId;
        e.type = type;
        e.payload = payload;
        e.status = OutboxStatus.PENDING;
        e.attempts = 0;
        e.createdAt = Instant.now();
        e.nextAttemptAt = e.createdAt;
        return e;
    }

    /** Hide the event from other pollers until this instant (a crash-safe lease). */
    public void lease(Instant until) {
        this.nextAttemptAt = until;
    }

    public void markSent() {
        this.status = OutboxStatus.SENT;
        this.sentAt = Instant.now();
        this.lastError = null;
    }

    public void recordFailure(String error, Instant now) {
        this.attempts++;
        this.lastError = error == null ? null : error.substring(0, Math.min(error.length(), 500));
        if (attempts >= MAX_ATTEMPTS) {
            this.status = OutboxStatus.DEAD;   // needs a human: surfaced by metrics/alerts in Phase 6
        } else {
            this.nextAttemptAt = now.plusSeconds(Math.min(300L, 1L << Math.min(attempts, 8)));
        }
    }
}

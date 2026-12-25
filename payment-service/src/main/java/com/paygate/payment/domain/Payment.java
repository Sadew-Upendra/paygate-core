package com.paygate.payment.domain;

import com.paygate.payment.error.ApiException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "merchant_id", nullable = false, updatable = false)
    private UUID merchantId;

    @Column(nullable = false, updatable = false)
    private long amount;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "capture_method", nullable = false, updatable = false)
    private CaptureMethod captureMethod;

    @Column(name = "payment_method", nullable = false, updatable = false)
    private String paymentMethod;

    private String description;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    @Column(name = "failure_code")
    private String failureCode;

    @Column(name = "failure_message")
    private String failureMessage;

    @Column(name = "acquirer_reference")
    private String acquirerReference;

    @Column(name = "authorized_at")
    private Instant authorizedAt;

    @Column(name = "captured_at")
    private Instant capturedAt;

    @Column(name = "voided_at")
    private Instant voidedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    public static Payment create(UUID merchantId, long amount, String currency, CaptureMethod method,
                                 String paymentMethod, String description, String idempotencyKey) {
        Payment p = new Payment();
        Instant now = Instant.now();
        p.merchantId = merchantId;
        p.amount = amount;
        p.currency = currency;
        p.captureMethod = method;
        p.paymentMethod = paymentMethod;
        p.description = description;
        p.idempotencyKey = idempotencyKey;
        p.status = PaymentStatus.CREATED;
        p.createdAt = now;
        p.updatedAt = now;
        return p;
    }

    public void authorize(String acquirerReference) {
        moveTo(PaymentStatus.AUTHORIZED);
        this.acquirerReference = acquirerReference;
    }

    public void decline(String code, String message) {
        moveTo(PaymentStatus.DECLINED);
        this.failureCode = code;
        this.failureMessage = message;
    }

    public void fail(String code, String message) {
        moveTo(PaymentStatus.FAILED);
        this.failureCode = code;
        this.failureMessage = message;
    }

    public void moveTo(PaymentStatus next) {
        if (!status.canTransitionTo(next)) {
            throw ApiException.conflict("invalid_state",
                    "Cannot change payment from %s to %s.".formatted(status, next));
        }
        this.status = next;
        this.updatedAt = Instant.now();
        switch (next) {
            case AUTHORIZED -> this.authorizedAt = (authorizedAt == null) ? updatedAt : authorizedAt;
            case CAPTURED -> this.capturedAt = updatedAt;
            case VOIDED -> this.voidedAt = updatedAt;
            default -> { }
        }
    }
}
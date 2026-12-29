package com.paygate.payment.domain;

import com.paygate.payment.error.ApiException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refunds")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Refund {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "merchant_id", nullable = false, updatable = false)
    private UUID merchantId;

    @Column(nullable = false, updatable = false)
    private long amount;

    @Column(nullable = false, updatable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RefundStatus status;

    private String reason;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    @Column(name = "failure_message")
    private String failureMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    public static Refund create(Payment payment, long amount, String reason, String idempotencyKey) {
        Refund r = new Refund();
        Instant now = Instant.now();
        r.paymentId = payment.getId();
        r.merchantId = payment.getMerchantId();
        r.amount = amount;
        r.currency = payment.getCurrency();
        r.status = RefundStatus.PENDING;
        r.reason = reason;
        r.idempotencyKey = idempotencyKey;
        r.createdAt = now;
        r.updatedAt = now;
        return r;
    }

    public void succeed() {
        requirePending();
        this.status = RefundStatus.SUCCEEDED;
        this.updatedAt = Instant.now();
    }

    public void fail(String message) {
        requirePending();
        this.status = RefundStatus.FAILED;
        this.failureMessage = message;
        this.updatedAt = Instant.now();
    }

    private void requirePending() {
        if (status != RefundStatus.PENDING) {
            throw ApiException.conflict("invalid_state", "Refund is already " + status + ".");
        }
    }
}

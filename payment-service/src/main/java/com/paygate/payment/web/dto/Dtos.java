package com.paygate.payment.web.dto;

import com.paygate.payment.domain.*;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class Dtos {
    private Dtos() {}

    public record CreatePaymentRequest(
            @Min(1) @Max(99_999_999) long amount,
            @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "must be a 3-letter currency code")
            String currency,
            @NotBlank @Pattern(regexp = "^tok_[A-Za-z0-9_]{2,64}$", message = "must be a token from POST /v1/tokens")
            String paymentMethod,
            @Size(max = 255) String description,
            CaptureMethod captureMethod) {}

    public record PaymentResponse(UUID id, long amount, String currency, PaymentStatus status,
                                  CaptureMethod captureMethod, String paymentMethod, String description,
                                  String failureCode, String failureMessage,
                                  Instant authorizedAt, Instant capturedAt, Instant voidedAt, Instant createdAt) {
        public static PaymentResponse from(Payment p) {
            return new PaymentResponse(p.getId(), p.getAmount(), p.getCurrency(), p.getStatus(),
                    p.getCaptureMethod(), p.getPaymentMethod(), p.getDescription(),
                    p.getFailureCode(), p.getFailureMessage(),
                    p.getAuthorizedAt(), p.getCapturedAt(), p.getVoidedAt(), p.getCreatedAt());
        }
    }

    public record PaymentEventResponse(PaymentStatus from, PaymentStatus to, String reason, Instant at) {
        public static PaymentEventResponse from(PaymentEvent e) {
            return new PaymentEventResponse(e.getFromStatus(), e.getToStatus(), e.getReason(), e.getCreatedAt());
        }
    }

    public record ListResponse<T>(List<T> data, int page, int size, long total) {}

    public record CreateRefundRequest(@Min(1) @Max(99_999_999) Long amount, @Size(max = 255) String reason) {}

    public record RefundResponse(UUID id, UUID paymentId, long amount, String currency, RefundStatus status,
                                 String reason, String failureMessage, Instant createdAt) {
        public static RefundResponse from(Refund r) {
            return new RefundResponse(r.getId(), r.getPaymentId(), r.getAmount(), r.getCurrency(), r.getStatus(),
                    r.getReason(), r.getFailureMessage(), r.getCreatedAt());
        }
    }
}
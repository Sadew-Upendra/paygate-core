package com.paygate.vault.web.dto;

import com.paygate.vault.domain.StoredCard;
import jakarta.validation.constraints.*;

import java.time.Instant;

public final class Dtos {
    private Dtos() {}

    public record CreateTokenRequest(
            @NotBlank @Pattern(regexp = "^[0-9 \\-]{12,23}$", message = "invalid card number format")
            String number,
            @Min(1) @Max(12) int expMonth,
            @Min(2000) @Max(2100) int expYear,
            @Pattern(regexp = "^\\d{3,4}$", message = "cvc must be 3 or 4 digits") String cvc) {

        /** Never let the card number or cvc reach a log line. */
        @Override
        public String toString() {
            return "CreateTokenRequest[redacted]";
        }
    }

    public record TokenResponse(String id, String brand, String last4, int expMonth, int expYear,
                                String fingerprint, Instant createdAt) {
        public static TokenResponse from(StoredCard c) {
            return new TokenResponse(c.getId(), c.getBrand(), c.getLast4(), c.getExpMonth(), c.getExpYear(),
                    c.getFingerprint().substring(0, 16), c.getCreatedAt());
        }
    }
}
package com.paygate.merchant.web.dto;

import com.paygate.merchant.domain.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class Dtos {
    private Dtos() {}

    public record CreateMerchantRequest(
            @NotBlank @Size(max = 120) String businessName,
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$", message = "must be a 2-letter ISO country code")
            String country) {}

    public record CreateApiKeyRequest(@Size(max = 60) String label) {}

    public record MerchantResponse(UUID id, String businessName, String email, String country,
                                   MerchantStatus status, Instant createdAt) {
        public static MerchantResponse from(Merchant m) {
            return new MerchantResponse(m.getId(), m.getBusinessName(), m.getEmail(),
                    m.getCountry(), m.getStatus(), m.getCreatedAt());
        }
    }

    public record ApiKeyResponse(UUID id, String prefix, ApiKeyMode mode, ApiKeyStatus status,
                                 String label, Instant lastUsedAt, Instant createdAt, Instant revokedAt) {
        public static ApiKeyResponse from(ApiKey k) {
            return new ApiKeyResponse(k.getId(), k.getKeyPrefix(), k.getMode(), k.getStatus(),
                    k.getLabel(), k.getLastUsedAt(), k.getCreatedAt(), k.getRevokedAt());
        }
    }

    public record ApiKeySecretResponse(UUID id, String secret, ApiKeyMode mode, String label,
                                       Instant createdAt, String notice) {
        public static ApiKeySecretResponse of(ApiKey k, String secret) {
            return new ApiKeySecretResponse(k.getId(), secret, k.getMode(), k.getLabel(), k.getCreatedAt(),
                    "Store this key now. It cannot be shown again.");
        }
    }

    public record OnboardingResponse(MerchantResponse merchant, ApiKeySecretResponse apiKey) {}
}
package com.paygate.merchant.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "api_keys")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ApiKey {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "merchant_id", nullable = false)
    private UUID merchantId;

    @Column(name = "key_prefix", nullable = false, unique = true)
    private String keyPrefix;

    @Column(name = "key_hash", nullable = false)
    private String keyHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApiKeyMode mode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ApiKeyStatus status;

    private String label;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    public static ApiKey create(UUID merchantId, String prefix, String hash, ApiKeyMode mode, String label) {
        ApiKey k = new ApiKey();
        k.merchantId = merchantId;
        k.keyPrefix = prefix;
        k.keyHash = hash;
        k.mode = mode;
        k.status = ApiKeyStatus.ACTIVE;
        k.label = label;
        k.createdAt = Instant.now();
        return k;
    }

    public boolean isActive() {
        return status == ApiKeyStatus.ACTIVE;
    }

    public void revoke() {
        if (status == ApiKeyStatus.ACTIVE) {
            status = ApiKeyStatus.REVOKED;
            revokedAt = Instant.now();
        }
    }
}
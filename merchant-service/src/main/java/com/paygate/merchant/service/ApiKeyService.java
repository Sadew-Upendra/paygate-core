package com.paygate.merchant.service;

import com.paygate.common.contract.VerifyKeyResponse;
import com.paygate.merchant.domain.*;
import com.paygate.merchant.error.ApiException;
import com.paygate.merchant.repository.ApiKeyRepository;
import com.paygate.merchant.repository.MerchantRepository;
import com.paygate.merchant.security.ApiKeyCodec;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ApiKeyService {

    public record CreatedKey(ApiKey key, String secret) {}

    private static final Duration TOUCH_INTERVAL = Duration.ofMinutes(1);

    private final ApiKeyRepository keys;
    private final MerchantRepository merchants;
    private final ApiKeyCodec codec;

    @Transactional
    public CreatedKey create(UUID merchantId, String label) {
        // Phase 1 issues TEST keys only. LIVE keys arrive with merchant verification.
        ApiKeyCodec.GeneratedKey g = codec.generate(ApiKeyMode.TEST);
        ApiKey saved = keys.save(ApiKey.create(merchantId, g.prefix(), g.hash(), ApiKeyMode.TEST, label));
        return new CreatedKey(saved, g.fullKey());
    }

    @Transactional(readOnly = true)
    public List<ApiKey> list(UUID merchantId) {
        return keys.findByMerchantIdOrderByCreatedAtDesc(merchantId);
    }

    @Transactional
    public void revoke(UUID merchantId, UUID keyId) {
        ApiKey key = keys.findByIdAndMerchantId(keyId, merchantId)
                .orElseThrow(() -> ApiException.notFound("API key not found."));
        key.revoke();
    }

    @Transactional
    public VerifyKeyResponse verify(String rawKey) {
        Optional<String> prefix = codec.extractPrefix(rawKey);
        if (prefix.isEmpty()) {
            return VerifyKeyResponse.invalid();
        }
        Optional<ApiKey> found = keys.findByKeyPrefix(prefix.get())
                .filter(ApiKey::isActive)
                .filter(k -> codec.matches(rawKey, k.getKeyHash()));
        if (found.isEmpty()) {
            return VerifyKeyResponse.invalid();
        }
        ApiKey key = found.get();
        boolean merchantActive = merchants.findById(key.getMerchantId())
                .map(Merchant::isActive).orElse(false);
        if (!merchantActive) {
            return VerifyKeyResponse.invalid();
        }
        Instant now = Instant.now();
        if (key.getLastUsedAt() == null || key.getLastUsedAt().isBefore(now.minus(TOUCH_INTERVAL))) {
            keys.touch(key.getId(), now);
        }
        return new VerifyKeyResponse(true, key.getMerchantId(), key.getId(), key.getMode().name());
    }
}
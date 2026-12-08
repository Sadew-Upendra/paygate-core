package com.paygate.merchant.service;

import com.paygate.merchant.domain.Merchant;
import com.paygate.merchant.error.ApiException;
import com.paygate.merchant.repository.MerchantRepository;
import com.paygate.merchant.web.dto.Dtos.CreateMerchantRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MerchantService {

    public record Onboarded(Merchant merchant, ApiKeyService.CreatedKey firstKey) {}

    private final MerchantRepository merchants;
    private final ApiKeyService apiKeys;

    @Transactional
    public Onboarded onboard(CreateMerchantRequest req) {
        String email = req.email().trim().toLowerCase();
        if (merchants.existsByEmail(email)) {
            throw ApiException.conflict("A merchant with this email already exists.");
        }
        Merchant merchant = merchants.save(Merchant.create(req.businessName(), email, req.country()));
        ApiKeyService.CreatedKey key = apiKeys.create(merchant.getId(), "default");
        return new Onboarded(merchant, key);
    }

    @Transactional(readOnly = true)
    public Merchant get(UUID id) {
        return merchants.findById(id).orElseThrow(() -> ApiException.notFound("Merchant not found."));
    }
}
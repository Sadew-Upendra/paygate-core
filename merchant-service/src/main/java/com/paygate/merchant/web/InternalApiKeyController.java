package com.paygate.merchant.web;

import com.paygate.common.contract.VerifyKeyRequest;
import com.paygate.common.contract.VerifyKeyResponse;
import com.paygate.merchant.service.ApiKeyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/api-keys")
@RequiredArgsConstructor
public class InternalApiKeyController {

    private final ApiKeyService service;

    @PostMapping("/verify")
    public VerifyKeyResponse verify(@RequestBody VerifyKeyRequest request) {
        return service.verify(request.apiKey());
    }
}